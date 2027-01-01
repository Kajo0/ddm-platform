import {Metrics} from './execution-info';
import {LabelCounts} from './instance-info';

export type ExperimentStatus = 'RUNNING' | 'FINISHED' | 'STOPPED' | 'FAILED';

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

export interface Experiment extends ExperimentSetup {
  id: string;
  status: ExperimentStatus;
  message?: string | null;
  started: string;
  stopped?: string | null;
  workers: number;
  algorithmName: string;
  algorithmType: string;
  trainDataName: string;
  testDataName?: string | null;
  partitionings: ExperimentPartitioning[];
}
