import {Experiment, ExperimentSetupInfo} from '../model/experiment-info';
import {Instance} from '../model/instance-info';
import {canRecreate, computerText, difference, nodesText} from './experiment-setup';

const worker = {type: 'worker', cpu: 2, memoryInGb: 3, diskInGb: 10};
const setup = {
  instance: {
    type: 'LOCAL_DOCKER', nodes: [{type: 'master', cpu: 2, memoryInGb: 4, diskInGb: 10}, worker, worker],
    host: {cores: 8, memoryInBytes: 20_000_000_000, processor: 'i5', system: 'Ubuntu', docker: '28.1.1'}
  },
  files: []
} as ExperimentSetupInfo;
const experiment = (changes: Partial<Experiment> = {}) => ({instanceId: 'old', setup, ...changes}) as Experiment;
const instance = (id: string, memory = 3) => ({
  id, nodes: {
    m: {type: 'master', cpu: 2, memory: 4, disk: 10},
    a: {type: 'worker', cpu: 2, memory, disk: 10},
    b: {type: 'worker', cpu: 2, memory, disk: 10}
  }
}) as unknown as Instance;

describe('experiment setup', () => {

  it('describes the nodes and the computer', () => {
    expect(nodesText(experiment())).toBe('2 workers, 2 CPU, 3 GB memory per worker, 4 GB for the master, 10 GB disk');
    expect(computerText(setup)).toBe('i5, 8 cores, 20 GB memory, Ubuntu, Docker 28.1.1');
  });

  it('leaves out what is not recorded', () => {
    expect(nodesText(experiment({setup: null}))).toBe('');
    expect(nodesText(experiment({setup: {...setup, instance: {type: 'MANUAL_SETUP', nodes: [{type: 'worker'}]}}}))).toBe('1 worker');
    expect(computerText({...setup, instance: {...setup.instance, host: null}})).toBe('');
  });

  it('tells when the selected instance differs', () => {
    expect(difference(setup, instance('new'))).toBe('');
    expect(difference(setup, instance('new', 1))).toContain('The selected instance has 2 workers, 2 CPU, 1 GB memory per worker');
    expect(difference(null, instance('new'))).toBe('');
    expect(difference(setup, null)).toBe('');
  });

  it('can recreate only a recorded Docker instance that is gone', () => {
    expect(canRecreate(experiment(), [instance('new')])).toBe(true);
    expect(canRecreate(experiment(), [instance('old')])).toBe(false);
    expect(canRecreate(experiment({setup: null}), [])).toBe(false);
    expect(canRecreate(experiment({setup: {...setup, instance: {...setup.instance, type: 'MANUAL_SETUP'}}}), [])).toBe(false);
  });

});
