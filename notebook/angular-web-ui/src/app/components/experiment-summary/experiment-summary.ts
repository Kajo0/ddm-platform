import {DatePipe} from '@angular/common';
import {Component, computed, effect, inject, input, linkedSignal, output, signal, untracked} from '@angular/core';
import {FormsModule} from '@angular/forms';
import {MatButton} from '@angular/material/button';
import {MatDialog} from '@angular/material/dialog';
import {firstValueFrom} from 'rxjs';
import {measured, progress, Subject, summarise, timeLeft} from '../../logic/experiment-summary';
import {canRecreate, computerText, nodesText} from '../../logic/experiment-setup';
import {formatBytes, formatDuration, formatShare, shortId, signed} from '../../logic/format';
import {metricName, metricsFor} from '../../logic/results';
import {runStatus} from '../../logic/run-status';
import {readableParams} from '../../logic/strategies';
import {Experiment, ExperimentRun, RecordedFile} from '../../model/experiment-info';
import {ExperimentStore} from '../../services/experiment.store';
import {RestService} from '../../services/rest.service';
import {ActionNote} from '../action-note/action-note';
import {Action} from '../action/action';
import {confirm} from '../confirmation-dialog/confirmation-dialog';
import {DifferenceBars} from '../difference-bars/difference-bars';
import {ImpactTable} from '../impact-table/impact-table';
import {LabelSpreadChart} from '../label-spread/label-spread';
import {ModelBars} from '../model-bars/model-bars';
import {RunDetails} from '../run-details/run-details';
import {RunDots} from '../run-dots/run-dots';

@Component({
  selector: 'app-experiment-summary',
  imports: [DatePipe, FormsModule, MatButton, ActionNote, DifferenceBars, ImpactTable, LabelSpreadChart, ModelBars, RunDetails, RunDots],
  providers: [Action],
  templateUrl: './experiment-summary.html',
  styleUrls: ['../runs-table/runs-table.scss', './experiment-summary.scss']
})
export class ExperimentSummary {

  readonly experiment = input.required<Experiment>();
  readonly copy = output();

  readonly store = inject(ExperimentStore);
  readonly action = inject(Action);
  private readonly rest = inject(RestService);
  private readonly dialog = inject(MatDialog);

  readonly formatShare = formatShare;
  readonly readableParams = readableParams;
  readonly metricName = metricName;
  readonly signed = signed;
  readonly shortId = shortId;
  readonly formatBytes = formatBytes;
  readonly fileKinds: Record<RecordedFile['kind'], string> = {
    DATA: 'Data', ALGORITHM: 'Algorithm', STRATEGY: 'Partitioning strategy', DISTANCE_FUNCTION: 'Distance function'
  };
  readonly runStatus = runStatus;
  readonly measured = measured;

  private readonly id = computed(() => this.experiment().id);
  readonly status = computed(() => runStatus(this.experiment().status));
  readonly running = computed(() => this.experiment().status === 'RUNNING');
  readonly waiting = computed(() => this.experiment().status === 'QUEUED');
  readonly progress = computed(() => progress(this.experiment()));
  readonly left = computed(() => {
    const left = timeLeft(this.experiment(), Date.now());
    return left === null ? '' : left < 60_000 ? 'less than a minute left' : `about ${Math.round(left / 60_000)} min left`;
  });
  readonly params = computed(() => Object.entries(this.experiment().params)
    .sort(([a], [b]) => a.localeCompare(b)).map(([name, value]) => `${name}=${value}`).join(', '));
  readonly nodes = computed(() => nodesText(this.experiment()));
  readonly computer = computed(() => this.experiment().setup ? computerText(this.experiment().setup!) : '');
  readonly node = computed(() => this.experiment().setup?.instance.nodes.find(({java}) => java) ?? null);
  readonly recreatable = computed(() => canRecreate(this.experiment(), this.store.instances()));
  readonly csvUrl = computed(() => this.rest.experimentCsvUrl(this.id()));

  readonly measures = computed(() => metricsFor(this.experiment().algorithmType));
  readonly measure = linkedSignal(() => {
    this.id();
    return metricsFor(this.experiment().algorithmType)[0];
  });
  readonly rows = computed(() => summarise(this.experiment(), this.measure()));
  readonly compared = computed(() => this.rows().some(row => row.reference));
  readonly subject = signal<Subject>('quality');
  readonly chosenView = signal<'values' | 'difference'>('values');
  readonly view = computed(() => this.compared() ? this.chosenView() : 'values');
  readonly subjectName = computed(() => ({
    quality: metricName(this.measure()), time: 'Processing time', models: 'Models sent'
  })[this.subject()]);

  readonly code = linkedSignal<string, string | null>({source: this.id, computation: () => null});
  readonly chosen = computed(() => this.rows().find(row => row.partitioning.code === this.code()) ?? null);
  readonly changesFeatures = computed(() => !!this.store.strategy(this.chosen()?.partitioning.strategy ?? '')?.changesFeatures);
  readonly runId = linkedSignal<string | null, string | null>({source: this.code, computation: () => null});
  readonly run = computed(() => this.store.execution(this.runId() ?? '') ?? null);

  constructor() {
    effect(() => {
      this.id();
      this.code();
      untracked(() => this.action.failed.set(null));
    });
    effect(() => {
      const run = this.chosen()?.partitioning.runs.find(({executionId}) => executionId === this.runId());
      const loaded = this.run();
      if (run && loaded && run.status !== 'STARTED' && (loaded.status === 'STARTED' || loaded.status === 'INITIALIZING')) {
        this.open(run);
      }
    });
  }

  duration(time: number): string {
    return formatDuration(Math.round(time));
  }

  bytes(bytes: number): string {
    return formatBytes(Math.round(bytes));
  }

  select(code: string): void {
    this.code.set(this.code() === code ? null : code);
  }

  open(run: ExperimentRun): void {
    const id = run.executionId;
    if (!id || this.action.busy()) {
      return;
    }
    this.runId.set(id);
    this.action.run('Loading the run', async () => {
      try {
        await this.store.loadRun(id);
      } catch {
        throw new Error(run.status === 'STARTED' ? 'This run is only starting. Select it again in a moment.'
          : 'The coordinator no longer has the details of this run. They are kept until it restarts.');
      }
    });
  }

  recreate(): Promise<void> {
    const experiment = this.experiment();
    return this.action.run('Recreating the instance', async () => {
      await this.store.recreateInstance(experiment);
      return `Instance ${shortId(experiment.instanceId)} is back with the files of this experiment. Choose Copy settings to run it again.`;
    });
  }

  async stop(): Promise<void> {
    const id = this.id();
    const waiting = this.waiting();
    const confirmed = await confirm(this.dialog, waiting ? {
      title: 'Take this experiment out of the queue?',
      text: 'It will not start. It stays in the list, so its settings can be copied.',
      confirm: 'Take out of queue'
    } : {
      title: 'Stop this experiment?',
      text: 'The current run is stopped. Results of the finished runs are kept.',
      confirm: 'Stop experiment'
    });
    if (confirmed) {
      await this.action.run(waiting ? 'Taking the experiment out of the queue' : 'Stopping the experiment', async () => {
        await firstValueFrom(this.rest.experimentStop(id));
      });
    }
  }

  async remove(): Promise<void> {
    const id = this.id();
    const confirmed = await confirm(this.dialog, {
      title: 'Remove this experiment?',
      text: 'Its summary and the numbers of its runs are deleted from disk. Download the CSV first if you need them.',
      confirm: 'Remove experiment'
    });
    if (confirmed) {
      await this.action.run('Removing the experiment', async () => {
        await firstValueFrom(this.rest.experimentRemove(id));
        await this.store.loadRuns();
      });
    }
  }

}
