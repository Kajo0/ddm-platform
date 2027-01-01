import {DatePipe} from '@angular/common';
import {Component, computed, inject, linkedSignal, viewChild} from '@angular/core';
import {progress} from '../../logic/experiment-summary';
import {runStatus} from '../../logic/run-status';
import {Experiment} from '../../model/experiment-info';
import {ExperimentStore} from '../../services/experiment.store';
import {ExperimentForm} from '../experiment-form/experiment-form';
import {ExperimentSummary} from '../experiment-summary/experiment-summary';
import {StepPanel} from '../step-panel/step-panel';

@Component({
  selector: 'app-experiments',
  imports: [DatePipe, StepPanel, ExperimentForm, ExperimentSummary],
  templateUrl: './experiments.html',
  styleUrls: ['../runs-table/runs-table.scss', './experiments.scss']
})
export class Experiments {

  readonly store = inject(ExperimentStore);
  private readonly form = viewChild.required(ExperimentForm);

  private readonly none = computed(() => !this.store.experiments().length);
  readonly open = linkedSignal(() => this.none());

  readonly rows = computed(() => this.store.experiments().map(experiment => ({
    experiment,
    status: runStatus(experiment.status),
    progress: progress(experiment)
  })));

  started(id: string): void {
    this.open.set(false);
    this.store.selectedExperimentId.set(id);
  }

  async copy(experiment: Experiment): Promise<void> {
    this.open.set(true);
    await this.form().copy(experiment);
    document.getElementById('new-experiment')?.scrollIntoView();
  }

}
