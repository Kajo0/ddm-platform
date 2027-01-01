import {Experiment, ExperimentPartitioning, ExperimentRun} from '../model/experiment-info';
import {
  axis, difference, dotOffsets, impact, impactTable, measured, progress, scale, summarise, timeLeft
} from './experiment-summary';
import {BYTE_UNITS, TIME_UNITS} from './format';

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

  it('keeps time and models of the runs and compares models with uniform', () => {
    const more = {...run(.5, 200), localBytes: 60, globalBytes: 40};
    const [uniform, other] = summarise(experiment([
      partitioning('iid-u', 'uniform', [run(.5)]), partitioning('pps-s', 'most', [more, {...more, localBytes: 80}])
    ]), 'ARI');

    expect(uniform).toMatchObject({times: [100], localBytes: 30, globalBytes: 20, bytesChange: null});
    expect(other).toMatchObject({times: [200, 200], localBytes: 70, globalBytes: 40, bytes: 110});
    expect(other.bytesChange).toBeCloseTo(1.2);
  });

  describe('difference from uniform', () => {

    const differences = (ari: number, time: number, bytes: number) => {
      const row = summarise(experiment([
        partitioning('iid-u', 'uniform', [run(.5)]),
        partitioning('pps-s', 'most', [{...run(ari, time), localBytes: bytes, globalBytes: 0}])
      ]), 'ARI')[1];
      return {quality: difference(row, 'quality'), time: difference(row, 'time'), models: difference(row, 'models')};
    };

    it('is better with more quality and worse with more time', () => {
      const more = differences(.6, 150, 100);
      expect(more.quality).toMatchObject({impact: 'positive', amount: '+10.00 pp', text: '+10.00 pp, better'});
      expect(more.time).toMatchObject({impact: 'high', amount: '+50.00%', text: '+50.00%, high impact'});

      const less = differences(.4, 50, 25);
      expect(less.quality).toMatchObject({impact: 'high', text: '−10.00 pp, high impact'});
      expect(less.time).toMatchObject({impact: 'positive', text: '−50.00%, better'});
      expect(differences(.5, 104, 50).time?.impact).toBe('low');
    });

    it('has no impact up to 2 points of quality or 2 percent of time', () => {
      expect(differences(.52, 102, 50)).toMatchObject({
        quality: {impact: 'none', text: '+2.00 pp, no impact'}, time: {impact: 'none', text: '+2.00%, no impact'}
      });
      expect(differences(.48, 98, 50)).toMatchObject({quality: {impact: 'none'}, time: {impact: 'none'}});
    });

    it('does not judge the size of models', () => {
      expect(differences(.5, 100, 100).models).toEqual({value: 100, impact: null, amount: '+100.00%', text: '+100.00%'});
      expect(differences(.5, 100, 50).models?.text).toBe('0.00%');
    });

    it('is missing for uniform itself, without uniform and for a measure that is not defined', () => {
      const undefinedRun = {...run(0), metrics: {ARI: 'NaN' as unknown as number}};
      const rows = summarise(experiment([partitioning('iid-u', 'uniform', [run(.5)]), partitioning('a', 'x', [undefinedRun])]), 'ARI');
      expect(difference(rows[0], 'time')).toBeNull();
      expect(difference(rows[1], 'quality')).toBeNull();
      expect(difference(rows[1], 'time')?.value).toBe(0);
      expect(difference(summarise(experiment([partitioning('a', 'x', [run(1)])]), 'ARI')[0], 'models')).toBeNull();
    });

  });

  it('writes the axis in a readable unit', () => {
    const texts = (values: number[], units?: [number, string][]) => scale(values, units).ticks.map(tick => tick.text);
    expect(texts([.42, .73])).toEqual(['0.4', '0.5', '0.6', '0.7', '0.8']);
    expect(texts([120, 390], TIME_UNITS)).toEqual(['100 ms', '200 ms', '300 ms', '400 ms']);
    expect(texts([1200, 2900], TIME_UNITS)).toEqual(['1 s', '1.5 s', '2 s', '2.5 s', '3 s']);
    expect(texts([0, 180_000], TIME_UNITS)).toEqual(['0 min', '1 min', '2 min', '3 min']);
    expect(texts([0, 900], BYTE_UNITS).at(-1)).toBe('1000 B');
    expect(texts([0, 53_000], BYTE_UNITS)).toEqual(['0 kB', '20 kB', '40 kB', '60 kB']);
    expect(scale([0, 2_400_000], BYTE_UNITS)).toMatchObject({from: 0, to: 3_000_000});
  });

  it('groups the impact by category and takes the worst of each', () => {
    const undefinedRun = {...run(0), metrics: {ARI: 'NaN' as unknown as number}};
    const groups = impactTable(experiment([
      partitioning('cs-dao', 'dense-and-outliers', [run(.5, 120)]),
      partitioning('iid-u', 'uniform', [run(.5)]),
      partitioning('pps-s', 'most-of-one-plus-some', [undefinedRun]),
      partitioning('own', 'my-strategy', [], 'why'),
      partitioning('cs-dsad', 'covariate-shift', [run(.47, 100)]),
      partitioning('cs-cl', 'concept-shift', [])
    ]), ['ARI'], 'ARI');

    expect(groups.map(({category, quality, time}) => [category, quality, time])).toEqual([
      ['Covariate shift', 'low', 'high'], ['Prior probability shift', null, 'none'], ['Other', null, null], ['Concept shift', null, null]
    ]);
    expect(groups[0].rows.map(({code, cells}) => [code, ...cells.map(cell => cell.text)]))
      .toEqual([['cs-dao', '0.00 pp', '+20.00%', '0.00%'], ['cs-dsad', '−3.00 pp', '0.00%', '0.00%']]);
    expect(groups[0].rows[0].cells.map(cell => cell.impact)).toEqual(['none', 'high', null]);
    expect(groups[1].rows[0].cells[0].text).toBe('n/a');
    expect(groups[2].rows[0].cells[0].text).toBe('not created');
    expect(groups[3].rows[0].cells[0].text).toBe('');
  });

  it('has no impact table without uniform data', () => {
    expect(impactTable(experiment([partitioning('cs-cl', 'concept-shift', [run(.5)])]), ['ARI'], 'ARI')).toEqual([]);
  });

});
