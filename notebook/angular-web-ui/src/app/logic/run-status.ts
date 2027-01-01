import {ExecutionStatus} from '../model/execution-info';
import {ExperimentStatus} from '../model/experiment-info';

const STATUSES: Record<ExecutionStatus, { text: string; style: string }> = {
  INITIALIZING: {text: 'Starting', style: 'status-running'},
  STARTED: {text: 'Running', style: 'status-running'},
  FINISHED: {text: 'Finished', style: 'status-finished'},
  FAILED: {text: 'Failed', style: 'status-failed'},
  STOPPED: {text: 'Stopped', style: 'soft'}
};

export function runStatus(status: ExecutionStatus | ExperimentStatus) {
  return status === 'QUEUED' ? {text: 'Waiting', style: 'soft'} : STATUSES[status === 'RUNNING' ? 'STARTED' : status];
}
