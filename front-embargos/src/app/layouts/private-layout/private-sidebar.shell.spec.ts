import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { of } from 'rxjs';
import { AuthService } from '../../core/services/auth.service';
import { routes } from '../../app.routes';
import { PrivateSidebarComponent } from './private-sidebar.component';

describe('PrivateSidebarComponent', () => {
  let fixture: ComponentFixture<PrivateSidebarComponent>;

  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [PrivateSidebarComponent],
      providers: [provideRouter(routes), { provide: AuthService, useValue: {
        state$: of('authenticated'), isLoggedInSync: () => true, getDecodedToken: () => ({permissions: []})
      }}]
    }).compileComponents();
    fixture = TestBed.createComponent(PrivateSidebarComponent);
    fixture.detectChanges();
  });

  it('muestra Dashboard como la única ruta disponible y etiqueta los módulos futuros', () => {
    const dashboardLink = fixture.nativeElement.querySelector('a[href="/app/dashboard"]');
    const futureItems = fixture.nativeElement.querySelectorAll('button.future');
    expect(dashboardLink).not.toBeNull();
    expect(futureItems.length).toBeGreaterThan(0);
    expect(fixture.nativeElement.textContent).toContain('Próx.');
  });
});
