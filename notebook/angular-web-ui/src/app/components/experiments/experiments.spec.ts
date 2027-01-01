import {TestBed} from '@angular/core/testing';
import {Experiment} from '../../model/experiment-info';
import {ExperimentStore} from '../../services/experiment.store';
import {RestService} from '../../services/rest.service';
import {CONFIG} from '../../config';
import {Experiments} from './experiments';

describe('Experiments', () => {

  const experiment = (status: string) => ({
    id: 'x', instanceId: 'i', status, started: '2027-01-01T10:00:00', runs: 1, params: {}, partitionings: [], algorithmType: 'clustering'
  }) as unknown as Experiment;

  function render(experiments: Experiment[]) {
    TestBed.configureTestingModule({
      providers: [
        {provide: RestService, useValue: {experimentCsvUrl: () => ''}},
        {provide: CONFIG, useValue: {coordinatorUrl: 'http://host:1'}}
      ]
    });
    const store = TestBed.inject(ExperimentStore);
    store.experiments.set(experiments);
    const fixture = TestBed.createComponent(Experiments);
    fixture.detectChanges();
    return {store, page: fixture.componentInstance};
  }

  it('keeps the new experiment open while another one is refreshed', () => {
    const {store, page} = render([experiment('RUNNING')]);
    expect(page.open()).toBe(false);

    page.open.set(true);
    store.experiments.set([experiment('RUNNING')]);

    expect(page.open()).toBe(true);
  });

  it('opens the new experiment when there is none yet', () => {
    expect(render([]).page.open()).toBe(true);
  });

});
