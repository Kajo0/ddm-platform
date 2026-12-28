import {Component, input} from '@angular/core';
import {Action} from '../action/action';

@Component({
  selector: 'app-action-note',
  template: `
    @if (action().busy(); as name) {
      <p role="status" class="soft">{{ name }}…</p>
    } @else if (action().failed(); as name) {
      <p role="alert"><strong>{{ name }} failed.</strong> {{ action().error() }}</p>
    } @else if (action().done()) {
      <p role="status" class="soft">{{ action().done() }}</p>
    }
  `,
  styles: `
    p { overflow-wrap: anywhere; }
    [role=alert] { padding-left: .75rem; border-left: 3px solid var(--failed); }
    strong { color: var(--failed); }
  `
})
export class ActionNote {

  readonly action = input.required<Action>();

}
