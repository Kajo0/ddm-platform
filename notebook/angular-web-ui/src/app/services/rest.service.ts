import {HttpClient} from '@angular/common/http';
import {inject, Injectable} from '@angular/core';
import {Observable} from 'rxjs';
import {CONFIG} from '../config';
import {AlgorithmConfig} from '../model/algorithm-info';
import {
  DataConfig, DatasetPreview, DistanceFunctionConfig, PartitionStrategyConfig, PreviewPart, StrategyInfo
} from '../model/data-info';
import {Execution, ExecutionInfo, ExecutionStats, Metrics} from '../model/execution-info';
import {Experiment, ExperimentRequest} from '../model/experiment-info';
import {InstanceConfig} from '../model/instance-info';

export interface DataUpload {
  separator: string;
  labelIndex: number;
  idIndex?: number | null;
  deductType: boolean;
  vectorizeStrings: boolean;
  extractTrainPercentage?: number | null;
  expandAmount?: number | null;
  seed?: number | null;
}

export interface Partitioning {
  strategy: string;
  strategyParams?: string | null;
  distanceFunction?: string | null;
  seed?: number | null;
}

export type DataRole = 'train' | 'test';

@Injectable({providedIn: 'root'})
export class RestService {

  private readonly http = inject(HttpClient);
  private readonly baseUrl = `${inject(CONFIG).coordinatorUrl}/coordinator/command`;

  instanceLoadInfo(): Observable<InstanceConfig> {
    return this.http.get<InstanceConfig>(`${this.baseUrl}/instance/info`);
  }

  instanceCreateSetup(workers: number, cpu: number, disk: number, masterMemory: number, workerMemory: number): Observable<string> {
    return this.http.post(`${this.baseUrl}/instance/create/${workers}`, null, {
      responseType: 'text',
      params: {
        cpu: cpu,
        disk: disk,
        masterMemory: masterMemory,
        workerMemory: workerMemory
      }
    });
  }

  instanceStatus(id: string): Observable<string> {
    return this.http.get(`${this.baseUrl}/instance/status/${id}`, {responseType: 'text'});
  }

  instanceConfigUpdate(id: string): Observable<string> {
    return this.http.get(`${this.baseUrl}/instance/config/${id}/update`, {responseType: 'text'});
  }

  instanceDestroyAll(): Observable<string> {
    return this.http.get(`${this.baseUrl}/instance/destroy/all`, {responseType: 'text'});
  }

  instanceDestroy(id: string): Observable<string> {
    return this.http.get(`${this.baseUrl}/instance/destroy/${id}`, {responseType: 'text'});
  }

  algorithmLoadInfo(): Observable<AlgorithmConfig> {
    return this.http.get<AlgorithmConfig>(`${this.baseUrl}/algorithm/info`);
  }

  algorithmUpload(file: File): Observable<string> {
    const formData = new FormData();
    formData.append('file', file, file.name);
    return this.http.post(`${this.baseUrl}/algorithm/load`, formData, {responseType: 'text'});
  }

  algorithmBroadcast(instanceId: string, algorithmId: string): Observable<string> {
    return this.http.get(`${this.baseUrl}/algorithm/broadcast/instance/${instanceId}/${algorithmId}`, {responseType: 'text'});
  }

  dataLoadInfo(): Observable<DataConfig> {
    return this.http.get<DataConfig>(`${this.baseUrl}/data/info`);
  }

  dataUpload(file: File, options: DataUpload): Observable<string> {
    const body = this.form(options);
    body.append('dataFile', file, file.name);
    return this.http.post(`${this.baseUrl}/data/load/file`, body, {responseType: 'text'});
  }

  dataLoadUri(dataUri: string, options: DataUpload): Observable<string> {
    return this.http.put(`${this.baseUrl}/data/load/uri`, null, {
      params: {dataUri, ...this.present(options)},
      responseType: 'text'
    });
  }

  dataPartition(dataId: string, options: Partitioning & { partitions: number }): Observable<string[]> {
    return this.http.post<string[]>(`${this.baseUrl}/data/partitioning/${dataId}`, this.form(options));
  }

  dataDistanceFunctionsLoadInfo(): Observable<DistanceFunctionConfig> {
    return this.http.get<DistanceFunctionConfig>(`${this.baseUrl}/data/info/distance-functions`);
  }

  dataDistanceFunctionBroadcast(instanceId: string, distanceFunctionId: string): Observable<string> {
    return this.http.get(`${this.baseUrl}/data/distance-function/broadcast/${instanceId}/${distanceFunctionId}`, {responseType: 'text'});
  }

  dataDistanceFunctionUpload(file: File): Observable<string> {
    const formData = new FormData();
    formData.append('distanceFunctionFile', file, file.name);
    return this.http.post(`${this.baseUrl}/data/distance-function/load/file`, formData, {responseType: 'text'});
  }

  dataPartitioningStrategiesLoadInfo(): Observable<PartitionStrategyConfig> {
    return this.http.get<PartitionStrategyConfig>(`${this.baseUrl}/data/info/partitioning-strategies`);
  }

  dataBuiltInStrategiesLoadInfo(): Observable<StrategyInfo[]> {
    return this.http.get<StrategyInfo[]>(`${this.baseUrl}/data/info/partitioning-strategies/built-in`);
  }

  dataPreview(dataId: string, part: PreviewPart, rows: number): Observable<DatasetPreview> {
    return this.http.get<DatasetPreview>(`${this.baseUrl}/data/${dataId}/preview`, {params: {part, rows}});
  }

  dataScatter(instanceId: string, dataId: string, options: Partitioning & { typeCode: DataRole }): Observable<string> {
    return this.http.post(`${this.baseUrl}/data/scatter/${instanceId}/${dataId}`, this.form(options), {responseType: 'text'});
  }

  dataPartitionStrategyUpload(file: File): Observable<string> {
    const formData = new FormData();
    formData.append('partitioningStrategyFile', file, file.name);
    return this.http.post(`${this.baseUrl}/data/partitioning-strategy/load/file`, formData, {responseType: 'text'});
  }

  executionLoadInfo(): Observable<ExecutionInfo> {
    return this.http.get<ExecutionInfo>(`${this.baseUrl}/execution/info`);
  }

  executionCollectLogs(executionId: string): Observable<string> {
    return this.http.get(`${this.baseUrl}/execution/logs/collect/${executionId}`, {responseType: 'text'});
  }

  executionFetchLogs(executionId: string, nodeId: string, count: number): Observable<string> {
    return this.http.get(`${this.baseUrl}/execution/logs/fetch/${executionId}/${nodeId}/${count}`, {responseType: 'text'});
  }

  executionCollectResults(executionId: string): Observable<string> {
    return this.http.get(`${this.baseUrl}/execution/results/collect/${executionId}`, {responseType: 'text'});
  }

  executionStatus(executionId: string): Observable<Execution> {
    return this.http.get<Execution>(`${this.baseUrl}/execution/status/${executionId}`);
  }

  executionStart(instanceId: string, algorithmId: string, trainDataId: string, params: string, testDataId?: string): Observable<string> {
    const formData = new FormData();
    formData.append('executionParams', params);
    if (testDataId) {
      formData.append('testDataId', testDataId);
    }

    return this.http.post(`${this.baseUrl}/execution/start/${instanceId}/${algorithmId}/${trainDataId}`, formData, {responseType: 'text'});
  }

  executionStop(executionId: string): Observable<string> {
    return this.http.get(`${this.baseUrl}/execution/stop/${executionId}`, {responseType: 'text'});
  }

  experimentLoadInfo(): Observable<Experiment[]> {
    return this.http.get<Experiment[]>(`${this.baseUrl}/experiment/info`);
  }

  experimentGet(id: string): Observable<Experiment> {
    return this.http.get<Experiment>(`${this.baseUrl}/experiment/${id}`);
  }

  experimentStart(experiment: ExperimentRequest): Observable<string> {
    return this.http.post(`${this.baseUrl}/experiment/start`, experiment, {responseType: 'text'});
  }

  experimentStop(id: string): Observable<string> {
    return this.http.get(`${this.baseUrl}/experiment/stop/${id}`, {responseType: 'text'});
  }

  experimentRecreate(id: string): Observable<string> {
    return this.http.post(`${this.baseUrl}/experiment/${id}/recreate`, null, {responseType: 'text'});
  }

  experimentRemove(id: string): Observable<string> {
    return this.http.get(`${this.baseUrl}/experiment/remove/${id}`, {responseType: 'text'});
  }

  experimentCsvUrl(id: string): string {
    return `${this.baseUrl}/experiment/${id}/csv`;
  }

  resultsValidate(executionId: string, metrics: string[]): Observable<Metrics> {
    return this.http.post<Metrics>(`${this.baseUrl}/results/validate/${executionId}`, this.form({metrics: metrics.join(',')}));
  }

  resultsSaved(executionId: string): Observable<Metrics> {
    return this.http.get<Metrics>(`${this.baseUrl}/results/metrics/${executionId}`);
  }

  resultsStats(executionId: string): Observable<ExecutionStats> {
    return this.http.get<ExecutionStats>(`${this.baseUrl}/results/stats/${executionId}`);
  }

  private form(values: object): FormData {
    const body = new FormData();
    Object.entries(this.present(values)).forEach(([name, value]) => body.append(name, value));
    return body;
  }

  private present(values: object): Record<string, string> {
    return Object.fromEntries(Object.entries(values)
      .filter(([, value]) => value !== null && value !== undefined && value !== '')
      .map(([name, value]) => [name, String(value)]));
  }

}
