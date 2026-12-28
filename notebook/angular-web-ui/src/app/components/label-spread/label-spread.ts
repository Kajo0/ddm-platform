import {Component, computed, input} from '@angular/core';
import {labelSpread} from '../../logic/label-spread';
import {LabelCounts} from '../../model/instance-info';

const COLOURS = 8;

@Component({
  selector: 'app-label-spread',
  templateUrl: './label-spread.html',
  styleUrl: './label-spread.scss'
})
export class LabelSpreadChart {

  readonly counts = input.required<LabelCounts>();

  readonly spread = computed(() => labelSpread(this.counts()));
  readonly asGrid = computed(() => this.spread().labels.length > COLOURS);

  colour(label: number): string {
    return `var(--label-${label + 1})`;
  }

  shade(count: number): string {
    return `color-mix(in oklab, var(--action) ${Math.round(count / this.spread().maxCount * 100)}%, var(--page))`;
  }

  dark(count: number): boolean {
    return count / this.spread().maxCount > .5;
  }

}
