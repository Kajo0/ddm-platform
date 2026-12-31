import {ParamInfo} from './param-info';

export interface DataConfig {
  [key: string]: DataInfo;
}

export interface DistanceFunctionConfig {
  [key: string]: DistanceFunction;
}

export interface PartitionStrategyConfig {
  [key: string]: PartitionStrategy;
}

export interface DataInfo {
  id: string;
  originalName: string;
  type: string;
  sizeInBytes: number;
  numberOfSamples: number;
  separator: string;
  idIndex: number;
  labelIndex: number;
  attributesAmount: number;
  colTypes: string[];
  location: DataLocation;
}

export interface DataLocation {
  filesLocations: string[];
  sizesInBytes: number;
  numbersOfSamples: number;
}

export interface DistanceFunction {
  id: string;
  originalName: string;
  packageName: string;
  functionName: string;
  sizeInBytes: number;
  location: string;
}

export interface StrategyInfo {
  packageName: string;
  strategyName: string;
  description: string;
  parameters: ParamInfo[] | null;
  changesFeatures: boolean;
  usesDistanceFunction: boolean;
}

export interface PartitionStrategy extends StrategyInfo {
  id: string;
  originalName: string;
  sizeInBytes: number;
  location: string;
}

export type PreviewPart = 'head' | 'tail' | 'random';

export interface DatasetPreview {
  columns: { role: 'id' | 'label' | 'attribute'; attribute: number | null }[];
  rows: string[][];
  labelCounts: Record<string, number> | null;
  samples: number;
  attributesAmount: number;
}
