import {TestBed} from '@angular/core/testing';
import {of} from 'rxjs';
import {CONFIG} from '../../config';
import {RestService} from '../../services/rest.service';
import {DataPreview} from './data-preview';

describe('DataPreview', () => {

  const preview = {
    columns: [{role: 'id', attribute: null}, {role: 'attribute', attribute: 0}, {role: 'label', attribute: null}],
    rows: [['0', '5.1', '77'], ['1', '4.9', '88']],
    labelCounts: {'88': 50, '77': 100},
    samples: 150,
    attributesAmount: 784
  };
  const dataPreview = vi.fn((..._: unknown[]) => of(preview));

  async function open() {
    TestBed.configureTestingModule({
      providers: [
        {provide: RestService, useValue: {dataPreview}},
        {provide: CONFIG, useValue: {coordinatorUrl: 'http://host:1'}}
      ]
    });
    const fixture = TestBed.createComponent(DataPreview);
    fixture.componentRef.setInput('data', {id: 'd'});
    await fixture.whenStable();
    expect(dataPreview).not.toHaveBeenCalled();
    fixture.componentInstance.open.set(true);
    await fixture.whenStable();
    return fixture;
  }

  beforeEach(() => dataPreview.mockClear());

  it('shows rows with the label column marked, only after it is opened', async () => {
    const element: HTMLElement = (await open()).nativeElement;

    expect([...element.querySelectorAll('thead th')].map(th => th.textContent?.trim())).toEqual(['Id', '0', 'Label']);
    expect([...element.querySelectorAll('td.label')].map(td => td.textContent?.trim())).toEqual(['77', '88']);
    expect(element.textContent).toContain('77 (100), 88 (50)');
    expect(element.textContent).toContain('first 1 of 784');
  });

  it('asks for other random rows', async () => {
    const fixture = await open();
    fixture.componentInstance.part.set('random');
    await fixture.whenStable();
    fixture.componentInstance.again();
    await fixture.whenStable();

    expect(dataPreview.mock.calls.map(call => call[1])).toEqual(['head', 'random', 'random']);
  });

});
