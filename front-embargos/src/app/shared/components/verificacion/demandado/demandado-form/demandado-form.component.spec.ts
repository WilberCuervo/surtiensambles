import { ComponentFixture, TestBed } from '@angular/core/testing';

import { DemandadoFormComponent } from './demandado-form.component';

describe('DemandadoFormComponent', () => {
  let component: DemandadoFormComponent;
  let fixture: ComponentFixture<DemandadoFormComponent>;

  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [DemandadoFormComponent]
    })
    .compileComponents();

    fixture = TestBed.createComponent(DemandadoFormComponent);
    component = fixture.componentInstance;
    fixture.detectChanges();
  });

  it('should create', () => {
    expect(component).toBeTruthy();
  });
});
