import {Component, computed, inject, input} from '@angular/core';
import {MatButton} from '@angular/material/button';
import {Section} from '../../logic/steps';
import {ExperimentStore} from '../../services/experiment.store';

const NEXT: Partial<Record<Section, { section: Section; name: string }>> = {
  instance: {section: 'data', name: 'Data'},
  data: {section: 'algorithm', name: 'Algorithm'},
  algorithm: {section: 'run', name: 'Run'}
};

@Component({
  selector: 'app-step-panel',
  imports: [MatButton],
  template: `
    <section class="stack" [hidden]="store.section() !== section()" [attr.aria-labelledby]="'heading-' + section()">
      <h2 tabindex="-1" [id]="'heading-' + section()">{{ heading() }}</h2>
      <ng-content/>
      @if (next(); as step) {
        <div class="next"><button matButton="outlined" type="button" (click)="go(step.section)">Next: {{ step.name }}</button></div>
      }
    </section>
  `,
  styles: `
    section { gap: 1.25rem; }
    [hidden] { display: none; }
    h2 { font-size: 1.5rem; font-weight: 600; outline: none; }
    .next { padding-top: 1rem; border-top: 1px solid var(--line); }
  `
})
export class StepPanel {

  readonly store = inject(ExperimentStore);

  readonly section = input.required<Section>();
  readonly heading = input.required<string>();

  readonly next = computed(() => {
    const section = this.section();
    return section in this.store.done() && this.store.done()[section as 'data'] ? NEXT[section] : undefined;
  });

  go(section: Section): void {
    this.store.section.set(section);
    setTimeout(() => document.getElementById(`heading-${section}`)?.focus());
  }

}
