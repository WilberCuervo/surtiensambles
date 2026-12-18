import { ComponentFixture, TestBed } from '@angular/core/testing';

import { VerificacionEmbargosComponent } from './verificacion-embargos.component';

describe('VerificacionEmbargosComponent', () => {
  let component: VerificacionEmbargosComponent;
  let fixture: ComponentFixture<VerificacionEmbargosComponent>;

  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [VerificacionEmbargosComponent]
    })
    .compileComponents();

    fixture = TestBed.createComponent(VerificacionEmbargosComponent);
    component = fixture.componentInstance;
    fixture.detectChanges();
  });

  it('should create', () => {
    expect(component).toBeTruthy();
  });
});
