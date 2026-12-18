import { TestBed } from '@angular/core/testing';

import { UploadOficiosService } from './upload-oficios.service';

describe('UploadOficiosService', () => {
  let service: UploadOficiosService;

  beforeEach(() => {
    TestBed.configureTestingModule({});
    service = TestBed.inject(UploadOficiosService);
  });

  it('should be created', () => {
    expect(service).toBeTruthy();
  });
});
