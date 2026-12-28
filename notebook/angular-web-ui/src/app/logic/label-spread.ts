import {LabelCounts} from '../model/instance-info';

export interface LabelSpread {
  labels: string[];
  nodes: { name: string; counts: number[]; total: number }[];
  maxTotal: number;
  maxCount: number;
}

export function labelSpread(counts: LabelCounts): LabelSpread {
  const labels = [...new Set(Object.values(counts).flatMap(node => Object.keys(node)))]
    .sort((a, b) => a.localeCompare(b, 'en', {numeric: true}));
  const nodes = Object.values(counts).map((node, i) => {
    const values = labels.map(label => node[label] ?? 0);
    return {name: `Node ${i + 1}`, counts: values, total: values.reduce((sum, value) => sum + value, 0)};
  });
  return {
    labels,
    nodes,
    maxTotal: Math.max(0, ...nodes.map(node => node.total)),
    maxCount: Math.max(0, ...nodes.flatMap(node => node.counts))
  };
}
