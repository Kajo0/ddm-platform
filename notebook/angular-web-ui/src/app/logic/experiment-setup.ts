import {Experiment, ExperimentSetupInfo, RecordedNode} from '../model/experiment-info';
import {Instance} from '../model/instance-info';
import {formatBytes} from './format';
import {workers} from './instance';

interface Settings {
  workers: number;
  cpu: number | null;
  workerMemory: number | null;
  masterMemory: number | null;
  disk: number | null;
}

export function nodesText(experiment: Experiment): string {
  const settings = recordedSettings(experiment.setup);
  return settings ? describe(settings) : '';
}

export function computerText(setup: ExperimentSetupInfo): string {
  const host = setup.instance.host;
  return host ? [
    host.processor, host.cores && `${host.cores} cores`, host.memoryInBytes && `${formatBytes(host.memoryInBytes)} memory`,
    host.system, host.docker && `Docker ${host.docker}`
  ].filter(Boolean).join(', ') : '';
}

export function difference(setup: ExperimentSetupInfo | null | undefined, instance: Instance | null): string {
  const before = recordedSettings(setup);
  if (!before || !instance) {
    return '';
  }
  const nodes = Object.values(instance.nodes);
  const now = settingsOf(workers(instance), nodes.find(isWorker), nodes.find(isMaster), node => node.memory, node => node.disk);
  return describe(before) === describe(now) ? '' : `That experiment had ${describe(before)}. The selected instance has ${describe(now)}.`;
}

export function canRecreate(experiment: Experiment, instances: Instance[]): boolean {
  return experiment.setup?.instance.type === 'LOCAL_DOCKER' && !instances.some(({id}) => id === experiment.instanceId);
}

function recordedSettings(setup: ExperimentSetupInfo | null | undefined): Settings | null {
  const nodes = setup?.instance.nodes;
  return nodes ? settingsOf(nodes.filter(isWorker).length, nodes.find(isWorker), nodes.find(isMaster),
    node => node.memoryInGb, node => node.diskInGb) : null;
}

function settingsOf<T extends Pick<RecordedNode, 'type' | 'cpu'>>(
  count: number, worker: T | undefined, master: T | undefined,
  memory: (node: T) => number | null | undefined, disk: (node: T) => number | null | undefined
): Settings {
  return {
    workers: count,
    cpu: worker?.cpu ?? null,
    workerMemory: (worker && memory(worker)) ?? null,
    masterMemory: (master && memory(master)) ?? null,
    disk: (worker && disk(worker)) ?? null
  };
}

function describe({workers, cpu, workerMemory, masterMemory, disk}: Settings): string {
  return [
    `${workers} ${workers === 1 ? 'worker' : 'workers'}`,
    cpu !== null && `${cpu} CPU`,
    workerMemory !== null && `${workerMemory} GB memory per worker`,
    masterMemory !== null && `${masterMemory} GB for the master`,
    disk !== null && `${disk} GB disk`
  ].filter(Boolean).join(', ');
}

function isWorker({type}: { type: string }): boolean {
  return type === 'worker';
}

function isMaster({type}: { type: string }): boolean {
  return type === 'master';
}
