import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { PrivateSidebarComponent } from './private-sidebar.component';

describe('PrivateSidebarComponent', () => {
  let fixture: ComponentFixture<PrivateSidebarComponent>;

  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [PrivateSidebarComponent],
      providers: [provideRouter([])]
    }).compileComponents();
    fixture = TestBed.createComponent(PrivateSidebarComponent);
    fixture.detectChanges();
  });

  it('muestra Dashboard como la única ruta disponible y etiqueta los módulos futuros', () => {
    const dashboardLink = fixture.nativeElement.querySelector('a[routerLink="/app/dashboard"]');
    const futureItems = fixture.nativeElement.querySelectorAll('button.future');
    expect(dashboardLink).not.toBeNull();
    expect(futureItems.length).toBeGreaterThan(0);
    expect(fixture.nativeElement.textContent).toContain('Próx.');
  });
});
