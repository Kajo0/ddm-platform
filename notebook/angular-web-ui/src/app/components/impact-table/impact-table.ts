import {Component, computed, input} from '@angular/core';
import {Impact, ImpactGroup, impactTable} from '../../logic/experiment-summary';
import {metricName, metricsFor} from '../../logic/results';
import {Experiment} from '../../model/experiment-info';

@Component({
  selector: 'app-impact-table',
  templateUrl: './impact-table.html',
  styleUrls: ['../runs-table/runs-table.scss', './impact-table.scss']
})
export class ImpactTable {

  readonly experiment = input.required<Experiment>();
  readonly measure = input.required<string>();

  readonly metricName = metricName;
  readonly short: Record<Impact, string> = {positive: 'better', none: 'none', low: 'low', medium: 'medium', high: 'high'};
  readonly levels: { impact: Impact; text: string }[] = [
    {impact: 'positive', text: 'better'}, {impact: 'none', text: 'none, up to 2'}, {impact: 'low', text: 'low, below 5'},
    {impact: 'medium', text: 'medium, below 10'}, {impact: 'high', text: 'high, 10 or more'}
  ];
  readonly measures = computed(() => metricsFor(this.experiment().algorithmType));
  readonly groups = computed(() => impactTable(this.experiment(), this.measures(), this.measure()));
  readonly compared = computed(() => this.groups().some(({quality, time}) => quality || time));

  missing(group: ImpactGroup): string {
    return group.rows.some(({cells}) => cells.some(({text}) => text === 'n/a')) ? 'n/a' : '';
  }

}
