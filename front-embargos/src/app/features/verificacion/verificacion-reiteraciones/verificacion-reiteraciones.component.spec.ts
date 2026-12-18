import { ComponentFixture, TestBed } from '@angular/core/testing';

import { VerificacionReiteracionesComponent } from './verificacion-reiteraciones.component';

describe('VerificacionReiteracionesComponent', () => {
  let component: VerificacionReiteracionesComponent;
  let fixture: ComponentFixture<VerificacionReiteracionesComponent>;

  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [VerificacionReiteracionesComponent]
    })
    .compileComponents();

    fixture = TestBed.createComponent(VerificacionReiteracionesComponent);
    component = fixture.componentInstance;
    fixture.detectChanges();
  });

  it('should create', () => {
    expect(component).toBeTruthy();
  });
});
