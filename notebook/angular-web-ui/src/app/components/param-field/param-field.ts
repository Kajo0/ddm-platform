import {Component, computed, input, model} from '@angular/core';
import {FormsModule} from '@angular/forms';
import {paramField} from '../../logic/described-params';
import {allowedText, arrowRange, problemOf, Scope} from '../../logic/limits';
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
  readonly scope = input<Scope>({labels: null, attributes: null});
  readonly optional = input(false);

  readonly id = `param-${nextId++}`;
  readonly field = computed(() => paramField(this.param(), this.scope()));
  readonly selected = computed(() => this.field().values.find(({value}) => value === this.value()));
  readonly unlisted = computed(() => this.field().kind === 'list' && !!this.value() && !this.selected());
  readonly problem = computed(() => problemOf(this.param(), this.value(), this.scope()));
  readonly allowed = computed(() => this.param().limits?.length ? allowedText(this.param(), this.scope()) : '');
  readonly arrows = computed(() => arrowRange(this.param(), this.scope(), this.field().step));
  readonly suggestions = computed(() => this.field().values
    .filter(({value}) => !problemOf(this.param(), value, this.scope())));
  readonly defaultText = computed(() => {
    const value = this.param().defaultValue;
    return value === null ? 'Not set' : `Default (${value})`;
  });

  change(value: unknown): void {
    this.value.set(value === null ? '' : String(value));
  }

}
