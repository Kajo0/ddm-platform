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

});
