import { TestBed } from '@angular/core/testing';

import { LecturaAutomaticaOficiosService } from './lectura-automatica-oficios.service';

describe('LecturaAutomaticaOficiosService', () => {
  let service: LecturaAutomaticaOficiosService;

  beforeEach(() => {
    TestBed.configureTestingModule({});
    service = TestBed.inject(LecturaAutomaticaOficiosService);
  });

  it('should be created', () => {
    expect(service).toBeTruthy();
  });
});
