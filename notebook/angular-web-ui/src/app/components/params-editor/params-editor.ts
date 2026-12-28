import {Component, computed, model, signal} from '@angular/core';
import {FormsModule} from '@angular/forms';
import {MatButton} from '@angular/material/button';
import {Param, parseParams, toJson} from '../../logic/params';

@Component({
  selector: 'app-params-editor',
  imports: [FormsModule, MatButton],
  templateUrl: './params-editor.html',
  styleUrl: './params-editor.scss'
})
export class ParamsEditor {

  readonly params = model.required<Param[]>();

  readonly text = signal<string | null>(null);
  readonly error = computed(() => {
    const text = this.text();
    return text === null ? '' : parseParams(text).error ?? '';
  });

  change(index: number, part: Partial<Param>): void {
    this.params.update(params => params.map((param, i) => i === index ? {...param, ...part} : param));
  }

  add(): void {
    this.params.update(params => [...params, {name: '', value: ''}]);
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
