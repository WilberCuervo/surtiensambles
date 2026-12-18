import { ComponentFixture, TestBed } from '@angular/core/testing';

import { DemandadosTableComponent } from './demandados-table.component';

describe('DemandadosTableComponent', () => {
  let component: DemandadosTableComponent;
  let fixture: ComponentFixture<DemandadosTableComponent>;

  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [DemandadosTableComponent]
    })
    .compileComponents();

    fixture = TestBed.createComponent(DemandadosTableComponent);
    component = fixture.componentInstance;
    fixture.detectChanges();
  });

  it('should create', () => {
    expect(component).toBeTruthy();
  });
});
