import { TestBed } from '@angular/core/testing';

import { VerificacionLaoService } from './verificacion-lao.service';

describe('VerificacionLaoService', () => {
  let service: VerificacionLaoService;

  beforeEach(() => {
    TestBed.configureTestingModule({});
    service = TestBed.inject(VerificacionLaoService);
  });

  it('should be created', () => {
    expect(service).toBeTruthy();
  });
});
