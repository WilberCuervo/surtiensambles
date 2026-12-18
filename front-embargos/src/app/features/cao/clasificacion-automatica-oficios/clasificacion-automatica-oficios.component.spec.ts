import { ComponentFixture, TestBed } from '@angular/core/testing';

import { ClasificacionAutomaticaOficiosComponent } from './clasificacion-automatica-oficios.component';

describe('ClasificacionAutomaticaOficiosComponent', () => {
  let component: ClasificacionAutomaticaOficiosComponent;
  let fixture: ComponentFixture<ClasificacionAutomaticaOficiosComponent>;

  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [ClasificacionAutomaticaOficiosComponent]
    })
    .compileComponents();

    fixture = TestBed.createComponent(ClasificacionAutomaticaOficiosComponent);
    component = fixture.componentInstance;
    fixture.detectChanges();
  });

  it('should create', () => {
    expect(component).toBeTruthy();
  });
});
