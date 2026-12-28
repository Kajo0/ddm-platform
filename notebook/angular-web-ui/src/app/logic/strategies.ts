export interface StrategyParam {
  name: string;
  hint: string;
  value: string;
}

export interface Strategy {
  name: string;
  about: string;
  params: StrategyParam[];
  changesFeatures?: boolean;
}

export const STRATEGIES: Strategy[] = [
  {name: 'uniform', about: 'Every node gets a random, equal share of every label.', params: []},
  {
    name: 'separate-labels',
    about: 'Every label goes to one node. Needs at least as many nodes as labels.',
    params: []
  },
  {
    name: 'most-of-one-plus-some',
    about: 'Every node gets most of one label and a small part of others.',
    params: [
      {name: 'additionalClassesNumber', value: '2', hint: 'Labels to add to a node. 0 adds none, below 0 removes labels.'},
      {name: 'emptyWorkerFill', value: '8', hint: 'Labels to give to nodes left empty. 0 leaves them empty.'},
      {name: 'fillEmptyButPercent', value: '0.8', hint: 'Share kept by the original node. 0.8 moves 20% to empty nodes.'},
      {name: 'additionalClassesPercent', value: '0.05', hint: 'Share of data used for the added labels.'}
    ]
  },
  {
    name: 'unbalancedness',
    about: 'Some nodes get much less data than others.',
    params: [
      {name: 'proportional', value: '1', hint: '1 keeps the proportions of labels, 0 is random.'},
      {name: 'nodeThreshold', value: '1', hint: 'How many of the first nodes get more data.'},
      {name: 'unbalancedness', value: '0.1', hint: 'Small to large node size, above 0 and up to 0.5.'}
    ]
  },
  {
    name: 'covariate-shift',
    about: 'Nodes see different ranges of one attribute.',
    changesFeatures: true,
    params: [
      {name: 'attribute', value: '0', hint: 'Attribute number from 0, not counting the id and the label.'},
      {name: 'shift', value: '0.3', hint: 'Shift between splits, above 0 and up to 1/splits.'},
      {name: 'splits', value: '2', hint: 'Number of ranges. -1 gives every node its own range.'},
      {name: 'method', value: '0', hint: '0 to 2 split equally, 3 to 5 split randomly.'}
    ]
  },
  {
    name: 'concept-drift',
    about: 'One label has different attribute values on different nodes.',
    changesFeatures: true,
    params: [
      {name: 'drifts', value: '2', hint: 'Number of separate parts. -1 makes one for every node.'},
      {name: 'discreteRanges', value: '40', hint: 'Ranges for numeric attributes. -1 chooses them from the data.'},
      {name: 'label', value: '', hint: 'The label to drift.'}
    ]
  },
  {
    name: 'concept-shift',
    about: 'Similar samples of one label have different labels on different nodes.',
    changesFeatures: true,
    params: [
      {name: 'shifts', value: '1', hint: 'Must be lower than the number of nodes. -1 shifts on every node.'},
      {name: 'label', value: '', hint: 'The label to shift.'}
    ]
  }
];

export function encodeStrategyParams(values: Record<string, string>): string | null {
  return Object.entries(values)
    .filter(([, value]) => value !== '')
    .map(([name, value]) => `${name}=${value}`)
    .join(';') || null;
}
