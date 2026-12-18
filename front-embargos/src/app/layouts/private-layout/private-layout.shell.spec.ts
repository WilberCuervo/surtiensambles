import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { of } from 'rxjs';
import { AuthService } from '../../core/services/auth.service';
import { routes } from '../../app.routes';
import { PrivateLayoutComponent } from './private-layout.component';

describe('PrivateLayoutComponent', () => {
  let fixture: ComponentFixture<PrivateLayoutComponent>;

  beforeEach(async () => {
    const mediaQuery = { matches: true, addEventListener: () => undefined, removeEventListener: () => undefined,
      addListener: () => undefined, removeListener: () => undefined } as unknown as MediaQueryList;
    spyOn(window, 'matchMedia').and.returnValue(mediaQuery);
    await TestBed.configureTestingModule({
      imports: [PrivateLayoutComponent],
      providers: [provideRouter(routes), { provide: AuthService, useValue: {
        state$: of('authenticated'), profile$: of(null), isLoggedIn: () => of(true),
        isLoggedInSync: () => true, getDecodedToken: () => ({permissions: []})
      }}]
    }).compileComponents();
    fixture = TestBed.createComponent(PrivateLayoutComponent);
    fixture.detectChanges();
  });

  it('abre y cierra el panel móvil sin ocultar el contenido', () => {
    const component = fixture.componentInstance;
    component.toggleNavigation();
    fixture.detectChanges();
    expect(component.mobileOpen).toBeTrue();
    expect(fixture.nativeElement.querySelector('.backdrop')).not.toBeNull();
    component.closeMobileMenu();
    fixture.detectChanges();
    expect(component.mobileOpen).toBeFalse();
    expect(fixture.nativeElement.querySelector('.content')).not.toBeNull();
  });
});
