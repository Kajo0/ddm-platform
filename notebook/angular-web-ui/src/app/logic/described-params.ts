import {ANY_LABEL, ATTRIBUTE, LABEL_COUNT, ParamInfo, ParamValue, RANDOM_SEED} from '../model/param-info';
import {Param} from './params';

export function startingParams(described: ParamInfo[] | null, type: string, labels: number, seed: number): Param[] {
  if (!described) {
    const params = [{name: 'seed', value: String(seed)}];
    return type === 'clustering'
      ? [{name: 'groups', value: String(labels)}, {name: 'iterations', value: '20'}, ...params] : params;
  }
  const calculated: Record<string, string> = {[LABEL_COUNT]: String(labels), [RANDOM_SEED]: String(seed)};
  return described
    .filter(param => param.startValue !== null)
    .map(param => ({name: param.name, value: calculated[param.startValue!] ?? param.startValue!}));
}

export function optionalParams(described: ParamInfo[] | null, used: Param[]): ParamInfo[] {
  return (described ?? []).filter(param => !used.some(({name}) => name === param.name));
}

export interface DatasetFacts {
  labels: string[] | null;
  attributes: number | null;
}

export interface ParamControl {
  kind: 'list' | 'number' | 'text';
  values: ParamValue[];
  step: number;
}

export function datasetValues(param: ParamInfo, dataset: DatasetFacts): string[] | null {
  switch (param.startValue) {
    case ANY_LABEL:
      return dataset.labels;
    case ATTRIBUTE:
      return dataset.attributes === null ? null : Array.from({length: dataset.attributes}, (_, i) => String(i));
    default:
      return null;
  }
}

export function paramField(param: ParamInfo, dataset: DatasetFacts): ParamControl {
  const known = datasetValues(param, dataset);
  if (known) {
    return {kind: 'list', values: known.map(value => ({value, meaning: null})), step: 1};
  }
  const number = ['Integer', 'Long', 'Double', 'Float'].includes(param.type);
  return {kind: param.onlyListed ? 'list' : number ? 'number' : 'text', values: param.values, step: stepOf(param)};
}

function stepOf({type, defaultValue, startValue, values}: ParamInfo): number {
  if (type !== 'Double' && type !== 'Float') {
    return 1;
  }
  const decimals = [defaultValue, startValue, ...values.map(({value}) => value)]
    .map(value => /^-?\d+\.(\d+)$/.exec(value ?? '')?.[1].length ?? 0);
  return Number(`1e-${Math.max(2, ...decimals)}`);
}
