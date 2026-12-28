export type ExecutionStatus = 'INITIALIZING' | 'STARTED' | 'STOPPED' | 'FAILED' | 'FINISHED';

export interface ExecutionInfo {
  [key: string]: Execution;
}

export interface Execution {
  id: string;
  instanceId: string;
  algorithmId: string;
  trainDataId: string;
  testDataId?: string | null;
  distanceFunctionId?: string | null;
  distanceFunctionName?: string | null;
  status: ExecutionStatus;
  executionParams?: string | null;
  trainPartitioning?: string | null;
  started: string;
  updated?: string | null;
  stopped?: string | null;
  message?: string | null;
}

export type Metrics = Record<string, number>;

export interface ExecutionStats {
  time: {
    ddmTotalProcessing: number;
    ddmTotalTrainingProcessing: number;
    ddmTotalValidationProcessing: number;
    localsProcessings: { map: Record<string, NodeTime> }[];
    globalProcessings: number[];
    localsExecutions: Record<string, NodeTime>;
  };
  transfer: {
    localsBytes: Record<string, number>[];
    globalsBytes: number[];
    localBytes: number;
    globalBytes: number;
  };
  data: {
    trainingBytes: number;
  };
}

export interface NodeTime {
  processing: number;
  loading: number;
}
