import { ComponentFixture, TestBed } from '@angular/core/testing';

import { VerificacionTrasladosComponent } from './verificacion-traslados.component';

describe('VerificacionTrasladosComponent', () => {
  let component: VerificacionTrasladosComponent;
  let fixture: ComponentFixture<VerificacionTrasladosComponent>;

  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [VerificacionTrasladosComponent]
    })
    .compileComponents();

    fixture = TestBed.createComponent(VerificacionTrasladosComponent);
    component = fixture.componentInstance;
    fixture.detectChanges();
  });

  it('should create', () => {
    expect(component).toBeTruthy();
  });
});
