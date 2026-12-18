import { ComponentFixture, TestBed } from '@angular/core/testing';

import { VerificacionDesembargosComponent } from './verificacion-desembargos.component';

describe('VerificacionDesembargosComponent', () => {
  let component: VerificacionDesembargosComponent;
  let fixture: ComponentFixture<VerificacionDesembargosComponent>;

  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [VerificacionDesembargosComponent]
    })
    .compileComponents();

    fixture = TestBed.createComponent(VerificacionDesembargosComponent);
    component = fixture.componentInstance;
    fixture.detectChanges();
  });

  it('should create', () => {
    expect(component).toBeTruthy();
  });
});
