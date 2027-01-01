import {HttpErrorResponse} from '@angular/common/http';
import {errorText} from './error-text';
import {datasetValues, factsOf, optionalParams, paramField, startingParams} from './described-params';
import {formatBytes, formatDuration, formatShare} from './format';
import {labelSpread} from './label-spread';
import {parseParams, toJson} from './params';
import {bytesRatio, metricsFor, quality, stageTimes} from './results';
import {firstUnfinished} from './steps';
import {encodeStrategyParams, readableParams, startingStrategyParams, withDataset} from './strategies';
import {DataInfo} from '../model/data-info';
import {ParamInfo} from '../model/param-info';

const param = (name: string, startValue: string | null): ParamInfo =>
  ({name, type: 'String', defaultValue: null, startValue, description: '', values: [], onlyListed: false});

describe('strategies', () => {

  it('joins params the way the coordinator reads them and skips empty ones', () => {
    expect(encodeStrategyParams({drifts: '2', discreteRanges: '', label: '77'})).toBe('drifts=2;label=77');
    expect(encodeStrategyParams({})).toBeNull();
  });

  it('starts with the values the strategy suggests', () => {
    expect(startingStrategyParams([param('shifts', '1'), param('labels', null), param('label', '${any-label}')]))
      .toEqual({shifts: '1', labels: '', label: '${any-label}'});
    expect(startingStrategyParams(null)).toEqual({});
  });

  it('shows parameters so that a long line can wrap', () => {
    expect(readableParams('a=1;b=0.5')).toBe('a=1, b=0.5');
  });

  it('takes a label and an attribute that exist in the dataset', () => {
    const params = [param('shifts', '1'), param('label', '${any-label}'), param('attribute', '${attribute}')];
    const start = startingStrategyParams(params);

    expect(withDataset(params, start, {labels: ['77', '88'], attributes: 4}))
      .toEqual({shifts: '1', label: '77', attribute: '0'});
    expect(withDataset(params, {...start, label: '88', attribute: '3'}, {labels: ['77', '88'], attributes: 4}))
      .toEqual({shifts: '1', label: '88', attribute: '3'});
    expect(withDataset(params, {...start, label: '88', attribute: '3'}, {labels: ['A'], attributes: 2}))
      .toEqual({shifts: '1', label: 'A', attribute: '0'});
  });

  it('keeps a typed label when the labels are not known', () => {
    const params = [param('label', '${any-label}')];

    expect(withDataset(params, {label: 'x'}, {labels: null, attributes: 4})).toEqual({label: 'x'});
    expect(withDataset(params, {label: '${any-label}'}, {labels: null, attributes: 4})).toEqual({label: ''});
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

  const described = [param('groups', '${label-count}'), param('b', '2'), param('seed', '${random-seed}'), param('debug', null)];

  it('come from the description of the algorithm', () => {
    expect(startingParams(described, 'clustering', 5, 42)).toEqual([
      {name: 'groups', value: '5'}, {name: 'b', value: '2'}, {name: 'seed', value: '42'}
    ]);
    expect(startingParams([], 'classification', 5, 42)).toEqual([]);
  });

  it('are the seed, and groups for a clustering, when the algorithm describes nothing', () => {
    expect(startingParams(null, 'classification', 3, 1)).toEqual([{name: 'seed', value: '1'}]);
    expect(startingParams(null, 'clustering', 3, 1).map(p => p.name)).toEqual(['groups', 'iterations', 'seed']);
  });

  it('leave the others to be added', () => {
    expect(optionalParams(described, [{name: 'b', value: '2'}, {name: 'seed', value: '1'}]).map(p => p.name))
      .toEqual(['groups', 'debug']);
    expect(optionalParams(null, [])).toEqual([]);
  });

});

describe('param field', () => {

  const none = {labels: null, attributes: null};
  const values = [{value: 'rbf', meaning: 'curved'}, {value: 'linear', meaning: null}];

  it('is a list when only listed values are allowed', () => {
    expect(paramField({...param('kernel', 'rbf'), values, onlyListed: true}, none)).toMatchObject({kind: 'list', values});
  });

  it('lets other values be typed, as a number when it is one', () => {
    expect(paramField({...param('options', null), values}, none).kind).toBe('text');
    expect(paramField({...param('groups', '3'), type: 'Integer'}, none).kind).toBe('number');
    expect(paramField({...param('share', '3'), type: 'Double'}, none).kind).toBe('number');
  });

  it('steps by a hundredth for decimal numbers, or finer when a known value needs it', () => {
    const step = (type: string, startValue: string | null, defaultValue: string | null = null) =>
      paramField({...param('x', startValue), type, defaultValue}, none).step;
    expect(step('Double', '0.7')).toBe(.01);
    expect(step('Double', null)).toBe(.01);
    expect(step('Double', '0.002', '0.1')).toBe(.001);
    expect(step('Integer', '3')).toBe(1);
    expect(paramField({...param('x', null), type: 'Double', values: [{value: '0.0005', meaning: null}]}, none).step).toBe(.0001);
  });

  it('lists the labels and attributes of the dataset when they are known', () => {
    const label = param('label', '${any-label}');
    const attribute = {...param('attribute', '${attribute}'), type: 'Integer'};

    expect(paramField(label, {labels: ['A', 'B'], attributes: 2}).values.map(v => v.value)).toEqual(['A', 'B']);
    expect(paramField(attribute, {labels: ['A'], attributes: 2}).values.map(v => v.value)).toEqual(['0', '1']);
    expect(paramField(label, none).kind).toBe('text');
    expect(paramField(attribute, none).kind).toBe('number');
  });

});

describe('facts of a dataset', () => {

  it('number the attributes without the id and the label', () => {
    const data = {
      attributesAmount: 3, numberOfSamples: 9, idIndex: 0, labelIndex: 2,
      colTypes: ['numeric', 'nominal', 'nominal', 'numeric', 'nominal']
    } as DataInfo;
    const facts = factsOf(data, ['a'], 4);

    expect(facts).toEqual({labels: ['a'], attributes: 3, samples: 9, nodes: 4, nominalAttributes: [0, 2]});
    expect(datasetValues({startValue: '${attribute}'} as ParamInfo, facts)).toEqual(['1']);
    expect(factsOf(undefined, null, null)).toMatchObject({attributes: null, samples: null, nominalAttributes: []});
  });

});

describe('steps', () => {

  it('starts with the first unfinished step', () => {
    expect(firstUnfinished({instance: false, data: true, algorithm: true})).toBe('instance');
    expect(firstUnfinished({instance: true, data: false, algorithm: false})).toBe('data');
    expect(firstUnfinished({instance: true, data: true, algorithm: false})).toBe('algorithm');
    expect(firstUnfinished({instance: true, data: true, algorithm: true})).toBe('run');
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

  it('formats a share as percent', () => {
    expect([0, 0.00004, 0.0021, 0.047, 0.5, 1, 1.234, 25].map(formatShare))
      .toEqual(['0%', '<0.01%', '0.21%', '4.7%', '50%', '100%', '123%', '2500%']);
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
