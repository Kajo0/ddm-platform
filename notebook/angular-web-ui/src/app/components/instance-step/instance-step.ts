import {Component, computed, inject, signal} from '@angular/core';
import {FormsModule} from '@angular/forms';
import {MatButton} from '@angular/material/button';
import {MatDialog} from '@angular/material/dialog';
import {MatFormField, MatLabel} from '@angular/material/form-field';
import {MatInput} from '@angular/material/input';
import {firstValueFrom} from 'rxjs';
import {shortId} from '../../logic/format';
import {Health, Instance} from '../../model/instance-info';
import {ExperimentStore} from '../../services/experiment.store';
import {RestService} from '../../services/rest.service';
import {ActionNote} from '../action-note/action-note';
import {Action} from '../action/action';
import {confirm} from '../confirmation-dialog/confirmation-dialog';
import {StepPanel} from '../step-panel/step-panel';

const HEALTH_TEXT: Record<Health, string> = {
  'starting': 'Starting', 'ready': 'Ready', 'not-responding': 'Not responding'
};

@Component({
  selector: 'app-instance-step',
  imports: [FormsModule, MatButton, MatFormField, MatLabel, MatInput, StepPanel, ActionNote],
  providers: [Action],
  templateUrl: './instance-step.html',
  styleUrl: './instance-step.scss'
})
export class InstanceStep {

  readonly store = inject(ExperimentStore);
  readonly action = inject(Action);
  private readonly rest = inject(RestService);
  private readonly dialog = inject(MatDialog);

  readonly shortId = shortId;

  readonly fields = [
    {name: 'Workers', value: signal<number | null>(2)},
    {name: 'CPUs per node', value: signal<number | null>(2)},
    {name: 'Master memory, GB', value: signal<number | null>(4)},
    {name: 'Worker memory, GB', value: signal<number | null>(2)},
    {name: 'Disk, GB', value: signal<number | null>(5)}
  ];
  readonly valid = computed(() => this.fields.every(field => (field.value() ?? 0) >= 1));

  readonly summary = computed(() => {
    const instance = this.store.instance();
    return instance ? `${this.workers(instance)} workers, ${this.healthText(instance).toLowerCase()}` : 'None yet';
  });

  workers(instance: Instance): number {
    return this.nodes(instance).filter(node => node.type === 'worker').length;
  }

  nodes(instance: Instance) {
    return Object.values(instance.nodes);
  }

  healthText(instance: Instance): string {
    return HEALTH_TEXT[this.store.health()[instance.id] ?? 'starting'];
  }

  create(): Promise<void> {
    return this.action.run('Creating the instance', async () => {
      const [workers, cpu, masterMemory, workerMemory, disk] = this.fields.map(field => field.value()!);
      const id = await firstValueFrom(this.rest.instanceCreateSetup(workers, cpu, disk, masterMemory, workerMemory));
      await this.store.loadInstances();
      this.store.selectedInstanceId.set(id);
    });
  }

  async destroy(instance: Instance): Promise<void> {
    const confirmed = await confirm(this.dialog, {
      title: `Destroy instance ${shortId(instance.id)}?`,
      text: 'Its containers and the data on them are removed. Uploaded files and collected results stay.',
      confirm: 'Destroy instance'
    });
    if (confirmed) {
      await this.action.run('Destroying the instance', async () => {
        await firstValueFrom(this.rest.instanceDestroy(instance.id));
        await this.store.loadInstances();
      });
    }
  }

  async destroyAll(): Promise<void> {
    const confirmed = await confirm(this.dialog, {
      title: `Destroy all ${this.store.instances().length} instances?`,
      text: 'Their containers and the data on them are removed. Uploaded files and collected results stay.',
      confirm: 'Destroy all'
    });
    if (confirmed) {
      await this.action.run('Destroying all instances', async () => {
        await firstValueFrom(this.rest.instanceDestroyAll());
        await this.store.loadInstances();
      });
    }
  }

}
