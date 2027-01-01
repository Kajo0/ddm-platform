import {Component, computed, input, model} from '@angular/core';
import {scale, SummaryRow} from '../../logic/experiment-summary';
import {BYTE_UNITS, formatBytes, formatShare} from '../../logic/format';

@Component({
  selector: 'app-model-bars',
  templateUrl: './model-bars.html',
  styleUrls: ['../run-dots/chart-rows.scss', './model-bars.scss']
})
export class ModelBars {

  readonly rows = input.required<SummaryRow[]>();
  readonly selected = model<string | null>(null);

  readonly scale = computed(() => {
    const values = this.rows().flatMap(({bytes}) => bytes === null ? [] : [bytes]);
    return values.length ? scale([0, ...values], BYTE_UNITS) : null;
  });
  readonly lines = computed(() => this.rows().map(({partitioning, bytes, localBytes, globalBytes, share}) => ({
    code: partitioning.code,
    name: partitioning.name,
    local: localBytes,
    global: globalBytes,
    text: bytes === null ? '' : this.write(bytes) + (share === null ? '' : `, ${formatShare(share)}`)
  })));

  write(bytes: number): string {
    return formatBytes(Math.round(bytes));
  }

  place(value: number): string {
    return `${value / this.scale()!.to * 100}%`;
  }

}
