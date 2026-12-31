import {HttpErrorResponse} from '@angular/common/http';
import {startingParams} from './algorithm-params';
import {errorText} from './error-text';
import {formatBytes, formatDuration} from './format';
import {labelSpread} from './label-spread';
import {parseParams, toJson} from './params';
import {bytesRatio, metricsFor, quality, stageTimes} from './results';
import {encodeStrategyParams, STRATEGIES} from './strategies';

describe('strategies', () => {

  it('joins params the way the coordinator reads them and skips empty ones', () => {
    expect(encodeStrategyParams({drifts: '2', discreteRanges: '', label: '77'})).toBe('drifts=2;label=77');
    expect(encodeStrategyParams({})).toBeNull();
  });

  it('offers all built-in strategies', () => {
    expect(STRATEGIES.map(s => s.name)).toEqual(['uniform', 'separate-labels', 'most-of-one-plus-some',
      'unbalancedness', 'covariate-shift', 'concept-drift', 'concept-shift']);
  });

});

describe('label spread', () => {

  it('gives every node the same labels in the same order', () => {
    const spread = labelSpread({n1: {'10': 1, '9': 2}, n2: {b: 4}});

    expect(spread.labels).toEqual(['9', '10', 'b']);
    expect(spread.nodes.map(n => n.name)).toEqual(['Node 1', 'Node 2']);
    expect(spread.nodes.map(n => n.counts)).toEqual([[2, 1, 0], [0, 0, 4]]);
    expect(spread.nodes.map(n => n.total)).toEqual([3, 4]);
    expect(spread.maxTotal).toBe(4);
    expect(spread.maxCount).toBe(4);
  });

});

describe('params', () => {

  it('reads a json object and turns values into text', () => {
    expect(parseParams('{"groups": 3, "kernel": "rbf"}')).toEqual({
      params: [{name: 'groups', value: '3'}, {name: 'kernel', value: 'rbf'}]
    });
  });

  it.each(['', 'text', '[1]', '{"a": {"b": 1}}'])('rejects %s', text => {
    expect(parseParams(text).error).toBeTruthy();
  });

  it('leaves out rows without a name or a value', () => {
    expect(JSON.parse(toJson([{name: 'a', value: '1'}, {name: '', value: '2'}, {name: 'c', value: ''}]))).toEqual({a: '1'});
  });

});

describe('starting params', () => {

  it('fits the algorithm and the number of labels', () => {
    const params = startingParams('lct.jar', 'clustering', 5, 42);

    expect(params).toContainEqual({name: 'groups', value: '5'});
    expect(params).toContainEqual({name: 'b', value: '2'});
    expect(params).toContainEqual({name: 'seed', value: '42'});
  });

  it('suggests only parameters the algorithm reads', () => {
    const names = (jar: string) => startingParams(jar, 'clustering', 3, 1).map(p => p.name);

    expect(names('dkmeans.jar')).toEqual(['groups', 'iterations', 'init_kmeans_method', 'seed']);
    expect(names('lct.jar')).toEqual(['groups', 'iterations', 'init_kmeans_method', 'b', 'seed']);
    expect(names('aoptkm.jar')).toEqual(['groups', 'iterations', 'epsilon', 'init_kmeans_method', 'seed']);
    expect(names('k-means-weka.jar')).toEqual(['groups', 'iterations', 'preCalcCentroids', 'init_kmeans_method', 'seed']);
  });

  it('gives an unknown algorithm the seed, and groups when it is a clustering', () => {
    expect(startingParams('own.jar', 'classification', 3, 1)).toEqual([{name: 'seed', value: '1'}]);
    expect(startingParams('own.jar', 'clustering', 3, 1).map(p => p.name)).toEqual(['groups', 'iterations', 'seed']);
  });

});

describe('results', () => {

  const time = {
    localsProcessings: [{map: {'c1/10.0.0.3': {processing: 6, loading: 1}, 'c2/10.0.0.4': {processing: 9, loading: 0}}}],
    globalProcessings: [4]
  };

  it('chooses metrics by the algorithm type', () => {
    expect(metricsFor('clustering')).toEqual(['ARI']);
    expect(metricsFor('classification')).toEqual(['accuracy', 'precision', 'recall', 'f-measure']);
  });

  it('shows ARI or accuracy as the main result', () => {
    expect(quality({ARI: 0.74198, AMI: 0.7})).toEqual({name: 'ARI', value: 0.74198});
    expect(quality({accuracy: 1})).toEqual({name: 'Accuracy', value: 1});
    expect(quality({})).toBeNull();
  });

  it('lists stages with one time per node', () => {
    expect(stageTimes({time} as never)).toEqual({
      nodes: ['10.0.0.3', '10.0.0.4'],
      stages: [{local: [6, 9], slowest: 9, global: 4}]
    });
  });

  it('uses the node names of the label spread when they are known', () => {
    const names = {'10.0.0.3': 'Node 2', '10.0.0.4': 'Node 1'};

    expect(stageTimes({time} as never, names)).toEqual({
      nodes: ['Node 1', 'Node 2'],
      stages: [{local: [9, 6], slowest: 9, global: 4}]
    });
  });

  it('gives no ratio without the size of training data', () => {
    expect(bytesRatio({transfer: {localBytes: 20, globalBytes: 5}, data: {trainingBytes: 100}} as never)).toBe(0.25);
    expect(bytesRatio({transfer: {localBytes: 20, globalBytes: 5}, data: {trainingBytes: -1}} as never)).toBeNull();
  });

});

describe('formats', () => {

  it('formats sizes and times', () => {
    expect([0, 999, 45081, 3_200_000].map(formatBytes)).toEqual(['0 B', '999 B', '45.1 kB', '3.2 MB']);
    expect([6, 2663, 65000].map(formatDuration)).toEqual(['6 ms', '2.66 s', '1 min 5 s']);
  });

});

describe('error text', () => {

  it('says how to start a coordinator that does not respond', () => {
    const text = errorText(new HttpErrorResponse({status: 0}), 'http://host:1');

    expect(text).toContain('http://host:1');
    expect(text).toContain('bootRun');
  });

  it('shows the message of the coordinator, also from a text response', () => {
    expect(errorText(new HttpErrorResponse({status: 500, error: {message: 'No node'}}), '')).toBe('No node');
    expect(errorText(new HttpErrorResponse({status: 500, error: '{"message": "No node"}'}), '')).toBe('No node');
    expect(errorText(new HttpErrorResponse({status: 400, error: 'not-ok'}), '')).toBe('not-ok');
  });

});
