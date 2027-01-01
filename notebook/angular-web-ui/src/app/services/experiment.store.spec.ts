import {HttpErrorResponse} from '@angular/common/http';
import {TestBed} from '@angular/core/testing';
import {of, throwError} from 'rxjs';
import {CONFIG} from '../config';
import {ExperimentStore} from './experiment.store';
import {RestService} from './rest.service';

describe('ExperimentStore', () => {

  const instance = {id: 'i', nodes: {}, info: {dataScatter: {}, algorithmScatter: [], distanceFunctionScatter: []}};
  const run = {id: 'r', instanceId: 'i', algorithmId: 'a', trainDataId: 'd', status: 'STARTED', started: '2026-12-28T10:00:00'};
  const stats = {time: {ddmTotalProcessing: 5}};
  const fail = () => throwError(() => new HttpErrorResponse({status: 400, error: 'not-ok'}));

  let rest: Record<string, ReturnType<typeof vi.fn>>;
  let store: ExperimentStore;

  beforeEach(() => {
    vi.useFakeTimers();
    rest = {
      instanceLoadInfo: vi.fn(() => of({i: instance})),
      instanceStatus: vi.fn(() => of('ok')),
      instanceConfigUpdate: vi.fn(() => of('ok')),
      algorithmLoadInfo: vi.fn(() => of({a: {id: 'a', algorithmType: 'clustering'}})),
      dataLoadInfo: vi.fn(() => of({})),
      dataDistanceFunctionsLoadInfo: vi.fn(() => of({})),
      dataPartitioningStrategiesLoadInfo: vi.fn(() => of({s: {id: 's', strategyName: 'own'}})),
      dataBuiltInStrategiesLoadInfo: vi.fn(() => of([{strategyName: 'uniform'}])),
      dataPreview: vi.fn(() => of({labelCounts: {'9': 1, '10': 2}})),
      experimentLoadInfo: vi.fn(() => of([])),
      experimentGet: vi.fn(),
      executionLoadInfo: vi.fn(() => of({r: run})),
      executionStatus: vi.fn(() => of({...run, status: 'FINISHED'})),
      executionCollectResults: vi.fn(() => of('ok')),
      resultsStats: vi.fn(() => of(stats)),
      resultsSaved: vi.fn(() => of({})),
      resultsValidate: vi.fn(() => of({ARI: 0.5}))
    };
    TestBed.configureTestingModule({
      providers: [
        {provide: RestService, useValue: rest},
        {provide: CONFIG, useValue: {coordinatorUrl: 'http://host:1'}}
      ]
    });
    store = TestBed.inject(ExperimentStore);
  });

  afterEach(() => {
    store.ngOnDestroy();
    vi.useRealTimers();
  });

  it('knows built-in and uploaded strategies by name', async () => {
    await store.load();

    expect(store.strategy('uniform')).toEqual({strategyName: 'uniform'});
    expect(store.strategy('own')?.strategyName).toBe('own');
  });

  it('opens the first unfinished step once', async () => {
    await store.load();
    expect(store.section()).toBe('data');

    store.section.set('results');
    await store.load();
    expect(store.section()).toBe('results');
  });

  it('asks for the labels of a dataset once', async () => {
    await store.loadLabels('d');
    await store.loadLabels('d');

    expect(store.labels()['d']).toEqual(['9', '10']);
    expect(rest['dataPreview']).toHaveBeenCalledTimes(1);
  });

  it('shows a new instance as starting until it responds', async () => {
    rest['instanceStatus'].mockImplementationOnce(fail);
    await store.load();
    await vi.advanceTimersByTimeAsync(0);
    expect(store.health()['i']).toBe('starting');

    await vi.advanceTimersByTimeAsync(2000);
    expect(store.health()['i']).toBe('ready');
  });

  it('gives up on an instance after 60 seconds', async () => {
    rest['instanceStatus'].mockImplementation(fail);
    await store.load();

    await vi.advanceTimersByTimeAsync(58_000);
    expect(store.health()['i']).toBe('starting');
    await vi.advanceTimersByTimeAsync(6_000);
    expect(store.health()['i']).toBe('not-responding');
  });

  it('follows a run until it finishes, then collects results and calculates metrics', async () => {
    await store.load();
    expect(store.runs()[0].status).toBe('STARTED');

    await vi.advanceTimersByTimeAsync(2100);

    expect(store.runs()[0].status).toBe('FINISHED');
    expect(store.stats()['r']).toEqual(stats);
    expect(store.metrics()['r']).toEqual({ARI: 0.5});

    rest['executionStatus'].mockClear();
    await vi.advanceTimersByTimeAsync(10_000);
    expect(rest['executionStatus']).not.toHaveBeenCalled();
  });

  it('calculates AMI only when asked, because it can take minutes', async () => {
    await store.load();
    await vi.advanceTimersByTimeAsync(4000);
    expect(rest['resultsValidate']).toHaveBeenCalledExactlyOnceWith('r', ['ARI']);

    rest['resultsValidate'].mockImplementation(() => of({ARI: 0.5, AMI: 0.6}));
    const calculation = store.calculateAmi('r');
    expect(store.calculatingAmi()['r']).toBe(true);
    await calculation;

    expect(rest['resultsValidate']).toHaveBeenLastCalledWith('r', ['ARI', 'AMI']);
    expect(store.metrics()['r']).toEqual({ARI: 0.5, AMI: 0.6});
    expect(store.calculatingAmi()['r']).toBe(false);
  });

  it('uses saved metrics instead of calculating them again', async () => {
    rest['resultsSaved'].mockImplementation(() => of({ARI: 0.7}));
    rest['executionLoadInfo'].mockImplementation(() => of({r: {...run, status: 'FINISHED'}}));
    await store.load();
    store.selectRun('r');
    await vi.advanceTimersByTimeAsync(100);

    expect(store.metrics()['r']).toEqual({ARI: 0.7});
    expect(rest['resultsValidate']).not.toHaveBeenCalled();
  });

  describe('with an experiment', () => {

    const experiment = (status: string, runs: object[]) => ({
      id: 'x', instanceId: 'i', status, started: '2027-01-01T10:00:00', runs: 2, partitionings: [{code: 'iid-u', runs}]
    });
    const single = {...run, id: 'single'};

    beforeEach(() => {
      rest['executionLoadInfo'].mockImplementation(() => of({r: {...run, status: 'FINISHED'}, single: {...single, status: 'FAILED'}}));
      rest['experimentLoadInfo'].mockImplementation(() => of([experiment('RUNNING', [{executionId: 'r', status: 'STARTED'}])]));
      rest['experimentGet'].mockImplementation(() =>
        of(experiment('FINISHED', [{executionId: 'r', status: 'FINISHED'}, {executionId: 'r2', status: 'FINISHED'}])));
    });

    it('leaves its runs out of the list and does not load them one by one', async () => {
      await store.load();

      expect(store.runs().map(({id}) => id)).toEqual(['single']);
      expect(store.selectedRunId()).toBe('single');
      expect(rest['resultsSaved']).not.toHaveBeenCalled();
    });

    it('follows it until it ends, and the instance is busy meanwhile', async () => {
      await store.load();
      expect(store.busy()).toBe(true);

      await vi.advanceTimersByTimeAsync(2100);
      expect(store.experiments()[0].status).toBe('FINISHED');
      expect(store.busy()).toBe(false);

      await vi.advanceTimersByTimeAsync(10_000);
      expect(rest['experimentGet']).toHaveBeenCalledTimes(1);
    });

    it('follows a waiting one, which does not block the instance', async () => {
      rest['experimentLoadInfo'].mockImplementation(() => of([experiment('QUEUED', [])]));
      await store.load();
      expect(store.busy()).toBe(false);
      expect(store.ahead()).toBe(1);

      await vi.advanceTimersByTimeAsync(2100);
      expect(store.experiments()[0].status).toBe('FINISHED');
      expect(store.ahead()).toBe(0);
    });

    it('keeps asking after an error', async () => {
      rest['experimentGet'].mockImplementationOnce(fail);
      await store.load();
      await vi.advanceTimersByTimeAsync(4100);

      expect(store.experiments()[0].status).toBe('FINISHED');
    });

    it('loads one of its runs when asked', async () => {
      await store.load();
      await store.loadRun('r2');

      expect(rest['executionStatus']).toHaveBeenCalledWith('r2');
      expect(store.execution('r2')?.status).toBe('FINISHED');
      expect(store.stats()['r']).toEqual(stats);
    });

  });

  it('says when the coordinator does not respond', async () => {
    rest['instanceLoadInfo'].mockImplementation(() => throwError(() => new HttpErrorResponse({status: 0})));

    await store.load();

    expect(store.connected()).toBe(false);
  });

});
