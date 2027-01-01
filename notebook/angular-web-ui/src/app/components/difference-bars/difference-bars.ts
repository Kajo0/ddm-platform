import {Component, computed, input, model} from '@angular/core';
import {difference, scale, Subject, SummaryRow} from '../../logic/experiment-summary';

@Component({
  selector: 'app-difference-bars',
  templateUrl: './difference-bars.html',
  styleUrls: ['../run-dots/chart-rows.scss', './difference-bars.scss']
})
export class DifferenceBars {

  readonly rows = input.required<SummaryRow[]>();
  readonly subject = input.required<Subject>();
  readonly measure = input.required<string>();
  readonly selected = model<string | null>(null);

  readonly unit = computed(() => this.subject() === 'quality' ? ' pp' : '%');
  readonly lines = computed(() => this.rows().map(row => ({
    code: row.partitioning.code,
    name: row.partitioning.name,
    found: difference(row, this.subject()),
    missing: row.reference ? 'reference' : row.partitioning.message ? 'not created' : row.finished ? 'n/a' : ''
  })));
  private readonly values = computed(() => this.lines().flatMap(({found}) => found ? [found.value] : []));
  readonly message = computed(() => {
    if (!this.values().length) {
      return 'Nothing to compare yet. This needs a finished run on uniform data and on another partitioning.';
    }
    return this.lines().every(({found}) => !found || /^0/.test(found.amount))
      ? `${this.measure()}: no partitioning differs from uniform data.` : '';
  });
  readonly limits = computed(() => {
    const sign = this.subject() === 'quality' ? -1 : 1;
    return this.subject() === 'models' ? [] : [-2, 2, 5, 10].map(limit => limit * sign);
  });
  readonly scale = computed(() => scale([0, ...this.subject() === 'models' ? [] : [-2, 2], ...this.values()]));
  readonly visibleLimits = computed(() => this.limits().filter(limit => limit > this.scale().from && limit < this.scale().to));

  place(value: number): string {
    return `${this.part(value - this.scale().from)}%`;
  }

  width(value: number): string {
    return `${this.part(Math.abs(value))}%`;
  }

  private part(value: number): number {
    return value / (this.scale().to - this.scale().from) * 100;
  }

}
