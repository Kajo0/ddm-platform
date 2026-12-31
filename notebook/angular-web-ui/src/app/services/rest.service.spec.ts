import {provideHttpClient} from '@angular/common/http';
import {HttpTestingController, provideHttpClientTesting} from '@angular/common/http/testing';
import {TestBed} from '@angular/core/testing';
import {CONFIG} from '../config';
import {DataUpload, RestService} from './rest.service';

describe('RestService', () => {

  let service: RestService;
  let http: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [
        provideHttpClient(),
        provideHttpClientTesting(),
        {provide: CONFIG, useValue: {coordinatorUrl: 'http://host:1'}}
      ]
    });
    service = TestBed.inject(RestService);
    http = TestBed.inject(HttpTestingController);
  });

  function upload(options: Partial<DataUpload> = {}) {
    service.dataUpload(new File(['1,2'], 'data.csv'), {
      separator: ',', labelIndex: 1, deductType: true, vectorizeStrings: false, ...options
    }).subscribe();
    return http.expectOne('http://host:1/coordinator/command/data/load/file').request;
  }

  it('omits empty values of an upload', () => {
    const body = upload({idIndex: null, seed: null}).body as FormData;

    expect(body.has('idIndex')).toBe(false);
    expect(body.has('seed')).toBe(false);
  });

  it('sends id index 0', () => {
    expect((upload({idIndex: 0}).body as FormData).get('idIndex')).toBe('0');
  });

  it('sends the seed as seed', () => {
    const body = upload({seed: 7}).body as FormData;

    expect(body.get('seed')).toBe('7');
    expect(body.has('expandAmount')).toBe(false);
  });

  it('sends type detection also when it is turned off', () => {
    expect((upload({deductType: false}).body as FormData).get('deductType')).toBe('false');
  });

  it('reads the upload response as text', () => {
    expect(upload().responseType).toBe('text');
  });

  it('loads data from a url', () => {
    service.dataLoadUri('http://x/iris.csv', {separator: ',', labelIndex: 4, deductType: true, vectorizeStrings: false})
      .subscribe();

    const request = http.expectOne(r => r.url.endsWith('/data/load/uri')).request;
    expect(request.method).toBe('PUT');
    expect(request.params.get('dataUri')).toBe('http://x/iris.csv');
    expect(request.params.get('labelIndex')).toBe('4');
  });

  it('sends no distance function when none is chosen', () => {
    service.dataScatter('i', 'd', {strategy: 'uniform', typeCode: 'train', distanceFunction: null}).subscribe();

    const body = http.expectOne(r => r.url.endsWith('/data/scatter/i/d')).request.body as FormData;
    expect(body.has('distanceFunction')).toBe(false);
  });

  it('asks for a part of a dataset', () => {
    service.dataPreview('d', 'tail', 10).subscribe();

    const request = http.expectOne(r => r.url.endsWith('/data/d/preview')).request;
    expect(request.params.get('part')).toBe('tail');
    expect(request.params.get('rows')).toBe('10');
  });

});
