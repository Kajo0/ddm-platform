import {Component, computed, inject, input, resource, signal} from '@angular/core';
import {FormsModule} from '@angular/forms';
import {MatButton} from '@angular/material/button';
import {firstValueFrom} from 'rxjs';
import {CONFIG} from '../../config';
import {errorText} from '../../logic/error-text';
import {DataInfo, PreviewPart} from '../../model/data-info';
import {RestService} from '../../services/rest.service';

const ROWS = 10;

@Component({
  selector: 'app-data-preview',
  imports: [FormsModule, MatButton],
  templateUrl: './data-preview.html',
  styleUrl: './data-preview.scss'
})
export class DataPreview {

  readonly data = input.required<DataInfo>();

  private readonly rest = inject(RestService);
  private readonly address = inject(CONFIG).coordinatorUrl;

  readonly open = signal(false);
  readonly part = signal<PreviewPart>('head');
  readonly preview = resource({
    params: () => this.open() ? {data: this.data(), part: this.part()} : undefined,
    loader: ({params}) => firstValueFrom(this.rest.dataPreview(params.data.id, params.part, ROWS))
  });
  readonly shown = computed(() => this.preview.hasValue() ? this.preview.value() : null);
  readonly error = computed(() => this.preview.error() ? errorText(this.preview.error(), this.address) : '');
  readonly attributes = computed(() => this.shown()?.columns.filter(column => column.role === 'attribute').length ?? 0);
  readonly labels = computed(() => Object.entries(this.shown()?.labelCounts ?? {})
    .sort(([a], [b]) => a.localeCompare(b, 'en', {numeric: true}))
    .map(([label, count]) => `${label} (${count})`)
    .join(', '));

  again(): void {
    this.preview.reload();
  }

}
