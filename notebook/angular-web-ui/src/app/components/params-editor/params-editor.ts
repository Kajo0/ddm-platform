import {Component, computed, input, model, signal} from '@angular/core';
import {FormsModule} from '@angular/forms';
import {MatButton} from '@angular/material/button';
import {MatMenu, MatMenuItem, MatMenuTrigger} from '@angular/material/menu';
import {DatasetFacts, optionalParams} from '../../logic/described-params';
import {problemsOf, scopeOf} from '../../logic/limits';
import {Param, parseParams, toJson, valuesOf} from '../../logic/params';
import {ParamInfo} from '../../model/param-info';
import {ParamField} from '../param-field/param-field';

@Component({
  selector: 'app-params-editor',
  imports: [FormsModule, MatButton, MatMenu, MatMenuItem, MatMenuTrigger, ParamField],
  templateUrl: './params-editor.html',
  styleUrl: './params-editor.scss'
})
export class ParamsEditor {

  readonly params = model.required<Param[]>();
  readonly described = input<ParamInfo[] | null>(null);

  readonly facts = input<DatasetFacts>({labels: null, attributes: null});
  readonly defaults = input<Param[] | null>(null);

  readonly scope = computed(() => scopeOf(this.described(), valuesOf(this.params()), this.facts()));
  readonly problems = computed(() => problemsOf(this.described(), valuesOf(this.params()), this.facts()));
  readonly hiddenProblems = computed(() => Object.entries(this.problems())
    .filter(([name]) => this.text() !== null || !this.params().some(param => param.name === name && !param.own)));
  readonly unchanged = computed(() => toJson(this.params()) === toJson(this.defaults() ?? []));
  readonly optional = computed(() => optionalParams(this.described(), this.params()));

  readonly text = signal<string | null>(null);
  readonly error = computed(() => {
    const text = this.text();
    return text === null ? '' : parseParams(text).error ?? '';
  });

  change(index: number, part: Partial<Param>): void {
    this.params.update(params => params.map((param, i) => i === index ? {...param, ...part} : param));
  }

  help(param: Param): ParamInfo | undefined {
    return param.own ? undefined : this.described()?.find(({name}) => name === param.name);
  }

  add(param?: ParamInfo): void {
    this.params.update(params => [...params, param
      ? {name: param.name, value: param.defaultValue ?? ''} : {name: '', value: '', own: true}]);
  }

  remove(index: number): void {
    this.params.update(params => params.filter((_, i) => i !== index));
  }

  newSeed(index: number): void {
    this.change(index, {value: String(Math.floor(Math.random() * 1_000_000))});
  }

  editText(text: string): void {
    this.text.set(text);
    const parsed = parseParams(text).params;
    if (parsed) {
      this.params.set(parsed);
    }
  }

  reset(): void {
    this.params.set(this.defaults()!);
    if (this.text() !== null) {
      this.text.set(toJson(this.params()));
    }
  }

  toggleText(): void {
    this.text.set(this.text() === null ? toJson(this.params()) : null);
  }

}
