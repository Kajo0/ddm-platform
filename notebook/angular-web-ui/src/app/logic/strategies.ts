import {ANY_LABEL, ParamInfo} from '../model/param-info';

type Values = Record<string, string>;

export function startingStrategyParams(described: ParamInfo[] | null): Values {
  return Object.fromEntries((described ?? []).map(param => [param.name, param.startValue ?? '']));
}

export function withLabel(described: ParamInfo[], values: Values, labels: string[] | null): Values {
  const chosen = described
    .filter(param => param.startValue === ANY_LABEL)
    .map(({name}) => {
      if (!labels) {
        return [name, values[name] === ANY_LABEL ? '' : values[name]];
      }
      return [name, labels.includes(values[name]) ? values[name] : labels[0] ?? ''];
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
