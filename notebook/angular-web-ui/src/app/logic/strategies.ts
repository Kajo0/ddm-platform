import {ANY_LABEL, ATTRIBUTE, ParamInfo} from '../model/param-info';
import {DatasetFacts, datasetValues} from './described-params';

type Values = Record<string, string>;

export function startingStrategyParams(described: ParamInfo[] | null): Values {
  return Object.fromEntries((described ?? []).map(param => [param.name, param.startValue ?? '']));
}

export function withDataset(described: ParamInfo[], values: Values, dataset: DatasetFacts): Values {
  const chosen = described
    .filter(param => param.startValue === ANY_LABEL || param.startValue === ATTRIBUTE)
    .map(param => {
      const value = values[param.name];
      const known = datasetValues(param, dataset);
      if (!known) {
        return [param.name, value === param.startValue ? '' : value];
      }
      return [param.name, known.includes(value) ? value : known[0] ?? ''];
    });
  return {...values, ...Object.fromEntries(chosen)};
}

export function encodeStrategyParams(values: Values): string | null {
  return Object.entries(values)
    .filter(([, value]) => value !== '')
    .map(([name, value]) => `${name}=${value}`)
    .join(';') || null;
}

export function readableParams(params: string): string {
  return params.replaceAll(';', ', ');
}
