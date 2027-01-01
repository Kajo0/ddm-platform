import {PartitioningChoice} from '../model/experiment-info';
import {DatasetFacts} from './described-params';
import {encodeStrategyParams} from './strategies';

export interface PartitioningRow {
  code: string;
  name: string;
  category: string;
  strategy: string;
  params: Record<string, string>;
  freeParams: string;
  distanceFunction: string | null;
  selected: boolean;
  note: string;
  own: boolean;
}

const SAMPLES: Record<string, { attribute: string; label: string }> = {
  'iris_numeric.data': {attribute: '0', label: '77'},
  '28_mnist_train.csv': {attribute: '0', label: '1'},
  '28_fashion-mnist_train.csv': {attribute: '20', label: '2'},
  'shuttle-train.csv': {attribute: '7', label: '1'},
  'adult-train_numeric.csv': {attribute: '2', label: '0'},
  'cure-t1-2000n-2D_plus50k.csv': {attribute: '0', label: '0'},
  'diamond9_plus50k.csv': {attribute: '0', label: '4'},
  'synthetic-kdd-like-7g-100k_over.csv': {attribute: '0', label: '0'},
  'synthetic-kdd-like-12g-100k.csv': {attribute: '0', label: '11'}
};

export const REFERENCE = 'uniform';
export const DENSE_AND_OUTLIERS = 'dense-and-outliers';
export const DENSE_AND_OUTLIERS_JAR = 'dense-and-outliers-strategy.jar';

const CATEGORIES: Record<string, string> = {
  [REFERENCE]: 'IID',
  [DENSE_AND_OUTLIERS]: 'Covariate shift',
  'covariate-shift': 'Covariate shift',
  'most-of-one-plus-some': 'Prior probability shift',
  'separate-labels': 'Prior probability shift',
  'concept-drift': 'Concept drift',
  'concept-shift': 'Concept shift',
  unbalancedness: 'Unbalancedness'
};

export function categoryOf(strategy: string): string {
  return CATEGORIES[strategy] ?? 'Other';
}

export function sampleChoice(dataset: string): { attribute: string; label: string } | null {
  return SAMPLES[dataset] ?? null;
}

export function presetRows({labels, attributes}: DatasetFacts, dataset: string): PartitioningRow[] {
  const sample = sampleChoice(dataset);
  const attribute = sample && Number(sample.attribute) < (attributes ?? 0) ? sample.attribute : '0';
  const label = sample && labels?.includes(sample.label) ? sample.label : labels?.[0] ?? '';
  const count = labels?.length ?? 0;
  const missing = Math.min(count - 1, 3);

  const row = (code: string, name: string, strategy: string, params: Record<string, string>, needsLabels = true): PartitioningRow => ({
    code, name, category: categoryOf(strategy), strategy, params, freeParams: '', distanceFunction: null, own: false,
    selected: !needsLabels || count > 0,
    note: needsLabels && !count ? 'Needs a dataset with a label column and at most 100 labels.' : ''
  });
  const mostOf = (code: string, name: string, add: number, emptyAdd: number, majority: string, additional: string) =>
    row(code, name, 'most-of-one-plus-some', {
      additionalClassesNumber: String(add), emptyWorkerFill: String(emptyAdd),
      fillEmptyButPercent: majority, additionalClassesPercent: additional
    });

  const rows = [
    row('iid-u', 'Uniform', REFERENCE, {}, false),
    {
      ...row('cs-dao', 'Dense and outliers', DENSE_AND_OUTLIERS, {densePercent: '0.7'}),
      distanceFunction: 'euclidean'
    },
    row('cs-dsad', 'Different attribute ranges', 'covariate-shift',
      {attribute, shift: '0.3', splits: '3', method: '0'}, false),
    mostOf('pps-s', 'Separated', 0, 1, '0.4', '0'),
    mostOf('pps-ab', 'All but one', -1, count - 1, '0.5', '0.1'),
    mostOf('pps-ms', 'Missing some', -missing, count - missing, '0.6', '0.1'),
    mostOf('pps-mps', 'Most plus some', Math.min(count - 2, 2), Math.max(1, count - 2), '0.8', '0.05'),
    mostOf('pps-mpa', 'Most plus all', count, 0, '0.6', '0.05'),
    row('cd-sba', 'Split by attribute', 'concept-drift', {drifts: '3', discreteRanges: '40', label}),
    row('cs-cl', 'Artificial label', 'concept-shift', {shifts: '2', label}),
    row('u-ul', 'Unbalanced labels', 'unbalancedness',
      {unbalancedness: '0.1', nodeThreshold: '2', proportional: '0'})
  ];
  return rows.map(item => {
    if (item.code === 'pps-mps' && count === 2) {
      return {...item, selected: false, note: 'With 2 labels this is the same as pps-s.'};
    }
    return item.code === 'pps-ms' && count === 3 ? {...item, note: 'With 3 labels this is the same as pps-s.'} : item;
  });
}

export function copiedRows(used: PartitioningChoice[], presets: PartitioningRow[]): PartitioningRow[] {
  const copy = (choice: PartitioningChoice, base?: PartitioningRow): PartitioningRow => {
    const pairs = (choice.strategyParams ?? '').split(';').filter(pair => pair).map(pair => pair.split('='));
    const named = pairs.every(pair => pair.length === 2);
    return {
      category: '', note: '', own: true, ...base,
      code: choice.code, name: choice.name, strategy: choice.strategy,
      params: named ? Object.fromEntries(pairs) : {},
      freeParams: named ? '' : choice.strategyParams!,
      distanceFunction: choice.distanceFunction ?? null,
      selected: true
    };
  };
  return [
    ...presets.map(preset => {
      const choice = used.find(({code}) => code === preset.code);
      return choice ? copy(choice, preset) : {...preset, selected: false};
    }),
    ...used.filter(({code}) => !presets.some(preset => preset.code === code)).map(choice => copy(choice))
  ];
}

export function toChoice(row: PartitioningRow): PartitioningChoice {
  return {
    code: row.code, name: row.name, strategy: row.strategy,
    strategyParams: encodeStrategyParams(row.params) ?? (row.freeParams || null),
    distanceFunction: row.distanceFunction
  };
}
