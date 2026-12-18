import { TestBed } from '@angular/core/testing';
import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { provideRouter, Router } from '@angular/router';
import { RouterTestingHarness } from '@angular/router/testing';
import { routes } from '../app.routes';
import { AuthService } from '../core/services/auth.service';
import { environment } from '../../environments/environment';

describe('Rutas del shell', () => {
  beforeEach(() => TestBed.configureTestingModule({
    providers: [provideRouter(routes), provideHttpClient(), provideHttpClientTesting()]
  }));
  afterEach(() => { TestBed.inject(AuthService).endSession(); TestBed.inject(HttpTestingController).verify(); });

  it('navega entre la entrada pública y el dashboard privado tras autenticarse', async () => {
    const harness = await RouterTestingHarness.create();
    await harness.navigateByUrl('/');
    expect(harness.routeNativeElement?.textContent?.toLowerCase()).toContain('surtiensambles');
    const auth = TestBed.inject(AuthService);
    const backend = TestBed.inject(HttpTestingController);
    auth.login({username: 'sample', password: 'example-password'}).subscribe();
    backend.expectOne(environment.gatewayBaseUrl + environment.authApiPath + '/login').flush({
      token: 'e30.eyJwZXJtaXNzaW9ucyI6W119.test', refreshToken: 'test-refresh', sessionId: 'test-session',
      mfaRequired: false, expiresAt: new Date(Date.now()+60000).toISOString(),
      refreshExpiresAt: new Date(Date.now()+3600000).toISOString()
    });
    backend.expectOne(environment.gatewayBaseUrl + '/api/users/me').flush({username:'sample'});
    await harness.navigateByUrl('/app/dashboard');
    expect(TestBed.inject(Router).url).toBe('/app/dashboard');
    expect(harness.routeNativeElement?.textContent).toContain('Bienvenido a Surtiensambles');
  });

  it('bloquea la navegación anónima directa al dashboard', async () => {
    const harness = await RouterTestingHarness.create();
    await harness.navigateByUrl('/app/dashboard');
    expect(TestBed.inject(Router).parseUrl(TestBed.inject(Router).url).queryParams['returnUrl']).toBe('/app/dashboard');
    expect(TestBed.inject(Router).url).toContain('/login?');
  });
});
