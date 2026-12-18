import { TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { RouterTestingHarness } from '@angular/router/testing';
import { routes } from '../app.routes';
import { AccessPortalComponent } from '../features/auth/access-portal/access-portal.component';
import { DashboardComponent } from '../features/dashboard/dashboard/dashboard.component';

describe('Rutas del shell', () => {
  beforeEach(() => TestBed.configureTestingModule({
    providers: [provideRouter(routes)]
  }));

  it('navega entre la entrada pública y el dashboard privado', async () => {
    const harness = await RouterTestingHarness.create();
    await harness.navigateByUrl('/', AccessPortalComponent);
    expect(harness.routeNativeElement?.textContent).toContain('Surtiensambles');
    await harness.navigateByUrl('/app/dashboard', DashboardComponent);
    expect(harness.routeNativeElement?.textContent).toContain('Bienvenido a Surtiensambles');
  });
});
