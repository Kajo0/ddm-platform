export type Section = 'instance' | 'data' | 'algorithm' | 'run' | 'experiments' | 'results';

export type Done = Record<'instance' | 'data' | 'algorithm', boolean>;

export function firstUnfinished(done: Done): Section {
  return (['instance', 'data', 'algorithm'] as const).find(step => !done[step]) ?? 'run';
}
