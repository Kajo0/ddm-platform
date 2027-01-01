import {Component, computed, input, model} from '@angular/core';
import {axis, dotOffsets, SummaryRow} from '../../logic/experiment-summary';

@Component({
  selector: 'app-run-dots',
  templateUrl: './run-dots.html',
  styleUrl: './run-dots.scss'
})
export class RunDots {

  readonly rows = input.required<SummaryRow[]>();
  readonly measure = input.required<string>();
  readonly selected = model<string | null>(null);

  readonly axis = computed(() => {
    const values = this.rows().flatMap(row => row.values);
    return values.length ? axis(values) : null;
  });
  readonly reference = computed(() => this.rows().find(row => row.reference)?.mean ?? null);
  readonly lines = computed(() => {
    const {from, to} = this.axis()!;
    return this.rows().map(row => {
      const offsets = dotOffsets(row.values, from, to);
      return {row, code: row.partitioning.code, dots: row.values.map((value, i) => ({value, y: 16 + offsets[i] * 3}))};
    });
  });

  place(value: number): string {
    const {from, to} = this.axis()!;
    return `${(value - from) / (to - from) * 100}%`;
  }

}
