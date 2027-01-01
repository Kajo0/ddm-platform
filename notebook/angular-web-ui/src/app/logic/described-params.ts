import {DataInfo} from '../model/data-info';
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
  nominalAttributes?: number[];
  samples?: number | null;
  nodes?: number | null;
}

export function factsOf(data: DataInfo | undefined, labels: string[] | null, nodes: number | null): DatasetFacts {
  const types = (data?.colTypes ?? []).filter((_, column) => column !== data!.idIndex && column !== data!.labelIndex);
  return {
    labels, nodes,
    attributes: data?.attributesAmount ?? null,
    samples: data?.numberOfSamples ?? null,
    nominalAttributes: types.flatMap((type, attribute) => type === 'nominal' ? [attribute] : [])
  };
}

export function isWhole({type}: ParamInfo): boolean {
  return type === 'Integer' || type === 'Long';
}

export function isNumber(param: ParamInfo): boolean {
  return isWhole(param) || param.type === 'Double' || param.type === 'Float';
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
      return dataset.attributes === null ? null : Array.from({length: dataset.attributes}, (_, i) => i)
        .filter(attribute => !dataset.nominalAttributes?.includes(attribute)).map(String);
    default:
      return null;
  }
}

export function paramField(param: ParamInfo, dataset: DatasetFacts): ParamControl {
  const known = datasetValues(param, dataset);
  if (known) {
    return {kind: 'list', values: known.map(value => ({value, meaning: null})), step: 1};
  }
  return {kind: param.onlyListed ? 'list' : isNumber(param) ? 'number' : 'text', values: param.values, step: stepOf(param)};
}

function stepOf(param: ParamInfo): number {
  const {defaultValue, startValue, values} = param;
  if (!isNumber(param) || isWhole(param)) {
    return 1;
  }
  const decimals = [defaultValue, startValue, ...values.map(({value}) => value)]
    .map(value => /^-?\d+\.(\d+)$/.exec(value ?? '')?.[1].length ?? 0);
  return Number(`1e-${Math.max(2, ...decimals)}`);
}
