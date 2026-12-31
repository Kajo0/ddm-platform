import {LABEL_COUNT, ParamInfo, RANDOM_SEED} from '../model/param-info';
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
