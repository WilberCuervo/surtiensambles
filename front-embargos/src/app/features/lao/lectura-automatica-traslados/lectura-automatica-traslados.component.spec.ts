import { ComponentFixture, TestBed } from '@angular/core/testing';

import { LecturaAutomaticaTrasladosComponent } from './lectura-automatica-traslados.component';

describe('LecturaAutomaticaTrasladosComponent', () => {
  let component: LecturaAutomaticaTrasladosComponent;
  let fixture: ComponentFixture<LecturaAutomaticaTrasladosComponent>;

  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [LecturaAutomaticaTrasladosComponent]
    })
    .compileComponents();

    fixture = TestBed.createComponent(LecturaAutomaticaTrasladosComponent);
    component = fixture.componentInstance;
    fixture.detectChanges();
  });

  it('should create', () => {
    expect(component).toBeTruthy();
  });
});
