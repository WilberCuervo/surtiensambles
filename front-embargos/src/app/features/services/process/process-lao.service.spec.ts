import { TestBed } from '@angular/core/testing';

import { ProcessLaoService } from './process-lao.service';

describe('ProcessLaoServiceService', () => {
  let service: ProcessLaoService;

  beforeEach(() => {
    TestBed.configureTestingModule({});
    service = TestBed.inject(ProcessLaoService);
  });

  it('should be created', () => {
    expect(service).toBeTruthy();
  });
});
