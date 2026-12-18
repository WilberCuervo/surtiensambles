import { ComponentFixture, TestBed } from '@angular/core/testing';
import { DashboardComponent } from './dashboard.component';

describe('DashboardComponent shell', () => {
  let fixture: ComponentFixture<DashboardComponent>;

  beforeEach(async () => {
    await TestBed.configureTestingModule({ imports: [DashboardComponent] }).compileComponents();
    fixture = TestBed.createComponent(DashboardComponent);
    fixture.detectChanges();
  });

  it('presenta las seis áreas futuras sin métricas operativas', () => {
    const cards = fixture.nativeElement.querySelectorAll('app-module-card');
    const content = fixture.nativeElement.textContent;
    expect(cards.length).toBe(6);
    expect(content).toContain('Sin datos demostrativos');
    expect(content).toContain('indicadores operativos se incorporarán');
  });
});
