import { ComponentFixture, TestBed } from '@angular/core/testing';

import { LecturaAutomaticaDesembargosComponent } from './lectura-automatica-desembargos.component';

describe('LecturaAutomaticaDesembargosComponent', () => {
  let component: LecturaAutomaticaDesembargosComponent;
  let fixture: ComponentFixture<LecturaAutomaticaDesembargosComponent>;

  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [LecturaAutomaticaDesembargosComponent]
    })
    .compileComponents();

    fixture = TestBed.createComponent(LecturaAutomaticaDesembargosComponent);
    component = fixture.componentInstance;
    fixture.detectChanges();
  });

  it('should create', () => {
    expect(component).toBeTruthy();
  });
});
