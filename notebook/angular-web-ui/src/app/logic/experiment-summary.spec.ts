import {Experiment, ExperimentPartitioning, ExperimentRun} from '../model/experiment-info';
import {axis, dotOffsets, impact, measured, progress, summarise, timeLeft} from './experiment-summary';

const run = (ari: number, time = 100): ExperimentRun => ({
  status: 'FINISHED', started: '2027-01-01T10:00:00', metrics: {ARI: ari},
  processingTime: time, localBytes: 30, globalBytes: 20, trainingBytes: 1000
});
const failed: ExperimentRun = {status: 'FAILED', started: '2027-01-01T10:00:00', message: 'why'};
const partitioning = (code: string, strategy: string, runs: ExperimentRun[], message?: string): ExperimentPartitioning =>
  ({code, name: code, strategy, runs, message});
const experiment = (partitionings: ExperimentPartitioning[], runs = 3) => ({
  id: 'x', status: 'RUNNING', started: '2027-01-01T10:00:00', runs, partitionings
} as Experiment);

describe('experiment summary', () => {

  it('compares the mean with uniform data in percentage points', () => {
    const [uniform, other] = summarise(experiment([
      partitioning('iid-u', 'uniform', [run(.7), run(.8), run(.9)]),
      partitioning('pps-s', 'most', [run(.5, 200), failed, run(.7, 100)])
    ]), 'ARI');

    expect(uniform).toMatchObject({finished: 3, failed: 0, min: .7, max: .9, difference: null, impact: null, reference: true});
    expect(uniform.mean).toBeCloseTo(.8);
    expect(uniform.deviation).toBeCloseTo(.1);
    expect(other).toMatchObject({finished: 2, failed: 1, min: .5, max: .7, impact: 'high', time: 150, bytes: 50, share: .05});
    expect(other.mean).toBeCloseTo(.6);
    expect(other.deviation).toBeCloseTo(.1414, 4);
    expect(other.difference).toBeCloseTo(-20);
    expect(other.timeDeviation).toBeCloseTo(70.71, 2);
    expect(other.timeChange).toBeCloseTo(.5);
  });

  it('has no difference without uniform and no deviation for one run', () => {
    const [row] = summarise(experiment([partitioning('pps-s', 'most', [run(.5)])]), 'ARI');
    expect(row).toMatchObject({mean: .5, deviation: null, difference: null, impact: null});
  });

  it('leaves out a measure that is not defined, which comes as text', () => {
    const undefinedRun = {...run(0), metrics: {ARI: 'NaN' as unknown as number}};
    const [row] = summarise(experiment([partitioning('iid-u', 'uniform', [run(.5), undefinedRun])]), 'ARI');
    expect(row).toMatchObject({finished: 2, values: [.5], mean: .5});
    expect(measured(undefinedRun, 'ARI')).toBeNull();
    expect(measured(run(.5), 'ARI')).toBe(.5);
  });

  it('has empty rows for what has not run yet', () => {
    const rows = summarise(experiment([partitioning('iid-u', 'uniform', []), partitioning('pps-s', 'most', [failed])]), 'ARI');
    expect(rows.map(row => row.mean)).toEqual([null, null]);
    expect(rows[1].difference).toBeNull();
  });

  it.each([
    [2, 'none'], [-2, 'none'], [2.1, 'positive'], [-2.1, 'low'], [-4.99, 'low'], [-5, 'medium'], [-9.99, 'medium'], [-10, 'high']
  ])('calls a difference of %d points %s', (difference, name) => {
    expect(impact(difference)).toBe(name);
  });

  it('counts runs, and a partitioning that could not be created as done', () => {
    const running = {...run(1), status: 'STARTED' as const};
    expect(progress(experiment([
      partitioning('a', 'x', [run(1), failed, running]), partitioning('b', 'x', [], 'too few labels'), partitioning('c', 'x', [])
    ]))).toEqual({done: 5, total: 9});
  });

  it('estimates the time left from the runs so far', () => {
    const started = experiment([partitioning('a', 'x', [run(1), run(1)]), partitioning('b', 'x', [])]);
    const now = new Date('2027-01-01T10:01:00').getTime();
    expect(timeLeft(started, now)).toBe(120_000);
    expect(timeLeft(experiment([partitioning('a', 'x', [])]), now)).toBeNull();
    expect(timeLeft({...started, status: 'FINISHED'}, now)).toBeNull();
  });

  it('has an axis with round numbers around the values', () => {
    expect(axis([.42, .73])).toEqual({from: .4, to: .8, ticks: [.4, .5, .6, .7, .8]});
    const same = axis([1]);
    expect(same.from).toBeLessThan(1);
    expect(same.to).toBeGreaterThanOrEqual(1);
  });

  it('moves dots apart only where they would overlap', () => {
    expect(dotOffsets([0, .5, .501, .5, 1], 0, 1)).toEqual([0, 0, 1, -1, 0]);
    expect(Math.max(...dotOffsets(Array(30).fill(1), 0, 1).map(Math.abs))).toBeLessThanOrEqual(3);
  });

});
