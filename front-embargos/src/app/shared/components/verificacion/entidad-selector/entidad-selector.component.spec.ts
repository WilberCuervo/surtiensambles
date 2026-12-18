import { ComponentFixture, TestBed } from '@angular/core/testing';

import { EntidadSelectorComponent } from './entidad-selector.component';

describe('EntidadSelectorComponent', () => {
  let component: EntidadSelectorComponent;
  let fixture: ComponentFixture<EntidadSelectorComponent>;

  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [EntidadSelectorComponent]
    })
    .compileComponents();

    fixture = TestBed.createComponent(EntidadSelectorComponent);
    component = fixture.componentInstance;
    fixture.detectChanges();
  });

  it('should create', () => {
    expect(component).toBeTruthy();
  });
});
