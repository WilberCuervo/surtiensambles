import { Component } from '@angular/core';
import { ComponentFixture, fakeAsync, TestBed, tick } from '@angular/core/testing';
import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { NavigationEnd, provideRouter, Router, Routes } from '@angular/router';
import { RouterTestingHarness } from '@angular/router/testing';
import { By } from '@angular/platform-browser';
import { LoginComponent } from '../../features/auth/login/login.component';
import { VerifyOtpComponent } from '../../features/auth/verify-otp/verify-otp.component';
import { filter, firstValueFrom, take } from 'rxjs';
import { routes } from '../../app.routes';
import { AuthResponse, AuthService, UserProfile } from '../services/auth.service';
import { AuthorizationService, AUTHENTICATED_ACCESS } from '../services/authorization.service';
import { resolveNavigationSession } from './auth.guard';
import { safeReturnUrl } from '../navigation/return-url';
import { PrivateSidebarComponent } from '../../layouts/private-layout/private-sidebar.component';
import { environment } from '../../../environments/environment';

@Component({standalone: true, template: '<h1>RBAC test</h1>'})
class RestrictedTestComponent {}

const restricted = { kind: 'permissions', permissions: ['ROLE_READ', 'USER_READ'] };
const privateRoute = routes.find(route => route.path === 'app')!;
const testRoutes: Routes = routes.map(route => route === privateRoute ? {
  ...route, children: [
    ...route.children!.filter(child => child.path !== ''),
    {path: 'restricted', component: RestrictedTestComponent, data: {access: restricted}},
    {path: 'any', component: RestrictedTestComponent, data: {access: {...restricted, policy: 'ANY'}}},
    {path: 'invalid', component: RestrictedTestComponent, data: {access: {kind: 'permissions', permissions: []}}},
    {path: 'lazy', data: {access: AUTHENTICATED_ACCESS}, loadChildren: async () => [
      {path: 'child', component: RestrictedTestComponent, data: {access: restricted}}
    ]},
    {path: '', pathMatch: 'full', redirectTo: 'dashboard'}
  ]
} : route);

describe('Authentication guards and permission authorization', () => {
  const api = environment.gatewayBaseUrl + environment.authApiPath;
  const user: UserProfile = { id: 1, username: 'sample-user', email: 'sample@example.test',
    status: 'ACTIVE', emailVerifiedAt: null, createdAt: '', updatedAt: '' };
  let auth: AuthService;
  let authorization: AuthorizationService;
  let backend: HttpTestingController;
  let router: Router;
  let counter = 0;

  function response(permissions: unknown, life = 60000): AuthResponse {
    const suffix = ++counter;
    const payload = btoa(JSON.stringify({permissions, jti: suffix})).replace(/=/g, '').replace(/\+/g, '-').replace(/\//g, '_');
    return {token: 'e30.' + payload + '.test', refreshToken: 'test-refresh-' + suffix,
      sessionId: 'test-session', mfaRequired: false, expiresAt: new Date(Date.now() + life).toISOString(),
      refreshExpiresAt: new Date(Date.now() + 3600000).toISOString()};
  }

  function login(permissions: unknown = ['ROLE_READ', 'USER_READ'], life = 60000): void {
    auth.login({username: 'sample-user', password: 'example-password'}).subscribe();
    backend.expectOne(api + '/login').flush(response(permissions, life));
    backend.expectOne(environment.gatewayBaseUrl + '/api/users/me').flush(user);
  }

  beforeEach(() => {
    TestBed.configureTestingModule({providers: [provideRouter(testRoutes), provideHttpClient(), provideHttpClientTesting()]});
    auth = TestBed.inject(AuthService);
    authorization = TestBed.inject(AuthorizationService);
    backend = TestBed.inject(HttpTestingController);
    router = TestBed.inject(Router);
  });
  afterEach(() => { auth.endSession(); backend.verify(); });

  it('redirects anonymous direct private navigation and retains the internal URL', async () => {
    const harness = await RouterTestingHarness.create();
    await harness.navigateByUrl('/app/dashboard?tab=1');
    expect(router.url).toContain('/login?');
    expect(router.parseUrl(router.url).queryParams['returnUrl']).toBe('/app/dashboard?tab=1');
  });

  it('blocks anonymous lazy child navigation', async () => {
    const harness = await RouterTestingHarness.create();
    await harness.navigateByUrl('/app/lazy/child');
    expect(router.url).toContain('/login?');
    expect(router.parseUrl(router.url).queryParams['returnUrl']).toBe('/app/lazy/child');
  });

  it('redirects MFA pending to verification', async () => {
    const harness = await RouterTestingHarness.create();
    auth.login({username: 'sample-user', password: 'example-password'}).subscribe();
    backend.expectOne(api + '/login').flush({mfaRequired: true, challengeId: 'test-challenge'});
    await harness.navigateByUrl('/app/dashboard');
    expect(router.url).toContain('/mfa?');
    expect(auth.hasPendingMfa()).toBeTrue();
  });

  it('allows the authenticated dashboard without commercial permissions', async () => {
    login([]);
    const harness = await RouterTestingHarness.create();
    await harness.navigateByUrl('/app/dashboard');
    expect(router.url).toBe('/app/dashboard');
  });

  it('denies direct restricted navigation without logout', async () => {
    login(['ROLE_READ']);
    const harness = await RouterTestingHarness.create();
    await harness.navigateByUrl('/app/restricted');
    expect(router.url).toBe('/app/access-denied');
    expect(harness.routeNativeElement?.textContent).toContain('Acceso denegado');
    expect(auth.isLoggedInSync()).toBeTrue();
    await harness.navigateByUrl('/app/dashboard');
    expect(router.url).toBe('/app/dashboard');
  });

  it('allows an authorized lazy child and denies an invalid route', async () => {
    login();
    const harness = await RouterTestingHarness.create();
    await harness.navigateByUrl('/app/lazy/child');
    expect(router.url).toBe('/app/lazy/child');
    await harness.navigateByUrl('/app/invalid');
    expect(router.url).toBe('/app/access-denied');
  });

  it('permits ANY but rejects ALL when only one permission exists', async () => {
    login(['ROLE_READ']);
    const harness = await RouterTestingHarness.create();
    await harness.navigateByUrl('/app/any');
    expect(router.url).toBe('/app/any');
    await harness.navigateByUrl('/app/restricted');
    expect(router.url).toBe('/app/access-denied');
  });

  it('checks individual and exact canonical permissions', () => {
    login(['ROLE_READ', 'USER_READ']);
    expect(authorization.hasPermission('ROLE_READ')).toBeTrue();
    expect(authorization.hasPermission('ROLE_MANAGE')).toBeFalse();
    expect(authorization.hasPermission('role_read')).toBeFalse();
    expect(authorization.hasAllPermissions(['ROLE_READ', 'USER_READ'])).toBeTrue();
    expect(authorization.hasAllPermissions(['ROLE_READ', 'ROLE_MANAGE'])).toBeFalse();
    expect(authorization.hasAnyPermission(['ROLE_READ', 'ROLE_MANAGE'])).toBeTrue();
    expect(authorization.hasAnyPermission(['ROLE_MANAGE', 'PERMISSION_READ'])).toBeFalse();
  });

  it('denies empty, malformed or ambiguous policies', () => {
    login();
    for (const value of [undefined, {}, {kind:'permissions', permissions:[]},
        {kind:'permissions', permissions:['ROLE_READ'], policy:'INVALID'},
        {kind:'permissions', permissions:['ROLE_READ', null]},
        {kind:'authenticated', permissions:['ROLE_READ']}]) {
      expect(authorization.allows(value)).toBeFalse();
    }
    expect(authorization.hasAllPermissions([])).toBeFalse();
    expect(authorization.hasAnyPermission([])).toBeFalse();
  });

  it('denies malformed and absent claims, including mixed arrays', () => {
    for (const claim of [undefined, null, 'ROLE_READ', ['ROLE_READ', 1], ['ROLE_READ', 'role_read']]) {
      auth.login({username: 'sample-user', password: 'example-password'}).subscribe();
      backend.expectOne(api + '/login').flush(response(claim));
      backend.expectOne(environment.gatewayBaseUrl + '/api/users/me').flush(user);
      expect(authorization.hasPermission('ROLE_READ')).toBeFalse();
      expect(authorization.allows(AUTHENTICATED_ACCESS)).toBeTrue();
    }
  });

  it('validates internal return URLs and rejects external or ambiguous URLs', () => {
    expect(safeReturnUrl(router, '/app/lazy/child?tab=x#section')).toBe('/app/lazy/child?tab=x#section');
    for (const url of ['https://outside.test/app', '//outside.test/app', '/application',
      '/app/../login', '/app/%2F%2Fevil.test', '/app/(aux:login)', '/app\\evil']) {
      expect(safeReturnUrl(router, url)).toBe('/app/dashboard');
    }
  });

  it('restores the internal return URL after login and MFA', async () => {
    const harness = await RouterTestingHarness.create();
    await harness.navigateByUrl('/app/restricted?tab=2');
    const loginComponent = harness.fixture.debugElement.query(By.directive(LoginComponent)).componentInstance as LoginComponent;
    loginComponent.form.setValue({username: 'sample-user', password: 'example-password'});
    const mfaNavigation = firstValueFrom(router.events.pipe(filter(event => event instanceof NavigationEnd), take(1)));
    loginComponent.onSubmit();
    backend.expectOne(api + '/login').flush({mfaRequired: true, challengeId: 'test-challenge'});
    await mfaNavigation;
    harness.detectChanges();
    expect(router.parseUrl(router.url).queryParams['returnUrl']).toBe('/app/restricted?tab=2');
    const mfa = harness.fixture.debugElement.query(By.directive(VerifyOtpComponent)).componentInstance as VerifyOtpComponent;
    mfa.form.setValue({code: '123456'});
    const restored = firstValueFrom(router.events.pipe(filter(event => event instanceof NavigationEnd), take(1)));
    mfa.onSubmitOtp();
    backend.expectOne(api + '/mfa/verify').flush(response(['ROLE_READ', 'USER_READ']));
    backend.expectOne(environment.gatewayBaseUrl + '/api/users/me').flush(user);
    await restored;
    expect(router.url).toBe('/app/restricted?tab=2');
  });

  it('uses the dashboard after login with an external return URL', async () => {
    const harness = await RouterTestingHarness.create();
    await harness.navigateByUrl('/login?returnUrl=https%3A%2F%2Foutside.test%2Fapp');
    const component = harness.fixture.debugElement.query(By.directive(LoginComponent)).componentInstance as LoginComponent;
    component.form.setValue({username: 'sample-user', password: 'example-password'});
    const redirected = firstValueFrom(router.events.pipe(filter(event => event instanceof NavigationEnd), take(1)));
    component.onSubmit();
    backend.expectOne(api + '/login').flush(response([]));
    backend.expectOne(environment.gatewayBaseUrl + '/api/users/me').flush(user);
    await redirected;
    expect(router.url).toBe('/app/dashboard');
  });

  it('joins an in-progress renewal without sending a second refresh', () => {
    login();
    auth.refreshSession().subscribe();
    const pending = backend.expectOne(api + '/refresh');
    let allowed: boolean | undefined;
    resolveNavigationSession(auth).subscribe(value => allowed = value);
    expect(allowed).toBeUndefined();
    backend.expectNone(api + '/refresh');
    pending.flush(response(['USER_READ']));
    expect(allowed).toBeTrue();
    expect(authorization.hasPermission('ROLE_READ')).toBeFalse();
  });

  it('renews expired credentials before granting navigation', fakeAsync(() => {
    login(['ROLE_READ'], 10);
    tick(11);
    let allowed: boolean | undefined;
    resolveNavigationSession(auth).subscribe(value => allowed = value);
    expect(allowed).toBeUndefined();
    backend.expectOne(api + '/refresh').flush(response(['ROLE_READ']));
    expect(allowed).toBeTrue();
    auth.endSession();
  }));

  it('denies navigation on rejected refresh', fakeAsync(() => {
    login([], 10); tick(11);
    let allowed: boolean | undefined;
    resolveNavigationSession(auth).subscribe(value => allowed = value);
    backend.expectOne(api + '/refresh').flush({code:'INVALID_REFRESH_TOKEN'}, {status:401,statusText:'Unauthorized'});
    expect(allowed).toBeFalse();
  }));

  it('denies navigation in unavailable state without repeating the refresh', () => {
    login();
    auth.refreshSession().subscribe({error: () => {}});
    backend.expectOne(api + '/refresh').error(new ProgressEvent('network'));
    resolveNavigationSession(auth).subscribe(value => expect(value).toBeFalse());
    backend.expectNone(api + '/refresh');
  });

  it('reevaluates permissions on refresh and removes permissions after logout or new identity', () => {
    login();
    const seen: (readonly string[])[] = [];
    const sub = authorization.permissions$.subscribe(value => seen.push(value));
    auth.refreshSession().subscribe();
    backend.expectOne(api + '/refresh').flush(response(['PERMISSION_READ']));
    expect(seen.at(-1)).toEqual(['PERMISSION_READ']);
    auth.logout().subscribe();
    backend.expectOne(api + '/logout').flush(null);
    expect(seen.at(-1)).toEqual([]);
    login(['USER_READ']);
    expect(seen.at(-1)).toEqual(['USER_READ']);
    expect(authorization.hasPermission('PERMISSION_READ')).toBeFalse();
    sub.unsubscribe();
  });

  it('redirects an active restricted route when refresh removes a required permission', async () => {
    login();
    const harness = await RouterTestingHarness.create();
    await harness.navigateByUrl('/app/restricted');
    expect(router.url).toBe('/app/restricted');
    const redirected = firstValueFrom(router.events.pipe(filter(event => event instanceof NavigationEnd), take(1)));
    auth.refreshSession().subscribe();
    backend.expectOne(api + '/refresh').flush(response(['ROLE_READ']));
    harness.detectChanges();
    expect(harness.routeNativeElement?.querySelector('main')?.hidden).toBeTrue();
    await redirected;
    expect(router.url).toBe('/app/access-denied');
    expect(auth.isLoggedInSync()).toBeTrue();
  });

  it('renews an expired access token while the private layout is active', async () => {
    login([], 1000);
    const harness = await RouterTestingHarness.create();
    await harness.navigateByUrl('/app/dashboard');
    await firstValueFrom(auth.state$.pipe(filter(state => state === 'refreshing'), take(1)));
    backend.expectOne(api + '/refresh').flush(response([]));
    harness.detectChanges();
    expect(router.url).toBe('/app/dashboard');
    expect(auth.isLoggedInSync()).toBeTrue();
    expect(harness.routeNativeElement?.querySelector('main')?.hidden).toBeFalse();
  });

  it('returns to login after logout and prevents private navigation', async () => {
    login();
    const harness = await RouterTestingHarness.create();
    await harness.navigateByUrl('/app/dashboard');
    const redirected = firstValueFrom(router.events.pipe(filter(event => event instanceof NavigationEnd), take(1)));
    auth.logout().subscribe();
    backend.expectOne(api + '/logout').flush(null);
    await redirected;
    expect(router.url).toContain('/login?');
    await harness.navigateByUrl('/app/dashboard');
    expect(router.url).toContain('/login?');
  });

  it('filters actual menu links with the route policy and updates them after refresh and logout', () => {
    login();
    const fixture: ComponentFixture<PrivateSidebarComponent> = TestBed.createComponent(PrivateSidebarComponent);
    fixture.componentInstance.navigation.push({label:'Test',items:[
      {label:'Restricted',icon:'lock',available:true,route:'/app/restricted'},
      {label:'Invalid',icon:'lock',available:true,route:'/app/invalid'}
    ]});
    fixture.detectChanges();
    const link = (url: string) => fixture.nativeElement.querySelector('a[href="' + url + '"]');
    expect(link('/app/dashboard')).not.toBeNull();
    expect(link('/app/restricted')).not.toBeNull();
    expect(link('/app/invalid')).toBeNull();
    auth.refreshSession().subscribe();
    backend.expectOne(api + '/refresh').flush(response(['ROLE_READ']));
    fixture.detectChanges();
    expect(link('/app/restricted')).toBeNull();
    expect(link('/app/dashboard')).not.toBeNull();
    auth.endSession();
    fixture.detectChanges();
    expect(link('/app/dashboard')).toBeNull();
    expect(fixture.nativeElement.querySelectorAll('button.future').length).toBe(0);
    fixture.destroy();
  });
});
