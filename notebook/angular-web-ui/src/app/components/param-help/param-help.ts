import {Component, computed, input} from '@angular/core';
import {ParamInfo} from '../../model/param-info';

@Component({
  selector: 'app-param-help',
  template: `
    <p>{{ text() }}</p>
    @if (param().examples.length) {
      @if (collapsed()) {
        <details>
          <summary>Values</summary>
          <ul>
            @for (example of param().examples; track example) { <li>{{ example }}</li> }
          </ul>
        </details>
      } @else {
        <ul>
          @for (example of param().examples; track example) { <li>{{ example }}</li> }
        </ul>
      }
    }
  `,
  styles: `
    :host { display: block; color: var(--ink-soft); font-size: .875rem; line-height: 1.35; overflow-wrap: anywhere; }
    summary { font-weight: 400; }
    ul { padding-left: 1rem; }
  `
})
export class ParamHelp {

  readonly param = input.required<ParamInfo>();
  readonly collapsed = input(false);

  readonly text = computed(() => {
    const {description, defaultValue} = this.param();
    return defaultValue === null ? `${description}.` : `${description}. Default: ${defaultValue}.`;
  });

}
