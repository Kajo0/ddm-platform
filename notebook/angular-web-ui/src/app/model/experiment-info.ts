import {Metrics} from './execution-info';
import {LabelCounts} from './instance-info';

export type ExperimentStatus = 'QUEUED' | 'RUNNING' | 'FINISHED' | 'STOPPED' | 'FAILED';

export interface PartitioningChoice {
  code: string;
  name: string;
  strategy: string;
  strategyParams?: string | null;
  distanceFunction?: string | null;
}

export interface ExperimentRun {
  executionId?: string | null;
  seed?: string | null;
  status: 'STARTED' | 'FINISHED' | 'FAILED' | 'STOPPED';
  message?: string | null;
  started: string;
  stopped?: string | null;
  metrics?: Metrics | null;
  processingTime?: number | null;
  trainingTime?: number | null;
  localBytes?: number | null;
  globalBytes?: number | null;
  trainingBytes?: number | null;
}

export interface ExperimentPartitioning extends PartitioningChoice {
  message?: string | null;
  labelCounts?: LabelCounts | null;
  runs: ExperimentRun[];
}

interface ExperimentSetup {
  instanceId: string;
  algorithmId: string;
  trainDataId: string;
  testDataId?: string | null;
  params: Record<string, string>;
  runs: number;
  seed?: number | null;
}

export interface ExperimentRequest extends ExperimentSetup {
  partitionings: PartitioningChoice[];
}

export interface RecordedNode {
  type: string;
  cpu?: number | null;
  memoryInGb?: number | null;
  diskInGb?: number | null;
  image?: string | null;
  java?: string | null;
}

export interface RecordedFile {
  kind: 'DATA' | 'ALGORITHM' | 'STRATEGY' | 'DISTANCE_FUNCTION';
  id: string;
  name: string;
  sizeInBytes: number;
  sha256?: string | null;
  data?: { numberOfSamples: number; attributesAmount: number } | null;
}

export interface ExperimentSetupInfo {
  instance: {
    type: string;
    nodes: RecordedNode[];
    host?: {
      cores?: number | null;
      memoryInBytes?: number | null;
      processor?: string | null;
      system?: string | null;
      docker?: string | null;
    } | null;
  };
  platformVersion?: string | null;
  coordinatorJava?: string | null;
  files: RecordedFile[];
}

export interface Experiment extends ExperimentSetup {
  id: string;
  status: ExperimentStatus;
  message?: string | null;
  started: string;
  stopped?: string | null;
  workers: number;
  setup?: ExperimentSetupInfo | null;
  algorithmName: string;
  algorithmType: string;
  trainDataName: string;
  testDataName?: string | null;
  partitionings: ExperimentPartitioning[];
}
