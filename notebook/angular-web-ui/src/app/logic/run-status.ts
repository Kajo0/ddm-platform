import {ExecutionStatus} from '../model/execution-info';

const STATUSES: Record<ExecutionStatus, { text: string; style: string }> = {
  INITIALIZING: {text: 'Starting', style: 'status-running'},
  STARTED: {text: 'Running', style: 'status-running'},
  FINISHED: {text: 'Finished', style: 'status-finished'},
  FAILED: {text: 'Failed', style: 'status-failed'},
  STOPPED: {text: 'Stopped', style: 'soft'}
};

export function runStatus(status: ExecutionStatus | 'RUNNING') {
  return STATUSES[status === 'RUNNING' ? 'STARTED' : status];
}
