import {encodeStrategyParams} from './strategies';
import {copiedRows, presetRows, resetRows, sampleChoice, toChoice} from './partitionings';

const labels = (count: number) => Array.from({length: count}, (_, i) => String(i));
const preset = (count: number, code: string, dataset = 'other.csv') =>
  presetRows({labels: labels(count), attributes: 4}, dataset).find(row => row.code === code)!;

describe('partitionings of the thesis', () => {

  it('are eleven, uniform first', () => {
    expect(presetRows({labels: labels(7), attributes: 4}, 'x').map(row => row.code)).toEqual([
      'iid-u', 'cs-dao', 'cs-dsad', 'pps-s', 'pps-ab', 'pps-ms', 'pps-mps', 'pps-mpa', 'cd-sba', 'cs-cl', 'u-ul'
    ]);
  });

  it.each([
    [10, 'additionalClassesNumber=-1;emptyWorkerFill=9', 'additionalClassesNumber=10;emptyWorkerFill=0',
      'additionalClassesNumber=-3;emptyWorkerFill=7', 'additionalClassesNumber=2;emptyWorkerFill=8'],
    [47, 'additionalClassesNumber=-1;emptyWorkerFill=46', 'additionalClassesNumber=47;emptyWorkerFill=0',
      'additionalClassesNumber=-3;emptyWorkerFill=44', 'additionalClassesNumber=2;emptyWorkerFill=45'],
    [7, 'additionalClassesNumber=-1;emptyWorkerFill=6', 'additionalClassesNumber=7;emptyWorkerFill=0',
      'additionalClassesNumber=-3;emptyWorkerFill=4', 'additionalClassesNumber=2;emptyWorkerFill=5'],
    [2, 'additionalClassesNumber=-1;emptyWorkerFill=1', 'additionalClassesNumber=2;emptyWorkerFill=0',
      'additionalClassesNumber=-1;emptyWorkerFill=1', 'additionalClassesNumber=0;emptyWorkerFill=1'],
    [6, 'additionalClassesNumber=-1;emptyWorkerFill=5', 'additionalClassesNumber=6;emptyWorkerFill=0',
      'additionalClassesNumber=-3;emptyWorkerFill=3', 'additionalClassesNumber=2;emptyWorkerFill=4'],
    [9, 'additionalClassesNumber=-1;emptyWorkerFill=8', 'additionalClassesNumber=9;emptyWorkerFill=0',
      'additionalClassesNumber=-3;emptyWorkerFill=6', 'additionalClassesNumber=2;emptyWorkerFill=7'],
    [12, 'additionalClassesNumber=-1;emptyWorkerFill=11', 'additionalClassesNumber=12;emptyWorkerFill=0',
      'additionalClassesNumber=-3;emptyWorkerFill=9', 'additionalClassesNumber=2;emptyWorkerFill=10'],
    [3, 'additionalClassesNumber=-1;emptyWorkerFill=2', 'additionalClassesNumber=3;emptyWorkerFill=0',
      'additionalClassesNumber=-2;emptyWorkerFill=1', 'additionalClassesNumber=1;emptyWorkerFill=1']
  ])('for %i labels have the same parameters as in the script', (count, allBut, plusAll, missing, plusSome) => {
    const params = (code: string) => encodeStrategyParams(preset(count, code).params);
    expect(params('pps-s')).toBe('additionalClassesNumber=0;emptyWorkerFill=1;fillEmptyButPercent=0.4;additionalClassesPercent=0');
    expect(params('pps-ab')).toBe(`${allBut};fillEmptyButPercent=0.5;additionalClassesPercent=0.1`);
    expect(params('pps-mpa')).toBe(`${plusAll};fillEmptyButPercent=0.6;additionalClassesPercent=0.05`);
    expect(params('pps-ms')).toBe(`${missing};fillEmptyButPercent=0.6;additionalClassesPercent=0.1`);
    expect(params('pps-mps')).toBe(`${plusSome};fillEmptyButPercent=0.8;additionalClassesPercent=0.05`);
  });

  it('use the attribute and label of the script for its datasets', () => {
    expect(sampleChoice('shuttle-train.csv')).toEqual({attribute: '7', label: '1'});
    expect(encodeStrategyParams(preset(7, 'cs-dsad').params)).toBe('attribute=0;shift=0.3;splits=3;method=0');
    const row = presetRows({labels: labels(7), attributes: 9}, 'shuttle-train.csv');
    expect(row.find(({code}) => code === 'cs-dsad')!.params['attribute']).toBe('7');
    expect(row.find(({code}) => code === 'cs-cl')!.params).toEqual({shifts: '2', label: '1'});
  });

  it('leave out one that repeats another with two labels', () => {
    expect(preset(2, 'pps-mps').selected).toBe(false);
    expect(preset(2, 'pps-mps').note).toContain('pps-s');
    expect(preset(3, 'pps-mps').selected).toBe(true);
  });

  it('say that two of them are the same with three labels, which the thesis still ran', () => {
    expect(preset(3, 'pps-ms')).toMatchObject({selected: true, note: 'With 3 labels this is the same as pps-s.'});
    expect(preset(4, 'pps-ms').note).toBe('');
  });

  it('need labels, except those that do not look at them', () => {
    const rows = presetRows({labels: null, attributes: 4}, 'x');
    expect(rows.filter(row => row.selected).map(row => row.code)).toEqual(['iid-u', 'cs-dsad']);
  });

});

describe('copied partitionings', () => {

  it('keep the changes and untick what was not used', () => {
    const presets = presetRows({labels: labels(3), attributes: 4}, 'x');
    const rows = copiedRows([
      {code: 'iid-u', name: 'Uniform', strategy: 'uniform'},
      {code: 'u-ul', name: 'Unbalanced labels', strategy: 'unbalancedness', strategyParams: 'unbalancedness=0.5;nodeThreshold=1'},
      {code: 'own-1', name: 'mine', strategy: 'mine', strategyParams: '0.7', distanceFunction: 'euclidean'}
    ], presets);

    expect(rows).toHaveLength(12);
    expect(rows.filter(row => row.selected).map(row => row.code)).toEqual(['iid-u', 'u-ul', 'own-1']);
    expect(rows[10].params).toEqual({unbalancedness: '0.5', nodeThreshold: '1'});
    expect(toChoice(rows[11])).toEqual(
      {code: 'own-1', name: 'mine', strategy: 'mine', strategyParams: '0.7', distanceFunction: 'euclidean'});
  });

});

describe('partitionings on the nodes and dataset at hand', () => {

  const rows = (nodes: number | null, facts = {}) =>
    presetRows({labels: labels(3), attributes: 4, nodes, ...facts}, 'other.csv');
  const paramsOf = (nodes: number | null, code: string) => rows(nodes).find(row => row.code === code)!.params;

  it('keep the values of the thesis when there are enough nodes', () => {
    for (const nodes of [null, 3, 8]) {
      expect(paramsOf(nodes, 'cd-sba')['drifts']).toBe('3');
      expect(paramsOf(nodes, 'cs-cl')['shifts']).toBe('2');
      expect(paramsOf(nodes, 'u-ul')['nodeThreshold']).toBe('2');
    }
  });

  it('use lower values on two nodes', () => {
    expect(paramsOf(2, 'cd-sba')['drifts']).toBe('2');
    expect(paramsOf(2, 'cs-cl')['shifts']).toBe('1');
    expect(paramsOf(2, 'u-ul')['nodeThreshold']).toBe('1');
  });

  it('shift the first numeric attribute', () => {
    const row = rows(4, {nominalAttributes: [0, 1]}).find(({code}) => code === 'cs-dsad')!;
    expect(row.params['attribute']).toBe('2');
  });

  it('leave out those that cannot work', () => {
    const left = (nodes: number, facts = {}) => rows(nodes, facts).filter(row => !row.selected).map(row => row.code);
    expect(left(1)).toEqual(['cs-dao', 'cd-sba', 'cs-cl', 'u-ul']);
    expect(left(2)).toEqual([]);
    expect(left(4, {nominalAttributes: [0, 1, 2, 3]})).toEqual(['cs-dsad']);
  });

  it('go back to their defaults and leave added ones', () => {
    const presets = rows(4);
    const changed = presets.map(row => ({...row, selected: false, params: {}}));
    const own = {...presets[0], code: 'own-1', own: true};

    expect(resetRows([...changed, own], presets)).toEqual([...presets, own]);
  });

});
