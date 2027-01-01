import {Component, computed, input, model} from '@angular/core';
import {FormsModule} from '@angular/forms';
import {DatasetFacts, paramField} from '../../logic/described-params';
import {ParamInfo} from '../../model/param-info';

let nextId = 0;

@Component({
  selector: 'app-param-field',
  imports: [FormsModule],
  templateUrl: './param-field.html',
  styleUrl: './param-field.scss'
})
export class ParamField {

  readonly param = input.required<ParamInfo>();
  readonly value = model.required<string>();
  readonly dataset = input<DatasetFacts>({labels: null, attributes: null});
  readonly optional = input(false);

  readonly id = `param-${nextId++}`;
  readonly field = computed(() => paramField(this.param(), this.dataset()));
  readonly selected = computed(() => this.field().values.find(({value}) => value === this.value()));
  readonly unlisted = computed(() => this.field().kind === 'list' && !!this.value() && !this.selected());
  readonly defaultText = computed(() => {
    const value = this.param().defaultValue;
    return value === null ? 'Not set' : `Default (${value})`;
  });

  change(value: unknown): void {
    this.value.set(value === null ? '' : String(value));
  }

}
