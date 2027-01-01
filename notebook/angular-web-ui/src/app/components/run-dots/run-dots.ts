import {Component, computed, input, model} from '@angular/core';
import {dotOffsets, scale, SummaryRow} from '../../logic/experiment-summary';
import {formatDuration, TIME_UNITS} from '../../logic/format';

@Component({
  selector: 'app-run-dots',
  templateUrl: './run-dots.html',
  styleUrls: ['./chart-rows.scss', './run-dots.scss']
})
export class RunDots {

  readonly rows = input.required<SummaryRow[]>();
  readonly measure = input.required<string>();
  readonly time = input(false);
  readonly selected = model<string | null>(null);

  private readonly series = computed(() => this.rows().map(row => ({
    code: row.partitioning.code,
    name: row.partitioning.name,
    reference: row.reference,
    values: this.time() ? row.times : row.values,
    mean: this.time() ? row.time : row.mean
  })));
  readonly scale = computed(() => {
    const values = this.series().flatMap(row => row.values);
    return values.length ? scale(values, this.time() ? TIME_UNITS : undefined) : null;
  });
  readonly reference = computed(() => this.series().find(row => row.reference)?.mean ?? null);
  readonly lines = computed(() => {
    const {from, to} = this.scale()!;
    return this.series().map(row => {
      const offsets = dotOffsets(row.values, from, to);
      return {...row, dots: row.values.map((value, i) => ({value, y: 16 + offsets[i] * 3}))};
    });
  });

  write(value: number): string {
    return this.time() ? formatDuration(Math.round(value)) : value.toFixed(4);
  }

  place(value: number): string {
    const {from, to} = this.scale()!;
    return `${(value - from) / (to - from) * 100}%`;
  }

}
