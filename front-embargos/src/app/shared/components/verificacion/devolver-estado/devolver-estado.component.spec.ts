import { ComponentFixture, TestBed } from '@angular/core/testing';

import { DevolverEstadoComponent } from './devolver-estado.component';

describe('DevolverEstadoComponent', () => {
  let component: DevolverEstadoComponent;
  let fixture: ComponentFixture<DevolverEstadoComponent>;

  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [DevolverEstadoComponent]
    })
    .compileComponents();

    fixture = TestBed.createComponent(DevolverEstadoComponent);
    component = fixture.componentInstance;
    fixture.detectChanges();
  });

  it('should create', () => {
    expect(component).toBeTruthy();
  });
});
