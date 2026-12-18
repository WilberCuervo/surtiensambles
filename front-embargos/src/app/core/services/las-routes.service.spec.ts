import { TestBed } from '@angular/core/testing';

import { LasRoutesService } from './las-routes.service';

describe('LasRoutesService', () => {
  let service: LasRoutesService;

  beforeEach(() => {
    TestBed.configureTestingModule({});
    service = TestBed.inject(LasRoutesService);
  });

  it('should be created', () => {
    expect(service).toBeTruthy();
  });
});
