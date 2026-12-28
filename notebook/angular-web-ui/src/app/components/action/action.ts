import {inject, Injectable, signal} from '@angular/core';
import {CONFIG} from '../../config';
import {errorText} from '../../logic/error-text';

@Injectable()
export class Action {

  private readonly config = inject(CONFIG);

  readonly busy = signal<string | null>(null);
  readonly failed = signal<string | null>(null);
  readonly error = signal('');
  readonly done = signal('');

  async run(name: string, action: () => Promise<string | void>): Promise<void> {
    if (this.busy()) {
      return;
    }
    this.busy.set(name);
    this.failed.set(null);
    this.done.set('');
    try {
      this.done.set(await action() || '');
    } catch (e) {
      this.failed.set(name);
      this.error.set(errorText(e, this.config.coordinatorUrl));
    } finally {
      this.busy.set(null);
    }
  }

}
