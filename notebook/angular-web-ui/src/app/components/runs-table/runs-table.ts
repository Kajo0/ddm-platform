import {DatePipe} from '@angular/common';
import {Component, computed, inject} from '@angular/core';
import {formatBytes, formatDuration} from '../../logic/format';
import {quality} from '../../logic/results';
import {runStatus} from '../../logic/run-status';
import {InstanceDataScatter} from '../../model/instance-info';
import {ExperimentStore} from '../../services/experiment.store';

@Component({
  selector: 'app-runs-table',
  imports: [DatePipe],
  templateUrl: './runs-table.html',
  styleUrl: './runs-table.scss'
})
export class RunsTable {

  readonly store = inject(ExperimentStore);

  readonly rows = computed(() => this.store.runs().map(run => {
    const stats = this.store.stats()[run.id];
    const partitioning: InstanceDataScatter | null = JSON.parse(run.trainPartitioning ?? 'null');
    return {
      run,
      status: runStatus(run.status),
      algorithm: this.store.algorithm(run.algorithmId)?.algorithmName ?? run.algorithmId,
      data: this.store.dataset(run.trainDataId)?.originalName ?? run.trainDataId,
      strategy: partitioning?.strategyName ?? '',
      quality: quality(this.store.metrics()[run.id]),
      time: stats ? formatDuration(stats.time.ddmTotalProcessing) : '',
      bytes: stats ? formatBytes(stats.transfer.localBytes + stats.transfer.globalBytes) : ''
    };
  }));

}
