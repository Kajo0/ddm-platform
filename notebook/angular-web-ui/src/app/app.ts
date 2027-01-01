import {Component, effect, ElementRef, inject, viewChild} from '@angular/core';
import {MatButton} from '@angular/material/button';
import {CONFIG} from './config';
import {AlgorithmStep} from './components/algorithm-step/algorithm-step';
import {DataStep} from './components/data-step/data-step';
import {Experiments} from './components/experiments/experiments';
import {InstanceStep} from './components/instance-step/instance-step';
import {RunDetails} from './components/run-details/run-details';
import {RunStep} from './components/run-step/run-step';
import {RunsTable} from './components/runs-table/runs-table';
import {StepList} from './components/step-list/step-list';
import {StepPanel} from './components/step-panel/step-panel';
import {ExperimentStore} from './services/experiment.store';

@Component({
  selector: 'app-root',
  imports: [MatButton, InstanceStep, DataStep, AlgorithmStep, RunStep, Experiments, RunsTable, RunDetails, StepList, StepPanel],
  templateUrl: './app.html',
  styleUrl: './app.scss'
})
export class App {

  readonly store = inject(ExperimentStore);
  readonly address = inject(CONFIG).coordinatorUrl;

  private readonly main = viewChild.required<ElementRef<HTMLElement>>('main');

  constructor() {
    this.store.load();
    effect(() => {
      this.store.section();
      this.main().nativeElement.scrollTop = 0;
    });
  }

}
