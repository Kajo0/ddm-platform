import {ParamInfo, ParamLimit} from '../model/param-info';
import {allowedText, arrowRange, labelProblem, problemOf, problemsOf, scopeOf} from './limits';

const limit = (text: string): ParamLimit => {
  const [relation, ...value] = text.split(' ');
  return {relation, value: value.join(' ')} as ParamLimit;
};
const param = (name: string, limits: string[], more: Partial<ParamInfo> = {}): ParamInfo => ({
  name, type: 'Integer', defaultValue: null, startValue: '1', description: '', values: [], onlyListed: false,
  limits: limits.map(limit), specialValues: [], ...more
});
const iris = {labels: ['A', 'B', 'C'], attributes: 4, nodes: 4, samples: 150};

describe('limits of parameters', () => {

  const groups = param('groups', ['>= 1', '<= ${sample-count}'], {specialValues: ['-1', '-2']});

  it.each(['1', '150', '-1', '-2'])('accept %s groups', value => {
    expect(problemOf(groups, value, iris)).toBe('');
  });

  it.each(['-100', '0', '151'])('refuse %s groups and say what is allowed', value => {
    expect(problemOf(groups, value, iris)).toBe(`${value} is not possible here. Allowed: 1 to 150, or -1, -2.`);
  });

  it('are written for the dataset and the nodes', () => {
    expect(allowedText(param('shifts', ['>= 1', '< ${node-count}']), iris)).toBe('1 to 3');
    expect(allowedText(param('add', ['>= 0 - ${label-count}', '<= ${label-count}']), iris)).toBe('-3 to 3');
    expect(allowedText(param('share', ['> 0', '<= 0.5'], {type: 'Double'}), iris)).toBe('above 0, at most 0.5');
    expect(allowedText(param('drifts', ['>= 2', '<= ${node-count}']), {...iris, nodes: 2})).toBe('2');
  });

  it('are not checked while the dataset or the nodes are not known', () => {
    const unknown = {labels: null, attributes: null};
    expect(problemOf(param('shifts', ['>= 1', '< ${node-count}']), '9', unknown)).toBe('');
    expect(problemOf(param('shifts', ['>= 1', '< ${node-count}']), '0', unknown)).toContain('at least 1');
  });

  it('say when no value is possible', () => {
    expect(problemOf(param('shifts', ['>= 1', '< ${node-count}']), '1', {...iris, nodes: 1}))
      .toBe('No value is possible with this dataset and number of nodes.');
  });

  it('depend on other parameters and their defaults', () => {
    const splits = param('splits', ['>= 2'], {specialValues: ['-1'], defaultValue: '-1'});
    const shift = param('shift', ['> 0', '<= 0.5', '<= 1 / ${splits}'], {type: 'Double'});
    const check = (values: Record<string, string>) => problemsOf([shift, splits], values, iris);

    expect(check({shift: '0.3', splits: '3'})).toEqual({});
    expect(check({shift: '0.4', splits: '3'}))
      .toEqual({shift: '0.4 is not possible here. Allowed: above 0, at most 0.3333.'});
    expect(check({shift: '0.5', splits: ''})).toEqual({});
    expect(Object.keys(check({shift: '0.6', splits: '-1'}))).toEqual(['shift']);

    const keep = param('keep', ['>= 0', '< 1'], {type: 'Double', defaultValue: '0.8'});
    const added = param('added', ['>= 0', '< 1 - ${keep}'], {type: 'Double', defaultValue: '0.05'});
    expect(Object.keys(problemsOf([keep, added], {keep: '', added: '0.3'}, iris))).toEqual(['added']);
  });

  it('refuse text and parts of whole numbers', () => {
    expect(problemOf(groups, '2.5', iris)).toBe('Enter a whole number.');
    expect(problemOf(groups, 'many', iris)).toBe('Enter a whole number.');
    expect(problemOf(param('share', [], {type: 'Double'}), 'x', iris)).toBe('Enter a number.');
    expect(problemOf(param('name', [], {type: 'String'}), 'x', iris)).toBe('');
  });

  it('refuse a value that is not on a closed list or not in the dataset', () => {
    const kernel = param('kernel', [], {type: 'String', onlyListed: true, values: [{value: 'rbf', meaning: null}]});
    expect(problemOf(kernel, 'poly', iris)).toContain('not on the list');
    const label = param('label', [], {type: 'String', startValue: '${any-label}'});
    expect(problemOf(label, 'A', iris)).toBe('');
    expect(problemOf(label, 'Z', iris)).toContain('not on the list');
  });

  it('ask for a value only when there is no default', () => {
    expect(problemOf(param('b', []), '', iris)).toBe('Enter a value.');
    expect(problemOf(param('b', [], {defaultValue: '2'}), '', iris)).toBe('');
    expect(problemOf(param('b', [], {startValue: null}), '', iris)).toBe('');
    expect(problemOf(param('seed', [], {startValue: '${random-seed}'}), '', iris)).toBe('');
  });

  it('find parameters that were removed but are needed', () => {
    const described = [groups, param('b', []), param('k', [], {defaultValue: '3'})];
    expect(problemsOf(described, {groups: '3'}, iris)).toEqual({b: 'Enter a value.'});
    expect(problemsOf(null, {}, iris)).toEqual({});
  });

  it('accept descriptions of an older coordinator', () => {
    const old = {...param('groups', []), limits: undefined, specialValues: undefined};
    expect(problemOf(old, '-100', iris)).toBe('');
    expect(allowedText(old, iris)).toBe('');
  });

  it('stop the arrows of a number field', () => {
    expect(arrowRange(groups, iris, 1)).toEqual({min: 1, max: 150});
    expect(arrowRange(param('x', ['> 0', '< 1'], {type: 'Double'}), iris, .01)).toEqual({min: .01, max: .99});
    const scope = scopeOf([], {splits: '3'}, iris);
    expect(arrowRange(param('x', ['<= 1 / ${splits}'], {type: 'Double'}), scope, .01)).toEqual({min: null, max: .33});
  });

});

describe('labels an algorithm can use', () => {

  const data = (type: string | null) => ({labelIndex: 1, colTypes: ['numeric', type as string]});

  it('have to be numbers only if it says so', () => {
    expect(labelProblem({algorithmName: 'SVM', onlyNumericLabels: true}, data('nominal'))).toContain('SVM');
    expect(labelProblem({algorithmName: 'SVM', onlyNumericLabels: true}, data('numeric'))).toBe('');
    expect(labelProblem({algorithmName: 'SVM', onlyNumericLabels: true}, data(null))).toBe('');
    expect(labelProblem({algorithmName: 'K', onlyNumericLabels: false}, data('nominal'))).toBe('');
    expect(labelProblem({algorithmName: 'K'}, data('nominal'))).toBe('');
    expect(labelProblem({algorithmName: 'SVM', onlyNumericLabels: true}, undefined)).toBe('');
  });

});
