import {Component, computed, input, model, signal} from '@angular/core';
import {FormsModule} from '@angular/forms';
import {MatButton} from '@angular/material/button';
import {MatMenu, MatMenuItem, MatMenuTrigger} from '@angular/material/menu';
import {optionalParams} from '../../logic/described-params';
import {Param, parseParams, toJson} from '../../logic/params';
import {ParamInfo} from '../../model/param-info';
import {ParamHelp} from '../param-help/param-help';

@Component({
  selector: 'app-params-editor',
  imports: [FormsModule, MatButton, MatMenu, MatMenuItem, MatMenuTrigger, ParamHelp],
  templateUrl: './params-editor.html',
  styleUrl: './params-editor.scss'
})
export class ParamsEditor {

  readonly params = model.required<Param[]>();
  readonly described = input<ParamInfo[] | null>(null);

  readonly optional = computed(() => optionalParams(this.described(), this.params()));

  readonly text = signal<string | null>(null);
  readonly error = computed(() => {
    const text = this.text();
    return text === null ? '' : parseParams(text).error ?? '';
  });

  change(index: number, part: Partial<Param>): void {
    this.params.update(params => params.map((param, i) => i === index ? {...param, ...part} : param));
  }

  help(name: string): ParamInfo | undefined {
    return this.described()?.find(param => param.name === name);
  }

  add(param?: ParamInfo): void {
    this.params.update(params => [...params, {name: param?.name ?? '', value: param?.defaultValue ?? ''}]);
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

  toggleText(): void {
    this.text.set(this.text() === null ? toJson(this.params()) : null);
  }

}
