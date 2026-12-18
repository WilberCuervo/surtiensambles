import { ComponentFixture, TestBed } from '@angular/core/testing';

import { CargeOficiosComponent } from './cargue-oficios.component';

describe('CargeOficiosComponent', () => {
  let component: CargeOficiosComponent;
  let fixture: ComponentFixture<CargeOficiosComponent>;

  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [CargeOficiosComponent]
    })
    .compileComponents();

    fixture = TestBed.createComponent(CargeOficiosComponent);
    component = fixture.componentInstance;
    fixture.detectChanges();
  });

  it('should create', () => {
    expect(component).toBeTruthy();
  });
});
