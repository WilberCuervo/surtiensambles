import { HTTP_INTERCEPTORS, HttpClient, provideHttpClient, withInterceptorsFromDi } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { fakeAsync, TestBed, tick } from '@angular/core/testing';
import { Router } from '@angular/router';
import { AuthService, AuthResponse, UserProfile } from '../services/auth.service';
import { AuthInterceptor } from './auth.interceptor';
import { environment } from '../../../environments/environment';

describe('AuthInterceptor and session lifecycle', () => {
  const base = environment.gatewayBaseUrl;
  const api = base + environment.authApiPath;
  const resource = base + '/api/products';
  const user: UserProfile = { id: 1, username: 'sample-user', email: 'sample@example.test',
    status: 'ACTIVE', emailVerifiedAt: null, createdAt: '', updatedAt: '' };
  let auth: AuthService;
  let http: HttpClient;
  let backend: HttpTestingController;
  let router: jasmine.SpyObj<Router>;

  function response(suffix = 'a', sessionId = 'session-a', lifetime = 60000): AuthResponse {
    return { token: 'access-' + suffix, refreshToken: 'refresh-' + suffix, sessionId,
      mfaRequired: false, expiresAt: new Date(Date.now() + lifetime).toISOString(),
      refreshExpiresAt: new Date(Date.now() + 3600000).toISOString() };
  }

  function login(suffix = 'a', id = 'session-a', lifetime = 60000): void {
    auth.login({ username: 'sample-user', password: 'example-password' }).subscribe();
    backend.expectOne(api + '/login').flush(response(suffix, id, lifetime));
    backend.expectOne(base + '/api/users/me').flush(user);
  }

  function request(url = resource): jasmine.Spy {
    const error = jasmine.createSpy('request error');
    http.get(url).subscribe({ error });
    return error;
  }

  function unauthorized(url = resource): void {
    backend.expectOne(url).flush({}, { status: 401, statusText: 'Unauthorized' });
  }

  function rotate(): void {
    const refresh = backend.expectOne(api + '/refresh');
    expect(refresh.request.body).toEqual({ refreshToken: 'refresh-a' });
    expect(refresh.request.headers.has('Authorization')).toBeFalse();
    refresh.flush(response('b'));
  }

  beforeEach(() => {
    router = jasmine.createSpyObj<Router>('Router', ['navigateByUrl']);
    router.navigateByUrl.and.resolveTo(true);
    TestBed.configureTestingModule({ providers: [
      provideHttpClient(withInterceptorsFromDi()), provideHttpClientTesting(),
      { provide: HTTP_INTERCEPTORS, useClass: AuthInterceptor, multi: true },
      { provide: Router, useValue: router },
    ] });
    auth = TestBed.inject(AuthService);
    http = TestBed.inject(HttpClient);
    backend = TestBed.inject(HttpTestingController);
  });

  afterEach(() => { auth.endSession(); backend.verify(); });

  it('adds Bearer to authorized Gateway API requests', () => {
    login(); request();
    const req = backend.expectOne(resource);
    expect(req.request.headers.get('Authorization')).toBe('Bearer access-a');
    req.flush({});
  });

  it('does not send Bearer or refresh for external and similar origins', () => {
    login();
    for (const url of ['https://external.example.test/api/products', base.replace(':8080', ':8081') + '/api/products',
      'http://localhost.evil.test:8080/api/products', base + '/outside', '/api/products']) {
      request(url);
      const req = backend.expectOne(url);
      expect(req.request.headers.has('Authorization')).toBeFalse();
      req.flush({}, { status: 401, statusText: 'Unauthorized' });
    }
    backend.expectNone(api + '/refresh');
  });

  it('resolves relative requests against the actual browser origin', () => {
    login();
    const original = environment.gatewayBaseUrl;
    try {
      environment.gatewayBaseUrl = window.location.origin;
      request('/api/products');
      const req = backend.expectOne('/api/products');
      expect(req.request.headers.get('Authorization')).toBe('Bearer access-a');
      req.flush({});
    } finally {
      environment.gatewayBaseUrl = original;
    }
  });

  it('excludes public endpoints using exact paths', () => {
    login();
    for (const path of ['/login', '/mfa/verify', '/mfa/resend', '/refresh']) {
      http.post(api + path + '?example=1', {}).subscribe();
      const req = backend.expectOne(api + path + '?example=1');
      expect(req.request.headers.has('Authorization')).toBeFalse();
      req.flush({});
    }
    request(api + '/login-extra');
    const protectedReq = backend.expectOne(api + '/login-extra');
    expect(protectedReq.request.headers.get('Authorization')).toBe('Bearer access-a');
    protectedReq.flush({});
  });

  it('completes MFA before establishing an authenticated profile', () => {
    auth.login({username: 'sample-user', password: 'example-password'}).subscribe();
    backend.expectOne(api + '/login').flush({mfaRequired: true, challengeId: 'challenge-a'});
    expect(auth.hasPendingMfa()).toBeTrue();
    expect(auth.getToken()).toBeNull();
    auth.verifyMfa('123456').subscribe();
    backend.expectOne(api + '/mfa/verify').flush(response());
    backend.expectOne(base + '/api/users/me').flush(user);
    expect(auth.isLoggedInSync()).toBeTrue();
    expect(auth.hasPendingMfa()).toBeFalse();
  });

  it('shares one rotation and retries concurrent 401 requests', () => {
    login(); request(); request(resource + '/2');
    unauthorized(); unauthorized(resource + '/2'); rotate();
    for (const url of [resource, resource + '/2']) {
      const req = backend.expectOne(url);
      expect(req.request.headers.get('Authorization')).toBe('Bearer access-b');
      req.flush({});
    }
  });

  it('uses the already rotated token for a late 401', () => {
    login(); request(); request(resource + '/2');
    unauthorized(); rotate(); backend.expectOne(resource).flush({});
    unauthorized(resource + '/2');
    const retry = backend.expectOne(resource + '/2');
    expect(retry.request.headers.get('Authorization')).toBe('Bearer access-b');
    retry.flush({});
    backend.expectNone(api + '/refresh');
  });

  for (const status of [403, 500]) {
    it('preserves the session when the retry returns ' + status, () => {
      login(); const error = request(); unauthorized(); rotate();
      backend.expectOne(resource).flush({}, { status, statusText: 'Error' });
      expect(error).toHaveBeenCalled();
      expect(auth.getToken()).toBe('access-b');
      expect(router.navigateByUrl).not.toHaveBeenCalled();
    });
  }

  it('ends the matching session after a second 401', () => {
    login(); request(); unauthorized(); rotate(); unauthorized();
    expect(auth.hasSession()).toBeFalse();
    backend.expectNone(api + '/refresh');
  });

  it('ends a session with an invalid refresh', () => {
    login(); request(); unauthorized();
    backend.expectOne(api + '/refresh').flush({code: 'INVALID_REFRESH_TOKEN'}, {status: 401, statusText: 'Unauthorized'});
    expect(auth.hasSession()).toBeFalse();
  });

  it('blocks reuse after an indeterminate refresh', () => {
    login(); request(); unauthorized();
    backend.expectOne(api + '/refresh').error(new ProgressEvent('network error'));
    expect(auth.getToken()).toBeNull();
    auth.refreshSession().subscribe({error: () => {}});
    backend.expectNone(api + '/refresh');
    expect(router.navigateByUrl).toHaveBeenCalledWith('/login');
  });

  it('blocks reuse after a refresh timeout', fakeAsync(() => {
    login(); request(); unauthorized();
    const refresh = backend.expectOne(api + '/refresh');
    tick(20000);
    expect(refresh.cancelled).toBeTrue();
    expect(auth.getToken()).toBeNull();
    auth.refreshSession().subscribe({error: () => {}});
    backend.expectNone(api + '/refresh');
    auth.endSession();
  }));

  it('blocks reuse after an ambiguous server response', () => {
    login(); request(); unauthorized();
    backend.expectOne(api + '/refresh').flush({}, {status: 503, statusText: 'Unavailable'});
    auth.state$.subscribe(state => expect(state).toBe('unavailable')).unsubscribe();
    auth.refreshSession().subscribe({error: () => {}});
    backend.expectNone(api + '/refresh');
  });

  it('renews before sending an expired access token', fakeAsync(() => {
    login('a', 'session-a', 10); tick(11);
    expect(auth.getToken()).toBeNull();
    request(); backend.expectNone(resource);
    rotate();
    const retry = backend.expectOne(resource);
    expect(retry.request.headers.get('Authorization')).toBe('Bearer access-b');
    retry.flush({});
    auth.endSession();
  }));

  it('does not allow an old refresh to clear a new login', () => {
    login(); request(); unauthorized();
    const oldRefresh = backend.expectOne(api + '/refresh');
    login('new', 'session-new');
    oldRefresh.flush(response('b'));
    expect(auth.getToken()).toBe('access-new');
    backend.expectNone(resource);
  });

  it('does not retry old requests using a new login', () => {
    login(); request();
    const old = backend.expectOne(resource);
    login('new', 'session-new');
    old.flush({}, {status: 401, statusText: 'Unauthorized'});
    backend.expectNone(api + '/refresh');
    backend.expectNone(resource);
    expect(auth.getToken()).toBe('access-new');
  });

  it('does not clear a new session when a previous logout fails', () => {
    login();
    auth.logout().subscribe({error: () => {}});
    const old = backend.expectOne(api + '/logout');
    expect(old.request.headers.get('Authorization')).toBe('Bearer access-a');
    login('new', 'session-new');
    old.flush({}, {status: 500, statusText: 'Error'});
    expect(auth.getToken()).toBe('access-new');
  });

  it('discards a concurrent renewal after logout', () => {
    login(); request(); unauthorized();
    const refresh = backend.expectOne(api + '/refresh');
    auth.logout().subscribe();
    const logout = backend.expectOne(api + '/logout');
    expect(logout.request.body).toEqual({refreshToken: 'refresh-a'});
    logout.flush(null);
    refresh.flush(response('b'));
    expect(auth.hasSession()).toBeFalse();
    backend.expectNone(resource);
  });

  it('discards an old profile after a new login', () => {
    login();
    auth.loadProfile().subscribe({error: () => {}});
    const old = backend.expectOne(base + '/api/users/me');
    login('new', 'session-new');
    old.flush({...user, username: 'old'});
    expect(auth.getToken()).toBe('access-new');
    auth.profile$.subscribe(profile => expect(profile?.username).toBe(user.username)).unsubscribe();
  });

  it('discards an old MFA response after a new login', () => {
    auth.login({username: 'sample-user', password: 'example-password'}).subscribe();
    backend.expectOne(api + '/login').flush({mfaRequired: true, challengeId: 'challenge-a'});
    auth.verifyMfa('123456').subscribe({error: () => {}});
    const old = backend.expectOne(api + '/mfa/verify');
    login('new', 'session-new');
    old.flush(response());
    expect(auth.getToken()).toBe('access-new');
    backend.expectNone(base + '/api/users/me');
  });

  it('discards an old login response', () => {
    auth.login({username: 'sample-user', password: 'example-password'}).subscribe({error: () => {}});
    const old = backend.expectOne(api + '/login');
    login('new', 'session-new');
    old.flush(response());
    expect(auth.getToken()).toBe('access-new');
  });
});
