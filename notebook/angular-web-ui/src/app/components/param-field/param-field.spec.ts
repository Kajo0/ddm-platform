import {TestBed} from '@angular/core/testing';
import {ParamInfo} from '../../model/param-info';
import {ParamField} from './param-field';

describe('ParamField', () => {

  const kernel: ParamInfo = {
    name: 'kernel', type: 'String', defaultValue: 'linear', startValue: 'rbf', description: 'Kernel of the SVM',
    values: [{value: 'rbf', meaning: 'curved borders'}, {value: 'linear', meaning: 'straight borders'}], onlyListed: true
  };
  const groups: ParamInfo = {
    name: 'groups', type: 'Integer', defaultValue: '-1', startValue: null, description: 'Number of clusters',
    values: [{value: '-1', meaning: 'calculated'}], onlyListed: false
  };

  async function render(param: ParamInfo, value: string, optional = false) {
    const fixture = TestBed.createComponent(ParamField);
    fixture.componentRef.setInput('param', param);
    fixture.componentRef.setInput('value', value);
    fixture.componentRef.setInput('optional', optional);
    await fixture.whenStable();
    return {fixture, element: fixture.nativeElement as HTMLElement};
  }

  it('explains only the selected value of a list', async () => {
    const {element} = await render(kernel, 'rbf');

    expect(element.querySelector('select')?.value).toBe('rbf');
    const help = element.querySelector('.help')!.textContent;
    expect(help).toContain('curved borders');
    expect(help).not.toContain('straight borders');
    expect(help).toContain('Default: linear.');
    expect([...element.querySelectorAll('option')].map(option => option.textContent))
      .toEqual(['rbf: curved borders', 'linear: straight borders']);
  });

  it('keeps and marks a value that is not on the list', async () => {
    const {element} = await render(kernel, 'poly');

    expect(element.querySelector('select')?.value).toBe('poly');
    expect(element.querySelector('[role=alert]')?.textContent).toContain('not on the list');
  });

  it('can be left at the default', async () => {
    const {element} = await render(kernel, '', true);

    expect(element.querySelector('option')?.textContent).toContain('Default (linear)');
    expect(element.querySelector('[role=alert]')).toBeNull();
  });

  it('sets a suggested number', async () => {
    const {fixture, element} = await render(groups, '3');

    expect(element.querySelector('input')?.type).toBe('number');
    [...element.querySelectorAll('button')].find(button => button.textContent?.trim() === '-1')!.click();

    expect(fixture.componentInstance.value()).toBe('-1');
  });

  it('stops the arrows at the limits and offers only possible values', async () => {
    const shifts: ParamInfo = {
      ...groups, limits: [{relation: '>=', value: '1'}, {relation: '<', value: '${node-count}'}],
      values: [{value: '1', meaning: 'one node'}, {value: '2', meaning: 'two nodes'}]
    };
    const {fixture, element} = await render(shifts, '1');
    fixture.componentRef.setInput('scope', {labels: null, attributes: null, nodes: 2});
    await fixture.whenStable();

    expect(element.querySelector('input')).toMatchObject({min: '1', max: '1'});
    expect([...element.querySelectorAll('button')].map(button => button.textContent)).toEqual(['1']);
    expect(element.querySelector('.help')!.textContent).toContain('Allowed: 1.');
  });

});
