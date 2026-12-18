import { expect, test, Page } from '@playwright/test';
import { api, compose, inbox, secrets, setMfa, waitReady } from './lab.mjs';

type Session = { token: string; refreshToken: string; sessionId: string; expiresAt: string; expiresInSeconds: number; mfaRequired: boolean; challengeId?: string };
const password = () => secrets().G4_TEST_PASSWORD;
const delay = (ms: number) => new Promise(resolve => setTimeout(resolve, ms));
const dashboard = /\/app\/dashboard$/;

async function login(page: Page, username = 'g4limited', expectedStatus = 200, credential = password()) {
  await page.locator('[formControlName=username]').fill(username);
  await page.locator('[formControlName=password]').fill(credential);
  const response = page.waitForResponse(res => res.url().endsWith('/api/auth/login') && res.request().method() === 'POST');
  await page.getByRole('button', { name: 'Ingresar' }).click();
  const result = await response;
  expect(result.status()).toBe(expectedStatus);
  return expectedStatus === 200 ? await result.json() as Session : null;
}

async function authenticated(page: Page, username = 'g4limited') {
  await page.goto('/login');
  const profile = page.waitForResponse(res => res.url().endsWith('/api/users/me') && res.request().method() === 'GET');
  const session = (await login(page, username))!;
  expect(session.mfaRequired).toBe(false);
  expect((await profile).status()).toBe(200);
  await expect(page).toHaveURL(dashboard);
  await expect(page.locator('app-private-header .account')).toContainText(username);
  return session;
}

async function callAngular(page: Page, path: string) {
  // Angular's development-only debug API accesses the actual existing HttpClient,
  // which runs the production AuthInterceptor. No application test endpoint is added.
  return page.evaluate(async path => {
    const header = document.querySelector('app-private-header');
    const auth = (window as any).ng.getComponent(header).authService;
    return new Promise<number>(resolve => auth.http.get(`http://localhost:8080${path}`, { observe: 'response' })
      .subscribe({ next: (response: any) => resolve(response.status), error: (error: any) => resolve(error.status ?? -1) }));
  }, path);
}

function claims(session: Session) {
  return JSON.parse(Buffer.from(session.token.split('.')[1], 'base64url').toString());
}

async function refresh(session: Session) {
  return api('/api/auth/refresh', 'POST', { refreshToken: session.refreshToken });
}

async function browserRefresh(page: Page): Promise<Session> {
  const pending = page.waitForResponse(response => response.url().endsWith('/api/auth/refresh'));
  await page.evaluate(async () => {
    const auth = (window as any).ng.getComponent(document.querySelector('app-private-header')).authService;
    await new Promise<void>((resolve, reject) => auth.refreshSession().subscribe({ complete: resolve, error: reject }));
  });
  const response = await pending;
  expect(response.status()).toBe(200);
  return response.json();
}

async function residual(session: Session, path = '/api/users/me') {
  expect((await api(path, 'GET', undefined, session.token)).status).toBe(200);
}

async function expectNoStorage(page: Page, session: Session) {
  const values = await page.evaluate(() => JSON.stringify({ local: { ...localStorage }, session: { ...sessionStorage }, cookies: document.cookie }));
  expect(!values.includes(session.token) && !values.includes(session.refreshToken)).toBe(true);
  const cookies = await page.context().cookies();
  expect(!cookies.some(cookie => cookie.value.includes(session.token) || cookie.value.includes(session.refreshToken))).toBe(true);
}

test.describe('Security platform without MFA', () => {
  test.beforeAll(async () => { await setMfa(false); });

  test('portal, invalid login, safe returnUrl, profile, reload and logout', async ({ page }) => {
    await page.goto('/');
    await expect(page.locator('app-access-portal')).toBeVisible();
    await page.goto('/app/dashboard');
    await expect(page).toHaveURL(/\/login\?returnUrl=/);
    await login(page, 'g4limited', 401, `${password()}-wrong`);
    await expect(page.getByRole('alert')).toBeVisible();
    const profile = page.waitForResponse(response => response.url().endsWith('/api/users/me'));
    const initial = (await login(page))!;
    expect((await profile).status()).toBe(200);
    await expect(page).toHaveURL(dashboard);
    await expect(page.locator('app-private-header .account')).toContainText('g4limited');
    await expectNoStorage(page, initial);
    await page.reload();
    await expect(page).toHaveURL(/\/login\?returnUrl=/);
    const next = (await login(page))!;
    await expect(page).toHaveURL(dashboard);
    expect(initial.sessionId !== next.sessionId).toBe(true);
    const logout = page.waitForResponse(response => response.url().endsWith('/api/auth/logout'));
    await page.getByRole('button', { name: 'Cerrar sesión' }).click();
    expect((await logout).status()).toBe(204);
    await expect(page).toHaveURL(/\/login/);
    await residual(next);
    expect((await refresh(next)).status).toBe(401);
    await page.goto('/login?returnUrl=https%3A%2F%2Funtrusted.example');
    await login(page);
    await expect(page).toHaveURL(dashboard);
  });

  test('restricted account cannot authenticate', async ({ page }) => {
    await page.goto('/login');
    const result = page.waitForResponse(response => response.url().endsWith('/api/auth/login'));
    await page.locator('[formControlName=username]').fill('g4restricted');
    await page.locator('[formControlName=password]').fill(password());
    await page.getByRole('button', { name: 'Ingresar' }).click();
    expect([401, 403, 423].includes((await result).status())).toBe(true);
    await expect(page.getByRole('alert')).toBeVisible();
    await expect(page).toHaveURL(/\/login/);
  });

  test('real RBAC, 403 preserves session, permissions change on rotation', async ({ page, browser }) => {
    const limited = await authenticated(page);
    expect(await callAngular(page, '/api/roles')).toBe(403);
    await expect(page).toHaveURL(dashboard);
    expect(await callAngular(page, '/api/users/me')).toBe(200);
    const adminContext = await browser.newContext();
    const adminPage = await adminContext.newPage();
    try {
      const admin = await authenticated(adminPage, 'g4admin');
      expect(await callAngular(adminPage, '/api/roles')).toBe(200);
      expect(await callAngular(adminPage, '/api/permissions')).toBe(200);
      const roles = await (await api('/api/roles/code/G4_READER', 'GET', undefined, admin.token)).json();
      const roleId = roles.id;
      const userId = claims(limited).sub;
      expect((await api(`/api/users/${userId}/roles/${roleId}`, 'PUT', undefined, admin.token)).status).toBe(204);
      expect((await api('/api/roles', 'GET', undefined, limited.token)).status).toBe(403);
      const rotated = await browserRefresh(page);
      expect(claims(rotated).permissions.includes('ROLE_READ')).toBe(true);
      expect(await callAngular(page, '/api/roles')).toBe(200);
      await residual(rotated, '/api/roles');
      expect((await api(`/api/users/${userId}/roles/${roleId}`, 'DELETE', undefined, admin.token)).status).toBe(204);
      await residual(rotated, '/api/roles');
      const noPermission = await browserRefresh(page);
      expect(claims(noPermission).permissions.includes('ROLE_READ')).toBe(false);
      expect((await api('/api/roles', 'GET', undefined, noPermission.token)).status).toBe(403);
      expect(await callAngular(page, '/api/roles')).toBe(403);
      await expect(page).toHaveURL(dashboard);
    } finally { await adminContext.close(); }
  });

  test('real concurrent refresh reuse, revocation and residual access TTL', async ({ page }) => {
    const session = await authenticated(page);
    expect(claims(session).exp - claims(session).iat).toBe(25);
    const rotations = await Promise.all([refresh(session), refresh(session)]);
    expect(rotations.map(response => response.status).sort()).toEqual([200, 401]);
    const winner = await rotations.find(response => response.status === 200)!.json() as Session;
    expect(winner.refreshToken !== session.refreshToken).toBe(true);
    expect((await refresh(winner)).status).toBe(401);
    await residual(winner);
    const other = await (await api('/api/auth/login', 'POST', { username: 'g4limited', password: password() })).json() as Session;
    expect((await api(`/api/auth/sessions/${other.sessionId}`, 'DELETE', undefined, other.token)).status).toBe(204);
    expect((await refresh(other)).status).toBe(401);
    await residual(other);
    await delay(Math.max(0, Date.parse(other.expiresAt) - Date.now()) + 1000);
    expect((await api('/api/users/me', 'GET', undefined, other.token)).status).toBe(401);
  });

  test('access expiry renews a live browser session', async ({ page }) => {
    const before = await authenticated(page);
    const next = page.waitForResponse(response => response.url().endsWith('/api/auth/refresh'), { timeout: 36_000 });
    await delay(Math.max(0, Date.parse(before.expiresAt) - Date.now()) + 500);
    const response = await next;
    expect(response.status()).toBe(200);
    const rotated = await response.json() as Session;
    expect(rotated.sessionId === before.sessionId && rotated.refreshToken !== before.refreshToken).toBe(true);
    await expect(page).toHaveURL(dashboard);
    expect(await callAngular(page, '/api/users/me')).toBe(200);
    await expectNoStorage(page, rotated);
  });

  test('late real 401 and concurrent requests share one rotation', async ({ page }) => {
    const before = await authenticated(page);
    let sent = 0;
    let refreshCount = 0;
    page.on('request', request => { if (request.url().endsWith('/api/auth/refresh')) refreshCount++; });
    await page.route('**/api/users/me', async route => {
      if (++sent <= 2) {
        const index = sent;
        await delay(Math.max(0, Date.parse(before.expiresAt) - Date.now()) + 100);
        const response = await route.fetch({ maxRetries: 0 });
        expect(response.status()).toBe(401);
        if (index === 2) await delay(700);
        await route.fulfill({ response });
      } else await route.continue();
    });
    const results = await Promise.all([callAngular(page, '/api/users/me'), callAngular(page, '/api/users/me')]);
    expect(results).toEqual([200, 200]);
    expect(refreshCount).toBe(1);
    await expect(page).toHaveURL(dashboard);
  });

  test('rejected and indeterminate refresh require reauthentication without retry', async ({ page }) => {
    const rejected = await authenticated(page);
    expect((await api(`/api/auth/sessions/${rejected.sessionId}`, 'DELETE', undefined, rejected.token)).status).toBe(204);
    const rejection = page.waitForResponse(response => response.url().endsWith('/api/auth/refresh'), { timeout: 36_000 });
    expect((await rejection).status()).toBe(401);
    await expect(page).toHaveURL(/\/login/);
    const uncertain = await authenticated(page);
    let attempts = 0;
    let consumed = false;
    await page.route('**/api/auth/refresh', async route => {
      attempts++;
      const real = await route.fetch({ maxRetries: 0 });
      consumed = real.status() === 200;
      await route.abort('connectionreset');
    });
    await expect(page).toHaveURL(/\/login/, { timeout: 36_000 });
    expect(consumed).toBe(true);
    expect(attempts).toBe(1);
    expect((await refresh(uncertain)).status).toBe(401);
    await page.unroute('**/api/auth/refresh');
    await login(page);
    await expect(page).toHaveURL(dashboard);
  });

  test('real service outages and recovery, HTTP 500/503 preserve live session', async ({ page }) => {
    await authenticated(page);
    for (const status of [500, 503]) {
      await page.route('**/api/users/me', route => route.fulfill({ status, headers: { 'Access-Control-Allow-Origin': 'http://localhost:4200' } }));
      expect(await callAngular(page, '/api/users/me')).toBe(status);
      await expect(page).toHaveURL(dashboard);
      await page.unroute('**/api/users/me');
    }
    await page.goto('/login');
    for (const service of ['ms-auth', 'gateway']) {
      compose(['stop', service]);
      try {
        await page.locator('[formControlName=username]').fill('g4limited');
        await page.locator('[formControlName=password]').fill(password());
        await page.getByRole('button', { name: 'Ingresar' }).click();
        await expect(page.getByRole('alert')).toBeVisible({ timeout: 15_000 });
        await expect(page).toHaveURL(/\/login/);
      } finally {
        compose(['start', service]);
        await waitReady();
      }
    }
    await login(page);
    await expect(page).toHaveURL(dashboard);
  });
});

test.describe('Security platform with MFA', () => {
  test.beforeAll(async () => { await setMfa(true); });
  test.afterAll(async () => { await setMfa(false); });

  test('MFA pending guard, wrong code, resend, correct code and expiration', async ({ page }) => {
    const email = 'g4mfa@example.test';
    await page.goto('/app/dashboard');
    const challenge = (await login(page, 'g4mfa'))!;
    expect(challenge.mfaRequired).toBe(true);
    expect(!challenge.token && !challenge.refreshToken).toBe(true);
    await expect(page).toHaveURL(/\/mfa/);
    const first = await inbox(email, 'Your sign-in verification code');
    const code = first.text.match(/\b\d{6}\b/)![0];
    // Navigate with the actual Router while the challenge is only in memory.
    await page.evaluate(async () => {
      const component = (window as any).ng.getComponent(document.querySelector('app-verify-otp'));
      await component.router.navigateByUrl('/app/dashboard');
    });
    await expect(page).toHaveURL(/\/mfa/);
    await page.locator('[formControlName=code]').fill(code === '000000' ? '000001' : '000000');
    const wrong = page.waitForResponse(response => response.url().endsWith('/api/auth/mfa/verify'));
    await page.getByRole('button', { name: 'Verificar', exact: true }).click();
    expect((await wrong).status()).toBe(401);
    await expect(page.getByRole('alert')).toBeVisible();
    const resend = page.waitForResponse(response => response.url().endsWith('/api/auth/mfa/resend'));
    await page.getByRole('button', { name: 'Reenviar código' }).click();
    expect((await resend).status()).toBe(202);
    const resent = await inbox(email, 'Your sign-in verification code', [first.id]);
    await page.locator('[formControlName=code]').fill(resent.text.match(/\b\d{6}\b/)![0]);
    const valid = page.waitForResponse(response => response.url().endsWith('/api/auth/mfa/verify'));
    await page.getByRole('button', { name: 'Verificar', exact: true }).click();
    expect((await valid).status()).toBe(200);
    await expect(page).toHaveURL(dashboard);
    await expect(page.locator('app-private-header .account')).toContainText('g4mfa');
    await page.goto('/login');
    await login(page, 'g4mfa');
    const expired = await inbox(email, 'Your sign-in verification code', [first.id, resent.id]);
    await delay(13_000);
    await page.locator('[formControlName=code]').fill(expired.text.match(/\b\d{6}\b/)![0]);
    const failure = page.waitForResponse(response => response.url().endsWith('/api/auth/mfa/verify'));
    await page.getByRole('button', { name: 'Verificar', exact: true }).click();
    expect((await failure).status()).toBe(401);
    await expect(page).toHaveURL(/\/mfa/);
  });
});
