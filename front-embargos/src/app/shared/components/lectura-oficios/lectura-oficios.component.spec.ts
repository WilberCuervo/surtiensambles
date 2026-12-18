import { ComponentFixture, TestBed } from '@angular/core/testing';

import { LecturaOficiosComponent } from './lectura-oficios.component';

describe('LecturaOficiosComponent', () => {
  let component: LecturaOficiosComponent;
  let fixture: ComponentFixture<LecturaOficiosComponent>;

  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [LecturaOficiosComponent]
    })
    .compileComponents();

    fixture = TestBed.createComponent(LecturaOficiosComponent);
    component = fixture.componentInstance;
    fixture.detectChanges();
  });

  it('should create', () => {
    expect(component).toBeTruthy();
  });
});
