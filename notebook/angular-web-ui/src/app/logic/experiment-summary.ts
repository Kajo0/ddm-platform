import {Experiment, ExperimentPartitioning, ExperimentRun} from '../model/experiment-info';
import {signed, Unit} from './format';
import {categoryOf, REFERENCE} from './partitionings';

export type Impact = 'none' | 'low' | 'medium' | 'high' | 'positive';

export const IMPACT_TEXT: Record<Impact, string> = {
  none: 'no impact', low: 'low impact', medium: 'medium impact', high: 'high impact', positive: 'better'
};

export interface SummaryRow {
  partitioning: ExperimentPartitioning;
  reference: boolean;
  finished: number;
  failed: number;
  values: number[];
  mean: number | null;
  deviation: number | null;
  min: number | null;
  max: number | null;
  difference: number | null;
  impact: Impact | null;
  times: number[];
  time: number | null;
  timeDeviation: number | null;
  timeChange: number | null;
  localBytes: number | null;
  globalBytes: number | null;
  bytes: number | null;
  bytesChange: number | null;
  share: number | null;
}

export type Subject = 'quality' | 'time' | 'models';

export interface Difference {
  value: number;
  impact: Impact | null;
  amount: string;
  text: string;
}

export interface ImpactCell {
  text: string;
  impact: Impact | null;
}

export interface ImpactGroup {
  category: string;
  quality: Impact | null;
  time: Impact | null;
  rows: { code: string; name: string; cells: ImpactCell[] }[];
}

export interface Scale {
  from: number;
  to: number;
  ticks: { value: number; text: string }[];
}

export function summarise(experiment: Experiment, measure: string): SummaryRow[] {
  const rows = experiment.partitionings.map(partitioning => describe(partitioning, measure));
  const reference = rows.find(row => row.partitioning.strategy === REFERENCE);
  return rows.map(row => {
    if (!reference || row === reference) {
      return {...row, reference: row === reference};
    }
    const difference = row.mean !== null && reference.mean !== null ? (row.mean - reference.mean) * 100 : null;
    return {
      ...row,
      difference,
      impact: difference === null ? null : impact(difference),
      timeChange: row.time !== null && reference.time ? row.time / reference.time - 1 : null,
      bytesChange: row.bytes !== null && reference.bytes ? row.bytes / reference.bytes - 1 : null
    };
  });
}

export function difference(row: SummaryRow, subject: Subject): Difference | null {
  if (subject === 'quality') {
    return row.difference === null ? null : judged(row.difference, row.impact!, `${signed(row.difference, 2)} pp`);
  }
  const change = subject === 'time' ? row.timeChange : row.bytesChange;
  if (change === null) {
    return null;
  }
  const value = change * 100;
  const amount = `${signed(value, 2)}%`;
  return subject === 'time' ? judged(value, impact(-value), amount) : {value, impact: null, amount, text: amount};
}

function judged(value: number, level: Impact, amount: string): Difference {
  return {value, impact: level, amount, text: `${amount}, ${IMPACT_TEXT[level]}`};
}

export function impactTable(experiment: Experiment, measures: string[], measure: string): ImpactGroup[] {
  const byMeasure = measures.map(item => summarise(experiment, item));
  const main = byMeasure[measures.indexOf(measure)];
  if (!main.some(row => row.reference)) {
    return [];
  }
  const groups = new Map<string, ImpactGroup>();
  main.forEach((row, i) => {
    if (row.reference) {
      return;
    }
    const category = categoryOf(row.partitioning.strategy);
    const group = groups.get(category) ?? {category, quality: null, time: null, rows: []};
    groups.set(category, group);
    group.quality = worse(group.quality, row.impact);
    group.time = worse(group.time, difference(row, 'time')?.impact ?? null);
    const cells = [...byMeasure.map(rows => cell(rows[i], 'quality')), cell(row, 'time'), cell(row, 'models')];
    group.rows.push({code: row.partitioning.code, name: row.partitioning.name, cells});
  });
  return [...groups.values()];
}

function cell(row: SummaryRow, subject: Subject): ImpactCell {
  const found = difference(row, subject);
  if (found) {
    return {text: found.amount, impact: found.impact};
  }
  return {text: row.partitioning.message ? 'not created' : row.finished ? 'n/a' : '', impact: null};
}

function worse(a: Impact | null, b: Impact | null): Impact | null {
  const order: (Impact | null)[] = [null, 'positive', 'none', 'low', 'medium', 'high'];
  return order.indexOf(a) > order.indexOf(b) ? a : b;
}

export function measured(run: ExperimentRun, measure: string): number | null {
  const value = run.metrics?.[measure];
  return typeof value === 'number' ? value : null;
}

export function impact(difference: number): Impact {
  const points = Number(difference.toFixed(6));
  if (Math.abs(points) <= 2) {
    return 'none';
  }
  if (points > 0) {
    return 'positive';
  }
  return points > -5 ? 'low' : points > -10 ? 'medium' : 'high';
}

export function progress(experiment: Experiment): { done: number; total: number } {
  return {
    done: experiment.partitionings.reduce((sum, partitioning) =>
      sum + (partitioning.message ? experiment.runs : partitioning.runs.filter(run => run.status !== 'STARTED').length), 0),
    total: experiment.partitionings.length * experiment.runs
  };
}

export function timeLeft(experiment: Experiment, now: number): number | null {
  const completed = experiment.partitionings.flatMap(({runs}) => runs).filter(run => run.status !== 'STARTED').length;
  if (experiment.status !== 'RUNNING' || !completed) {
    return null;
  }
  const {done, total} = progress(experiment);
  return Math.max(0, (now - new Date(experiment.started).getTime()) / completed * (total - done));
}

export function axis(values: number[]): { from: number; to: number; ticks: number[] } {
  const low = Math.min(...values);
  const high = Math.max(...values);
  const range = high - low || Math.abs(high) * .1 || .1;
  const size = 10 ** Math.floor(Math.log10(range / 3));
  const step = size * ([1, 2, 5, 10].find(factor => range / (size * factor) <= 4) ?? 10);
  const first = Math.floor(low / step + 1e-9);
  const last = Math.max(Math.ceil(high / step - 1e-9), first + 1);
  const start = high === low ? Math.min(first, last - 1) - (first * step >= low ? 1 : 0) : first;
  const ticks = Array.from({length: last - start + 1}, (_, i) => Number(((start + i) * step).toPrecision(10)));
  return {from: ticks[0], to: ticks.at(-1)!, ticks};
}

export function scale(values: number[], units: Unit[] = [[1, '']]): Scale {
  const highest = Math.max(...values.map(Math.abs));
  const [size, unit] = [...units].reverse().find(([from]) => from <= highest) ?? units[0];
  const {ticks} = axis(values.map(value => value / size));
  const marks = ticks.map(tick => ({value: tick * size, text: `${tick}${unit && ' ' + unit}`}));
  return {from: marks[0].value, to: marks.at(-1)!.value, ticks: marks};
}

export function dotOffsets(values: number[], from: number, to: number): number[] {
  const used = new Map<number, number>();
  return values.map(value => {
    const place = Math.round((value - from) / (to - from) * 80);
    const before = used.get(place) ?? 0;
    used.set(place, before + 1);
    const step = before % 7;
    return step === 0 ? 0 : (step % 2 ? 1 : -1) * Math.ceil(step / 2);
  });
}

function describe(partitioning: ExperimentPartitioning, measure: string): SummaryRow {
  const finished = partitioning.runs.filter(run => run.status === 'FINISHED');
  const numbers = (read: (run: ExperimentRun) => number | null | undefined) =>
    finished.map(read).filter((value): value is number => typeof value === 'number');
  const values = numbers(run => measured(run, measure));
  const times = numbers(run => run.processingTime);
  const localBytes = mean(numbers(run => run.localBytes ?? 0));
  const globalBytes = mean(numbers(run => run.globalBytes ?? 0));
  const bytes = localBytes === null || globalBytes === null ? null : localBytes + globalBytes;
  const training = mean(numbers(run => run.trainingBytes));
  return {
    partitioning,
    reference: false,
    finished: finished.length,
    failed: partitioning.runs.filter(run => run.status === 'FAILED').length,
    values,
    mean: mean(values),
    deviation: deviation(values),
    min: values.length ? Math.min(...values) : null,
    max: values.length ? Math.max(...values) : null,
    difference: null,
    impact: null,
    times,
    time: mean(times),
    timeDeviation: deviation(times),
    timeChange: null,
    localBytes,
    globalBytes,
    bytes,
    bytesChange: null,
    share: bytes !== null && training ? bytes / training : null
  };
}

function mean(values: number[]): number | null {
  return values.length ? values.reduce((sum, value) => sum + value, 0) / values.length : null;
}

function deviation(values: number[]): number | null {
  const average = mean(values);
  return average === null || values.length < 2 ? null
    : Math.sqrt(values.reduce((sum, value) => sum + (value - average) ** 2, 0) / (values.length - 1));
}
