import {ExecutionStats, Metrics} from '../model/execution-info';

const METRIC_NAMES: Record<string, string> = {
  ARI: 'ARI', AMI: 'AMI', accuracy: 'Accuracy', precision: 'Precision', recall: 'Recall', 'f-measure': 'F-measure'
};

export function metricName(metric: string): string {
  return METRIC_NAMES[metric] ?? metric;
}

export function metricsFor(algorithmType: string): string[] {
  return algorithmType === 'clustering' ? ['ARI', 'AMI'] : ['accuracy', 'precision', 'recall', 'f-measure'];
}

export function quality(metrics?: Metrics): { name: string; value: number } | null {
  const main = ['ARI', 'accuracy'].find(metric => typeof metrics?.[metric] === 'number');
  return main ? {name: metricName(main), value: metrics![main]} : null;
}

function nodeName(node: string, names: NodeNames): string {
  const address = node.split('/').pop()!;
  return names[address] ?? address;
}

function sortedNodes(nodes: string[], names: NodeNames): string[] {
  return [...new Set(nodes)]
    .sort((a, b) => nodeName(a, names).localeCompare(nodeName(b, names), 'en', {numeric: true}));
}

export type NodeNames = Record<string, string>;

export function stageTimes(stats: ExecutionStats, names: NodeNames = {}) {
  const locals = stats.time.localsProcessings ?? [];
  const globals = stats.time.globalProcessings ?? [];
  const keys = sortedNodes(locals.flatMap(stage => Object.keys(stage.map)), names);
  const stages = Array.from({length: Math.max(locals.length, globals.length)}, (_, i) => {
    const local = keys.map(key => locals[i]?.map[key]?.processing ?? null);
    const known = local.filter(time => time !== null);
    return {local, slowest: known.length ? Math.max(...known) : null, global: globals[i] ?? null};
  });
  return {nodes: keys.map(key => nodeName(key, names)), stages};
}

export function stageBytes(stats: ExecutionStats, names: NodeNames = {}) {
  const locals = stats.transfer.localsBytes ?? [];
  const globals = stats.transfer.globalsBytes ?? [];
  const keys = sortedNodes(locals.flatMap(stage => Object.keys(stage)), names);
  const stages = Array.from({length: Math.max(locals.length, globals.length)}, (_, i) => ({
    local: keys.map(key => locals[i]?.[key] ?? null),
    global: globals[i] ?? null
  }));
  return {nodes: keys.map(key => nodeName(key, names)), stages};
}

export function bytesRatio(stats: ExecutionStats): number | null {
  const training = stats.data.trainingBytes;
  return training > 0 ? (stats.transfer.localBytes + stats.transfer.globalBytes) / training : null;
}
