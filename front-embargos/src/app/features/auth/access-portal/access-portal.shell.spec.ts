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
    expect(content.toLowerCase()).toContain('surtiensambles');
    expect(content).toContain('Inicia sesión para continuar');
    expect(content).toContain('código de seguridad');
  });

  it('ofrece inicio de sesión y no un enlace privado directo', () => {
    const link = fixture.nativeElement.querySelector('a[routerLink="/login"]');
    expect(link).withContext('Debe existir un acceso de autenticación').not.toBeNull();
    expect(fixture.nativeElement.querySelector('a[routerLink="/app/dashboard"]')).toBeNull();
  });
});
