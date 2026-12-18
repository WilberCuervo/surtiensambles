import { ComponentFixture, TestBed } from '@angular/core/testing';

import { RadicadoFormComponent } from './radicado-form.component';

describe('RadicadoFormComponent', () => {
  let component: RadicadoFormComponent;
  let fixture: ComponentFixture<RadicadoFormComponent>;

  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [RadicadoFormComponent]
    })
    .compileComponents();

    fixture = TestBed.createComponent(RadicadoFormComponent);
    component = fixture.componentInstance;
    fixture.detectChanges();
  });

  it('should create', () => {
    expect(component).toBeTruthy();
  });
});
