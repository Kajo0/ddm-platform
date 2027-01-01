import {Health, Instance} from '../model/instance-info';

export const HEALTH_TEXT: Record<Health, string> = {
  'starting': 'Starting', 'ready': 'Ready', 'not-responding': 'Not responding'
};

export function workers(instance: Instance): number {
  return Object.values(instance.nodes).filter(node => node.type === 'worker').length;
}
