import {Param} from './params';

const KMEANS_INIT = {init_kmeans_method: 'k-means++'};
const KMEANS = {groups: '', iterations: '20', ...KMEANS_INIT, seed: ''};

const STARTING_PARAMS: Record<string, Record<string, string>> = {
  'dkmeans': KMEANS,
  'aoptkm': {groups: '', iterations: '20', epsilon: '0.002', ...KMEANS_INIT, seed: ''},
  'k-means-weka': {groups: '', iterations: '20', preCalcCentroids: 'true', ...KMEANS_INIT, seed: ''},
  'lct': {groups: '', iterations: '20', ...KMEANS_INIT, b: '2', seed: ''},
  'dbirch': {groups: '', g_groups: '', branching_factor: '50', threshold: '0.01', g_threshold: '0.01'},
  'naive-bayes': {},
  'random-classifier': {},
  'svm-weka': {kernel: 'rbf', seed: ''},
  'svm-2lvl': {
    kernel: 'rbf', groups: '', knn_k: '3', local_method_name: 'only_with_svs',
    first_level_classification_result: 'true', use_local_classifier: 'false', ...KMEANS_INIT, seed: ''
  },
  'dmeb': {kernel: 'rbf', meb_clusters: '-1', ...KMEANS_INIT, seed: ''},
  'dmeb-2': {kernel: 'rbf', meb_clusters: '-1', knn_k: '3', use_local_classifier: 'false', ...KMEANS_INIT, seed: ''}
};

export function startingParams(jarName: string, type: string, groups: number, seed: number): Param[] {
  const params = STARTING_PARAMS[jarName.replace(/\.jar$/, '')]
    ?? (type === 'clustering' ? {groups: '', iterations: '20', seed: ''} : {seed: ''});
  const computed: Record<string, string> = {groups: String(groups), g_groups: String(groups), seed: String(seed)};
  return Object.entries(params).map(([name, value]) => ({name, value: computed[name] ?? value}));
}
