import { ComponentFixture, TestBed } from '@angular/core/testing';

import { LecturaAutomaticaReiteracionesComponent } from './lectura-automatica-reiteraciones.component';

describe('LecturaAutomaticaReiteracionesComponent', () => {
  let component: LecturaAutomaticaReiteracionesComponent;
  let fixture: ComponentFixture<LecturaAutomaticaReiteracionesComponent>;

  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [LecturaAutomaticaReiteracionesComponent]
    })
    .compileComponents();

    fixture = TestBed.createComponent(LecturaAutomaticaReiteracionesComponent);
    component = fixture.componentInstance;
    fixture.detectChanges();
  });

  it('should create', () => {
    expect(component).toBeTruthy();
  });
});
