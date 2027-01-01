import {Component, computed, inject, signal, viewChild} from '@angular/core';
import {FormsModule} from '@angular/forms';
import {MatButton} from '@angular/material/button';
import {firstValueFrom} from 'rxjs';
import {AlgorithmInfo} from '../../model/algorithm-info';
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
  styleUrl: './algorithm-step.scss'
})
export class AlgorithmStep {

  readonly store = inject(ExperimentStore);
  readonly action = inject(Action);
  private readonly rest = inject(RestService);
  private readonly fileField = viewChild.required(FileField);

  readonly file = signal<File | null>(null);
  readonly chosenId = signal<string | null>(null);
  readonly chosen = computed(() => this.store.algorithm(this.chosenId() ?? '') ?? this.store.algorithms()[0]);

  needs(algorithm: AlgorithmInfo): string {
    return [
      algorithm.algorithmType === 'clustering' ? 'Finds groups in the training data, test data is optional.'
        : 'Predicts labels, needs test data.',
      algorithm.onlyNumerical ? 'Works on numeric attributes.' : '',
      algorithm.onlyNominal ? 'Works on nominal attributes.' : '',
      algorithm.onlySingleNode ? 'Made for an instance with one worker.' : ''
    ].filter(Boolean).join(' ');
  }

  onInstance(id: string): boolean {
    return this.store.sentAlgorithms().some(algorithm => algorithm.id === id);
  }

  upload(): Promise<void> {
    return this.action.run('Uploading the algorithm', async () => {
      const id = await firstValueFrom(this.rest.algorithmUpload(this.file()!));
      this.fileField().clear();
      await Promise.all([this.store.loadAlgorithms(), this.store.loadInstances()]);
      this.chosenId.set(id);
    });
  }

  send(id: string): Promise<void> {
    return this.action.run('Sending the algorithm', async () => {
      await firstValueFrom(this.rest.algorithmBroadcast(this.store.selectedInstanceId()!, id));
      await this.store.loadInstances();
    });
  }

}
