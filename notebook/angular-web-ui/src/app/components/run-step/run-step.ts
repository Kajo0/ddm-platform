import {Component, computed, inject, linkedSignal, signal, viewChild} from '@angular/core';
import {FormsModule} from '@angular/forms';
import {MatButton} from '@angular/material/button';
import {MatFormField, MatLabel} from '@angular/material/form-field';
import {MatOption, MatSelect} from '@angular/material/select';
import {firstValueFrom} from 'rxjs';
import {startingParams} from '../../logic/described-params';
import {Param, toJson} from '../../logic/params';
import {ExperimentStore, isActive} from '../../services/experiment.store';
import {RestService} from '../../services/rest.service';
import {ActionNote} from '../action-note/action-note';
import {Action} from '../action/action';
import {ParamsEditor} from '../params-editor/params-editor';
import {StepPanel} from '../step-panel/step-panel';

@Component({
  selector: 'app-run-step',
  imports: [FormsModule, MatButton, MatFormField, MatLabel, MatSelect, MatOption, StepPanel, ActionNote, ParamsEditor],
  providers: [Action],
  templateUrl: './run-step.html',
  styles: `
    form { gap: 1.25rem; }
    .fields { grid-template-columns: repeat(auto-fit, minmax(14rem, 1fr)); max-width: 80rem; }
  `
})
export class RunStep {

  readonly store = inject(ExperimentStore);
  readonly action = inject(Action);
  private readonly rest = inject(RestService);
  private readonly editor = viewChild(ParamsEditor);

  readonly algorithms = this.store.sentAlgorithms;
  readonly data = computed(() => {
    const scattered = this.store.instance()?.info.dataScatter ?? {};
    return this.store.data().filter(data => scattered[data.id]);
  });
  readonly distanceFunctions = computed(() => {
    const sent = this.store.instance()?.info.distanceFunctionScatter ?? [];
    return this.store.distanceFunctions().filter(item => sent.includes(item.id));
  });

  readonly algorithmId = keepChoice(() => this.algorithms().map(algorithm => algorithm.id));
  readonly trainDataId = keepChoice(() => this.data().map(data => data.id));
  readonly testDataId = signal<string | null>(null);
  readonly distance = signal('euclidean');

  readonly algorithm = computed(() => this.store.algorithm(this.algorithmId() ?? ''));
  readonly classification = computed(() => this.algorithm()?.algorithmType === 'classification');
  private readonly labels = computed(() => {
    const counts = this.store.instance()?.info.dataScatter[this.trainDataId() ?? '']?.labelCounts;
    return new Set(Object.values(counts ?? {}).flatMap(node => Object.keys(node))).size || 3;
  });
  readonly params = linkedSignal<Param[]>(() => {
    const algorithm = this.algorithm();
    return algorithm
      ? startingParams(algorithm.parameters, algorithm.algorithmType, this.labels(), Math.floor(Math.random() * 1_000_000))
      : [];
  });

  readonly available = computed(() => this.store.ready() && this.algorithms().length > 0 && this.data().length > 0);
  readonly running = computed(() => this.store.runs()
    .some(run => run.instanceId === this.store.selectedInstanceId() && isActive(run)));
  readonly blocked = computed(() => {
    if (!this.available()) {
      return 'Needs data and an algorithm on an instance that is ready.';
    }
    if (this.running()) {
      return 'An instance runs one algorithm at a time.';
    }
    return this.classification() && !this.testDataId() ? 'Classification needs test data.' : '';
  });
  readonly invalid = computed(() => !!this.editor()?.error());

  start(): Promise<void> {
    return this.action.run('Starting the run', async () => {
      const distance = this.distanceFunctions().some(item => item.id === this.distance())
        ? {name: 'distanceFunctionId', value: this.distance()}
        : {name: 'distanceFunctionName', value: this.distance()};
      const params = this.params().some(param => param.name.startsWith('distanceFunction'))
        ? this.params() : [...this.params(), distance];
      const id = await firstValueFrom(this.rest.executionStart(this.store.selectedInstanceId()!, this.algorithmId()!,
        this.trainDataId()!, toJson(params), this.testDataId() ?? undefined));
      await this.store.loadRuns();
      this.store.selectRun(id);
      this.store.section.set('results');
    });
  }

}

function keepChoice(ids: () => string[]) {
  return linkedSignal<string[], string | null>({
    source: ids,
    computation: (available, previous) =>
      previous?.value && available.includes(previous.value) ? previous.value : available[0] ?? null
  });
}
