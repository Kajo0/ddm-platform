import {Component, computed, effect, inject, input, signal, untracked} from '@angular/core';
import {MatButton} from '@angular/material/button';
import {MatDialog} from '@angular/material/dialog';
import {MatTab, MatTabGroup} from '@angular/material/tabs';
import {firstValueFrom} from 'rxjs';
import {CONFIG} from '../../config';
import {errorText} from '../../logic/error-text';
import {formatBytes, formatDuration, formatShare} from '../../logic/format';
import {bytesRatio, metricName, metricsFor, stageBytes, stageTimes} from '../../logic/results';
import {runStatus} from '../../logic/run-status';
import {readableParams} from '../../logic/strategies';
import {Execution} from '../../model/execution-info';
import {InstanceDataScatter} from '../../model/instance-info';
import {ExperimentStore, isActive} from '../../services/experiment.store';
import {RestService} from '../../services/rest.service';
import {ActionNote} from '../action-note/action-note';
import {Action} from '../action/action';
import {confirm} from '../confirmation-dialog/confirmation-dialog';
import {LabelSpreadChart} from '../label-spread/label-spread';

const LOG_LINES = 1000;
const METRIC_ORDER = ['ARI', 'AMI', ...metricsFor('classification')];

@Component({
  selector: 'app-run-details',
  imports: [MatButton, MatTabGroup, MatTab, ActionNote, LabelSpreadChart],
  providers: [Action],
  templateUrl: './run-details.html',
  styleUrl: './run-details.scss'
})
export class RunDetails {

  readonly run = input.required<Execution>();

  readonly store = inject(ExperimentStore);
  readonly action = inject(Action);
  private readonly rest = inject(RestService);
  private readonly dialog = inject(MatDialog);
  private readonly address = inject(CONFIG).coordinatorUrl;

  readonly formatBytes = formatBytes;
  readonly formatDuration = formatDuration;
  readonly formatShare = formatShare;
  readonly readableParams = readableParams;

  readonly runId = computed(() => this.run().id);
  readonly status = computed(() => runStatus(this.run().status));
  readonly active = computed(() => isActive(this.run()));
  readonly algorithm = computed(() => this.store.algorithm(this.run().algorithmId));
  readonly algorithmName = computed(() => this.algorithm()?.algorithmName ?? this.run().algorithmId);
  readonly dataName = computed(() => this.store.dataset(this.run().trainDataId)?.originalName ?? this.run().trainDataId);
  readonly testDataName = computed(() => {
    const id = this.run().testDataId;
    return id ? this.store.dataset(id)?.originalName ?? id : null;
  });
  readonly partitioning = computed<InstanceDataScatter | null>(() => JSON.parse(this.run().trainPartitioning ?? 'null'));
  readonly changesFeatures = computed(() =>
    !!this.store.strategy(this.partitioning()?.strategyName ?? '')?.changesFeatures);
  readonly params = computed(() => Object.entries(JSON.parse(this.run().executionParams || '{}') as Record<string, string>)
    .sort(([a], [b]) => a.localeCompare(b)));

  readonly metrics = computed(() => Object.entries(this.store.metrics()[this.runId()] ?? {})
    .filter(([, value]) => typeof value === 'number')
    .sort(([a], [b]) => METRIC_ORDER.indexOf(a) - METRIC_ORDER.indexOf(b))
    .map(([name, value]) => ({name: metricName(name), value})));
  readonly metricsReady = computed(() => !!this.store.metrics()[this.runId()]);
  readonly amiMissing = computed(() => this.metrics().some(metric => metric.name === 'ARI')
    && !this.metrics().some(metric => metric.name === 'AMI'));
  readonly calculatingAmi = computed(() => !!this.store.calculatingAmi()[this.runId()]);
  readonly stats = computed(() => this.store.stats()[this.runId()] ?? null);
  private readonly nodeNames = computed(() => {
    const nodes = this.store.instances().find(instance => instance.id === this.run().instanceId)?.nodes ?? {};
    return Object.fromEntries(Object.keys(this.partitioning()?.labelCounts ?? {})
      .map((id, i) => [nodes[id]?.localhostIp, `Node ${i + 1}`]));
  });
  readonly times = computed(() => this.stats() ? stageTimes(this.stats()!, this.nodeNames()) : null);
  readonly bytes = computed(() => this.stats() ? stageBytes(this.stats()!, this.nodeNames()) : null);
  readonly ratio = computed(() => this.stats() ? bytesRatio(this.stats()!) : null);
  readonly resultError = computed(() => {
    const error = this.store.resultErrors()[this.runId()];
    return error ? errorText(error, this.address) : '';
  });

  readonly logs = signal<{ name: string; text: string }[]>([]);

  constructor() {
    effect(() => {
      this.runId();
      untracked(() => this.logs.set([]));
    });
  }

  async stop(): Promise<void> {
    const id = this.runId();
    const confirmed = await confirm(this.dialog, {
      title: `Stop ${this.algorithmName()}?`,
      text: 'The run ends without results. The instance and its data stay.',
      confirm: 'Stop run'
    });
    if (confirmed) {
      await this.action.run('Stopping the run', async () => {
        await firstValueFrom(this.rest.executionStop(id));
      });
    }
  }

  loadLogs(): Promise<void> {
    const {id, instanceId} = this.run();
    return this.action.run('Loading logs', async () => {
      const nodes = Object.values(this.store.instances().find(instance => instance.id === instanceId)?.nodes ?? {});
      if (!nodes.length) {
        throw new Error('The instance of this run no longer exists, so its nodes cannot be asked for logs.');
      }
      await firstValueFrom(this.rest.executionCollectLogs(id));
      const logs = await Promise.all(nodes.map(async node => ({
        name: `${node.type} ${node.localhostIp || node.address}`,
        text: await firstValueFrom(this.rest.executionFetchLogs(id, node.id, -LOG_LINES))
      })));
      if (id === this.runId()) {
        this.logs.set(logs);
      }
    });
  }

}
