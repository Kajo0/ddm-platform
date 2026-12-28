import {Component, inject} from '@angular/core';
import {MatButton} from '@angular/material/button';
import {CONFIG} from './config';
import {AlgorithmStep} from './components/algorithm-step/algorithm-step';
import {DataStep} from './components/data-step/data-step';
import {InstanceStep} from './components/instance-step/instance-step';
import {RunDetails} from './components/run-details/run-details';
import {RunStep} from './components/run-step/run-step';
import {RunsTable} from './components/runs-table/runs-table';
import {ExperimentStore} from './services/experiment.store';

@Component({
  selector: 'app-root',
  imports: [MatButton, InstanceStep, DataStep, AlgorithmStep, RunStep, RunsTable, RunDetails],
  templateUrl: './app.html',
  styleUrl: './app.scss'
})
export class App {

  readonly store = inject(ExperimentStore);
  readonly address = inject(CONFIG).coordinatorUrl;

  constructor() {
    this.store.load();
  }

}
