import {Component, computed, inject, signal, viewChild} from '@angular/core';
import {FormsModule} from '@angular/forms';
import {MatButton} from '@angular/material/button';
import {firstValueFrom} from 'rxjs';
import {ExperimentStore} from '../../services/experiment.store';
import {RestService} from '../../services/rest.service';
import {ActionNote} from '../action-note/action-note';
import {Action} from '../action/action';
import {FileField} from '../file-field/file-field';
import {StepPanel} from '../step-panel/step-panel';

@Component({
  selector: 'app-algorithm-step',
  imports: [FormsModule, MatButton, StepPanel, ActionNote, FileField],
  providers: [Action],
  templateUrl: './algorithm-step.html',
  styles: `
    li { display: flex; align-items: center; justify-content: space-between; min-height: 2.5rem; border-bottom: 1px solid var(--line); }
    ul { list-style: none; }
  `
})
export class AlgorithmStep {

  readonly store = inject(ExperimentStore);
  readonly action = inject(Action);
  private readonly rest = inject(RestService);
  private readonly fileField = viewChild.required(FileField);

  readonly file = signal<File | null>(null);
  readonly sent = computed(() => this.store.algorithms().filter(algorithm => this.onInstance(algorithm.id)));
  readonly summary = computed(() => this.sent().map(algorithm => algorithm.algorithmName).join(', ')
    || (this.store.algorithms().length ? 'Not on the nodes yet' : 'None yet'));

  onInstance(id: string): boolean {
    return !!this.store.instance()?.info.algorithmScatter.includes(id);
  }

  upload(): Promise<void> {
    return this.action.run('Uploading the algorithm', async () => {
      await firstValueFrom(this.rest.algorithmUpload(this.file()!));
      this.fileField().clear();
      await Promise.all([this.store.loadAlgorithms(), this.store.loadInstances()]);
    });
  }

  send(id: string): Promise<void> {
    return this.action.run('Sending the algorithm', async () => {
      await firstValueFrom(this.rest.algorithmBroadcast(this.store.selectedInstanceId()!, id));
      await this.store.loadInstances();
    });
  }

}
