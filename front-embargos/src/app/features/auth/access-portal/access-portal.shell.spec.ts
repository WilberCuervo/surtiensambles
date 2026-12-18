import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { AccessPortalComponent } from './access-portal.component';

describe('AccessPortalComponent', () => {
  let fixture: ComponentFixture<AccessPortalComponent>;

  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [AccessPortalComponent],
      providers: [provideRouter([])]
    }).compileComponents();
    fixture = TestBed.createComponent(AccessPortalComponent);
    fixture.detectChanges();
  });

  it('presenta el portal público sin simular una sesión', () => {
    const content = fixture.nativeElement.textContent;
    expect(content).toContain('Surtiensambles');
    expect(content).toContain('Navegación demostrativa');
    expect(content).toContain('no hay sesión ni datos conectados');
  });

  it('ofrece navegación visual al dashboard', () => {
    const link = fixture.nativeElement.querySelector('a[routerLink="/app/dashboard"]');
    expect(link).withContext('Debe existir un acceso visual al shell').not.toBeNull();
  });
});
