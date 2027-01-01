import {AlgorithmInfo} from '../model/algorithm-info';
import {DataInfo} from '../model/data-info';
import {LABEL_COUNT, NODE_COUNT, ParamInfo, RANDOM_SEED, SAMPLE_COUNT} from '../model/param-info';
import {DatasetFacts, datasetValues, isNumber, isWhole} from './described-params';

export interface Scope extends DatasetFacts {
  params?: Record<string, string>;
}

interface Bound {
  value: number;
  open: boolean;
}

interface Range {
  low: Bound | null;
  high: Bound | null;
}

const NOTHING_POSSIBLE = 'No value is possible with this dataset and number of nodes.';

export function scopeOf(described: ParamInfo[] | null, values: Record<string, string>, facts: DatasetFacts): Scope {
  const params = {...values};
  (described ?? []).forEach(({name, defaultValue}) => params[name] ||= defaultValue ?? '');
  return {...facts, params};
}

export function problemOf(param: ParamInfo, value: string, scope: Scope): string {
  const listed = datasetValues(param, scope) ?? (param.onlyListed ? param.values.map(item => item.value) : null);
  if (listed && !listed.length) {
    return NOTHING_POSSIBLE;
  }
  if (!value.trim()) {
    return isRequired(param) ? 'Enter a value.' : '';
  }
  if (listed) {
    return listed.includes(value) ? '' : `“${value}” is not on the list of values this parameter accepts.`;
  }
  if (!isNumber(param) || param.specialValues?.includes(value)) {
    return '';
  }
  const number = Number(value);
  if (!Number.isFinite(number) || isWhole(param) && !Number.isInteger(number)) {
    return isWhole(param) ? 'Enter a whole number.' : 'Enter a number.';
  }
  const range = rangeOf(param, scope);
  if (isEmpty(range) && !param.specialValues?.length) {
    return NOTHING_POSSIBLE;
  }
  const {low, high} = range;
  const fits = (!low || (low.open ? number > low.value : number >= low.value))
    && (!high || (high.open ? number < high.value : number <= high.value));
  return fits ? '' : `${value} is not possible here. Allowed: ${allowedText(param, scope)}.`;
}

export function problemsOf(described: ParamInfo[] | null, values: Record<string, string>, facts: DatasetFacts): Record<string, string> {
  const scope = scopeOf(described, values, facts);
  return Object.fromEntries((described ?? [])
    .filter(param => param.name in values || isRequired(param))
    .map(param => [param.name, problemOf(param, values[param.name] ?? '', scope)])
    .filter(([, problem]) => problem));
}

export function allowedText(param: ParamInfo, scope: Scope): string {
  const range = rangeOf(param, scope);
  const special = param.specialValues ?? [];
  return [isEmpty(range) ? '' : rangeText(range), special.length ? `or ${special.join(', ')}` : '']
    .filter(Boolean).join(', ').replace(/^or /, '');
}

export function arrowRange(param: ParamInfo, scope: Scope, step: number): { min: number | null; max: number | null } {
  const {low, high} = rangeOf(param, scope);
  const inSteps = (value: number) => Number((Math.round(value) * step).toFixed(10));
  const min = low && inSteps(Math.ceil(low.value / step - 1e-9));
  const max = high && inSteps(Math.floor(high.value / step + 1e-9));
  return {
    min: low?.open && min === round(low.value) ? inSteps(min / step + 1) : min,
    max: high?.open && max === round(high.value) ? inSteps(max / step - 1) : max
  };
}

export function labelProblem(algorithm: Pick<AlgorithmInfo, 'algorithmName' | 'onlyNumericLabels'>,
                             data: Pick<DataInfo, 'labelIndex' | 'colTypes'> | undefined): string {
  return algorithm.onlyNumericLabels && data?.colTypes?.[data.labelIndex] === 'nominal'
    ? `${algorithm.algorithmName} needs labels that are numbers, and this training data has text labels.` : '';
}

function isRequired({defaultValue, startValue, onlyListed}: ParamInfo): boolean {
  return defaultValue === null && startValue !== null && startValue !== RANDOM_SEED && !onlyListed;
}

function rangeOf(param: ParamInfo, scope: Scope): Range {
  const bounds = (param.limits ?? [])
    .map(({relation, value}) => ({relation, value: calculate(value, scope)}))
    .filter((bound): bound is { relation: typeof bound.relation; value: number } => bound.value !== null)
    .map(({relation, value}) => {
      const open = relation === '>' || relation === '<';
      const lower = relation.startsWith('>');
      if (!isWhole(param)) {
        return {lower, value, open};
      }
      const whole = lower ? Math.ceil(value) : Math.floor(value);
      return {lower, value: open && whole === value ? whole + (lower ? 1 : -1) : whole, open: false};
    });
  const strictest = (lower: boolean): Bound | null => bounds
    .filter(bound => bound.lower === lower)
    .sort((a, b) => (lower ? b.value - a.value : a.value - b.value) || Number(b.open) - Number(a.open))[0] ?? null;
  return {low: strictest(true), high: strictest(false)};
}

function isEmpty({low, high}: Range): boolean {
  return !!low && !!high && (low.value > high.value || low.value === high.value && (low.open || high.open));
}

function rangeText({low, high}: Range): string {
  if (low && high && !low.open && !high.open) {
    return low.value === high.value ? text(low.value) : `${text(low.value)} to ${text(high.value)}`;
  }
  return [
    low ? `${low.open ? 'above' : 'at least'} ${text(low.value)}` : '',
    high ? `${high.open ? 'below' : 'at most'} ${text(high.value)}` : ''
  ].filter(Boolean).join(', ');
}

function calculate(expression: string, scope: Scope): number | null {
  const [left, operator, right] = expression.split(' ');
  const first = operand(left, scope);
  if (!operator) {
    return first;
  }
  const second = operand(right, scope);
  if (first === null || second === null) {
    return null;
  }
  if (operator === '/') {
    return second > 0 ? first / second : null;
  }
  return operator === '-' ? first - second : null;
}

function operand(text: string, {labels, nodes, samples, params}: Scope): number | null {
  const known: Record<string, number | null | undefined> = {
    [LABEL_COUNT]: labels?.length, [NODE_COUNT]: nodes, [SAMPLE_COUNT]: samples
  };
  if (text in known) {
    return known[text] ?? null;
  }
  const name = /^\$\{(.+)}$/.exec(text)?.[1];
  const value = name ? params?.[name] ?? '' : text;
  return value.trim() && Number.isFinite(Number(value)) ? Number(value) : null;
}

function round(value: number): number {
  return Number(value.toFixed(10));
}

function text(value: number): string {
  const rounded = Number(value.toFixed(4));
  return String(rounded > value + 1e-9 ? Number((rounded - 1e-4).toFixed(4)) : rounded);
}
