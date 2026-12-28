import {Component, computed, input, linkedSignal} from '@angular/core';

@Component({
  selector: 'app-step-panel',
  template: `
    <h2>
      <button type="button" [attr.aria-expanded]="open()" (click)="open.set(!open())">
        <span class="number" [class.complete]="complete()">{{ number() }}</span>
        <span class="title">{{ heading() }}</span>
        <span class="summary">{{ summary() }}</span>
      </button>
    </h2>
    <div class="body stack" [hidden]="!open()">
      <ng-content/>
    </div>
  `,
  styleUrl: './step-panel.scss'
})
export class StepPanel {

  readonly number = input.required<number>();
  readonly heading = input.required<string>();
  readonly summary = input('');
  readonly complete = input(false);
  readonly available = input(true);

  readonly keepOpen = input(false);

  private readonly wanted = computed(() => this.available() && (this.keepOpen() || !this.complete()));
  readonly open = linkedSignal(() => this.wanted());

}
