import {TestBed} from '@angular/core/testing';
import {ParamInfo} from '../../model/param-info';
import {ParamsEditor} from './params-editor';

describe('ParamsEditor', () => {

  const described: ParamInfo[] = [
    {name: 'b', type: 'Integer', defaultValue: null, startValue: '2', description: 'Border clusters',
      values: [{value: '2', meaning: 'two'}], onlyListed: false},
    {name: 'debug', type: 'Boolean', defaultValue: 'false', startValue: null, description: 'More logs',
      values: [{value: 'true', meaning: null}, {value: 'false', meaning: null}], onlyListed: true}
  ];

  function render(params: { name: string; value: string }[], infos: ParamInfo[] | null) {
    const fixture = TestBed.createComponent(ParamsEditor);
    fixture.componentRef.setInput('params', params);
    fixture.componentRef.setInput('described', infos);
    fixture.detectChanges();
    return fixture;
  }

  it('explains the parameters it shows', () => {
    const text = render([{name: 'b', value: '2'}], described).nativeElement.textContent;

    expect(text).toContain('Border clusters');
    expect(text).not.toContain('More logs');
  });

  it('adds a described parameter with its default value', () => {
    const fixture = render([{name: 'b', value: '2'}], described);

    fixture.componentInstance.add(described[1]);

    expect(fixture.componentInstance.params()).toEqual([{name: 'b', value: '2'}, {name: 'debug', value: 'false'}]);
    expect(fixture.componentInstance.optional()).toEqual([]);
  });

  it('lets only the name of an own parameter be typed', () => {
    const fixture = render([{name: 'b', value: '2'}], described);
    const names = () => fixture.nativeElement.querySelectorAll('input[aria-label^="Name"]').length;
    expect(names()).toBe(0);

    fixture.componentInstance.add();
    fixture.componentInstance.change(1, {name: 'b'});
    fixture.detectChanges();

    expect(names()).toBe(1);
  });

  it('points at a value that is not possible, also one written as JSON', () => {
    const limited: ParamInfo[] = [{...described[0], limits: [{relation: '>=', value: '1'}]}];
    const fixture = render([{name: 'b', value: '-100'}], limited);
    const alerts = () => [...fixture.nativeElement.querySelectorAll('[role=alert]')].map(item => item.textContent.trim());
    expect(alerts()).toEqual(['-100 is not possible here. Allowed: at least 1.']);

    fixture.componentInstance.toggleText();
    fixture.componentInstance.editText('{"b": -5}');
    fixture.detectChanges();
    expect(alerts()).toEqual(['b: -5 is not possible here. Allowed: at least 1.']);

    fixture.componentInstance.editText('{}');
    fixture.detectChanges();
    expect(alerts()).toEqual(['b: Enter a value.']);
  });

  it('goes back to the defaults, also in JSON', () => {
    const fixture = render([{name: 'b', value: '7'}], described);
    fixture.componentRef.setInput('defaults', [{name: 'b', value: '2'}]);
    fixture.componentInstance.toggleText();

    fixture.componentInstance.reset();

    expect(fixture.componentInstance.params()).toEqual([{name: 'b', value: '2'}]);
    expect(fixture.componentInstance.text()).toContain('"b": "2"');
    expect(fixture.componentInstance.unchanged()).toBe(true);
  });

});
