import {Component, computed, ElementRef, input, model, viewChild} from '@angular/core';
import {MatButton} from '@angular/material/button';
import {formatBytes} from '../../logic/format';

@Component({
  selector: 'app-file-field',
  imports: [MatButton],
  template: `
    <input #input type="file" [accept]="accept()" [attr.aria-label]="label()" tabindex="-1" (change)="choose(input.files)">
    <button matButton="outlined" type="button" (click)="input.click()">{{ label() }}</button>
    <span class="soft">{{ about() }}</span>
    @if (tooLarge()) {
      <p role="alert">The file is larger than {{ maxMegabytes() }} MB, the limit of the platform.</p>
    }
  `,
  styles: `
    :host { display: flex; flex-wrap: wrap; align-items: center; gap: .25rem .75rem; min-width: 0; }
    input { display: none; }
    span { min-width: 0; overflow-wrap: anywhere; }
    p { width: 100%; color: var(--failed); }
  `
})
export class FileField {

  readonly label = input('Choose file');
  readonly accept = input('');
  readonly maxMegabytes = input(1000);
  readonly file = model<File | null>(null);

  readonly tooLarge = computed(() => (this.file()?.size ?? 0) > this.maxMegabytes() * 1024 * 1024);
  readonly about = computed(() => {
    const file = this.file();
    return file ? `${file.name}, ${formatBytes(file.size)}` : 'No file chosen';
  });

  private readonly element = viewChild.required<ElementRef<HTMLInputElement>>('input');

  choose(files: FileList | null): void {
    this.file.set(files?.[0] ?? null);
  }

  clear(): void {
    this.element().nativeElement.value = '';
    this.file.set(null);
  }

}
