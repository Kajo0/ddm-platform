import {ParamInfo} from './param-info';

export interface AlgorithmConfig {
  [key: string]: AlgorithmInfo;
}

export interface AlgorithmInfo {
  id: string;
  originalName: string;
  packageName: string;
  pipeline: string;
  algorithmType: string;
  algorithmName: string;
  sizeInBytes: number;
  location: string;
  description: string;
  parameters: ParamInfo[] | null;
  onlyNumerical: boolean;
  onlyNominal: boolean;
  onlyNumericLabels?: boolean;
  onlySingleNode: boolean;
}
