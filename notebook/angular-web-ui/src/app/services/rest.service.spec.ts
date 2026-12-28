import {HttpClientTestingModule, HttpTestingController} from '@angular/common/http/testing';
import {TestBed} from '@angular/core/testing';
import {RestService} from './rest.service';

describe('RestService data upload', () => {

  let service: RestService;
  let http: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({imports: [HttpClientTestingModule]});
    service = TestBed.inject(RestService);
    http = TestBed.inject(HttpTestingController);
  });

  function upload(idIndex?: number | null, seed?: number): FormData {
    service.dataUpload(new File(['1,2'], 'data.csv'), ',', 1, idIndex, false, true, undefined, undefined, seed)
      .subscribe();
    return http.expectOne(r => r.url.endsWith('/data/load/file')).request.body;
  }

  it('omits an empty id index', () => {
    expect(upload(null).has('idIndex')).toBeFalse();
  });

  it('sends id index 0', () => {
    expect(upload(0).get('idIndex')).toBe('0');
  });

  it('sends the seed as seed', () => {
    const body = upload(null, 7);
    expect(body.get('seed')).toBe('7');
    expect(body.has('expandAmount')).toBeFalse();
  });

  it('reads the upload response as text', () => {
    service.dataUpload(new File(['1,2'], 'data.csv'), ',', 1).subscribe();

    expect(http.expectOne(r => r.url.endsWith('/data/load/file')).request.responseType).toBe('text');
  });

});
