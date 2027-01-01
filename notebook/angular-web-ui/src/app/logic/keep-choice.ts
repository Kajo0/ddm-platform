import {linkedSignal} from '@angular/core';

export function keepChoice(ids: () => string[]) {
  return linkedSignal<string[], string | null>({
    source: ids,
    computation: (available, previous) =>
      previous?.value && available.includes(previous.value) ? previous.value : available[0] ?? null
  });
}
