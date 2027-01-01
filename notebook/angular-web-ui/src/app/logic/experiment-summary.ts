import {Experiment, ExperimentPartitioning, ExperimentRun} from '../model/experiment-info';
import {REFERENCE} from './partitionings';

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
  time: number | null;
  timeDeviation: number | null;
  timeChange: number | null;
  bytes: number | null;
  share: number | null;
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
      timeChange: row.time !== null && reference.time ? row.time / reference.time - 1 : null
    };
  });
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
  const bytes = mean(numbers(run => (run.localBytes ?? 0) + (run.globalBytes ?? 0)));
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
    time: mean(times),
    timeDeviation: deviation(times),
    timeChange: null,
    bytes,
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
