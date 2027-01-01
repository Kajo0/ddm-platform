import {computed, inject, Injectable, OnDestroy, signal, WritableSignal} from '@angular/core';
import {HttpErrorResponse} from '@angular/common/http';
import {firstValueFrom, Observable} from 'rxjs';
import {metricsFor} from '../logic/results';
import {firstUnfinished, Section} from '../logic/steps';
import {AlgorithmConfig} from '../model/algorithm-info';
import {DataConfig, DistanceFunctionConfig, PartitionStrategyConfig, StrategyInfo} from '../model/data-info';
import {Execution, ExecutionInfo, ExecutionStats, Metrics} from '../model/execution-info';
import {Health, InstanceConfig} from '../model/instance-info';
import {RestService} from './rest.service';

const CHECK_INTERVAL = 2000;
const START_LIMIT = 60_000;

@Injectable({providedIn: 'root'})
export class ExperimentStore implements OnDestroy {

  private readonly rest = inject(RestService);

  private readonly instanceConfig = signal<InstanceConfig>({});
  private readonly algorithmConfig = signal<AlgorithmConfig>({});
  private readonly dataConfig = signal<DataConfig>({});
  private readonly distanceFunctionConfig = signal<DistanceFunctionConfig>({});
  private readonly strategyConfig = signal<PartitionStrategyConfig>({});
  readonly builtInStrategies = signal<StrategyInfo[]>([]);
  private readonly runConfig = signal<ExecutionInfo>({});

  readonly connected = signal<boolean | null>(null);
  readonly health = signal<Record<string, Health>>({});
  readonly metrics = signal<Record<string, Metrics>>({});
  readonly stats = signal<Record<string, ExecutionStats>>({});
  readonly resultErrors = signal<Record<string, unknown>>({});
  readonly labels = signal<Record<string, string[] | null>>({});
  readonly calculatingAmi = signal<Record<string, boolean>>({});
  readonly section = signal<Section>('instance');
  readonly selectedInstanceId = signal<string | null>(null);
  readonly selectedRunId = signal<string | null>(null);

  readonly instances = computed(() => Object.values(this.instanceConfig()));
  readonly algorithms = computed(() => Object.values(this.algorithmConfig()));
  readonly data = computed(() => Object.values(this.dataConfig()));
  readonly distanceFunctions = computed(() => Object.values(this.distanceFunctionConfig()));
  readonly strategies = computed(() => Object.values(this.strategyConfig()));
  readonly runs = computed(() => Object.values(this.runConfig()).sort((a, b) => b.started.localeCompare(a.started)));

  readonly instance = computed(() => this.instanceConfig()[this.selectedInstanceId() ?? ''] ?? null);
  readonly run = computed(() => this.runConfig()[this.selectedRunId() ?? ''] ?? null);
  readonly ready = computed(() => this.health()[this.selectedInstanceId() ?? ''] === 'ready');

  readonly sentAlgorithms = computed(() => this.algorithms()
    .filter(algorithm => this.instance()?.info.algorithmScatter.includes(algorithm.id)));
  readonly done = computed(() => ({
    instance: !!this.instance(),
    data: Object.keys(this.instance()?.info.dataScatter ?? {}).length > 0,
    algorithm: this.sentAlgorithms().length > 0
  }));

  private opened = false;
  private readonly watchedInstances = new Set<string>();
  private readonly loadingResults = new Set<string>();
  private readonly timers = new Set<ReturnType<typeof setTimeout>>();
  private followingRuns = false;

  algorithm(id: string) {
    return this.algorithmConfig()[id];
  }

  dataset(id: string) {
    return this.dataConfig()[id];
  }

  strategy(name: string): StrategyInfo | undefined {
    return this.builtInStrategies().find(strategy => strategy.strategyName === name)
      ?? this.strategies().find(strategy => strategy.strategyName === name);
  }

  async load(): Promise<void> {
    try {
      await Promise.all([
        this.loadInstances(), this.loadAlgorithms(), this.loadData(), this.loadDistanceFunctions(),
        this.loadStrategies(), this.loadRuns()
      ]);
      this.connected.set(true);
      if (!this.opened) {
        this.opened = true;
        this.section.set(firstUnfinished(this.done()));
      }
    } catch (e) {
      if (!(e instanceof HttpErrorResponse && e.status === 0)) {
        throw e;
      }
      this.connected.set(false);
    }
  }

  async loadInstances(): Promise<void> {
    const instances = await firstValueFrom(this.rest.instanceLoadInfo());
    this.instanceConfig.set(instances);
    if (!instances[this.selectedInstanceId() ?? '']) {
      this.selectedInstanceId.set(Object.keys(instances)[0] ?? null);
    }
    Object.keys(instances)
      .filter(id => !this.health()[id])
      .forEach(id => this.checkHealth(id));
  }

  async loadAlgorithms(): Promise<void> {
    await this.fill(this.algorithmConfig, this.rest.algorithmLoadInfo());
  }

  async loadData(): Promise<void> {
    await this.fill(this.dataConfig, this.rest.dataLoadInfo());
    this.labels.set({});
  }

  async loadLabels(dataId: string): Promise<void> {
    if (this.labels()[dataId] !== undefined) {
      return;
    }
    this.put(this.labels, dataId, null);
    const {labelCounts} = await firstValueFrom(this.rest.dataPreview(dataId, 'head', 1));
    this.put(this.labels, dataId, labelCounts
      && Object.keys(labelCounts).sort((a, b) => a.localeCompare(b, 'en', {numeric: true})));
  }

  async loadDistanceFunctions(): Promise<void> {
    await this.fill(this.distanceFunctionConfig, this.rest.dataDistanceFunctionsLoadInfo());
  }

  async loadStrategies(): Promise<void> {
    await Promise.all([
      this.fill(this.strategyConfig, this.rest.dataPartitioningStrategiesLoadInfo()),
      this.fill(this.builtInStrategies, this.rest.dataBuiltInStrategiesLoadInfo())
    ]);
  }

  async loadRuns(): Promise<void> {
    await this.fill(this.runConfig, this.rest.executionLoadInfo());
    this.runs()
      .filter(run => run.status === 'FINISHED' && !this.stats()[run.id])
      .forEach(run => this.loadSavedResults(run));
    if (!this.run()) {
      this.selectRun(this.runs()[0]?.id ?? null);
    }
    this.followRuns();
  }

  selectRun(id: string | null): void {
    this.selectedRunId.set(id);
    const run = this.run();
    if (run?.status === 'FINISHED') {
      this.loadResults(run);
    }
  }

  checkHealth(id: string): void {
    if (this.watchedInstances.has(id)) {
      return;
    }
    this.watchedInstances.add(id);
    this.setHealth(id, 'starting');
    const giveUp = Date.now() + START_LIMIT;

    const check = async () => {
      try {
        await firstValueFrom(this.rest.instanceStatus(id));
        await firstValueFrom(this.rest.instanceConfigUpdate(id));
        this.setHealth(id, 'ready');
      } catch {
        if (Date.now() < giveUp && this.instanceConfig()[id]) {
          this.later(check);
          return;
        }
        this.setHealth(id, 'not-responding');
      }
      this.watchedInstances.delete(id);
    };
    check();
  }

  async loadResults(run: Execution): Promise<void> {
    if (this.loadingResults.has(run.id) || (this.stats()[run.id] && this.metrics()[run.id])) {
      return;
    }
    this.loadingResults.add(run.id);
    this.put(this.resultErrors, run.id, null);
    try {
      const saved = await firstValueFrom(this.rest.resultsSaved(run.id));
      const hasMetrics = Object.keys(saved).length > 0;
      if (!hasMetrics) {
        await firstValueFrom(this.rest.executionCollectResults(run.id));
      }
      this.put(this.stats, run.id, await firstValueFrom(this.rest.resultsStats(run.id)));

      const type = this.algorithm(run.algorithmId)?.algorithmType;
      if (hasMetrics) {
        this.put(this.metrics, run.id, saved);
      } else if (type === 'clustering' || (type && run.testDataId)) {
        this.put(this.metrics, run.id, await firstValueFrom(this.rest.resultsValidate(run.id, metricsFor(type))));
      } else {
        this.put(this.metrics, run.id, {});
      }
    } catch (e) {
      this.put(this.resultErrors, run.id, e);
    } finally {
      this.loadingResults.delete(run.id);
    }
  }

  async calculateAmi(runId: string): Promise<void> {
    this.put(this.calculatingAmi, runId, true);
    this.put(this.resultErrors, runId, null);
    try {
      this.put(this.metrics, runId, await firstValueFrom(this.rest.resultsValidate(runId, ['ARI', 'AMI'])));
    } catch (e) {
      this.put(this.resultErrors, runId, e);
    } finally {
      this.put(this.calculatingAmi, runId, false);
    }
  }

  ngOnDestroy(): void {
    this.timers.forEach(timer => clearTimeout(timer));
    this.timers.clear();
  }

  private async loadSavedResults(run: Execution): Promise<void> {
    try {
      const saved = await firstValueFrom(this.rest.resultsSaved(run.id));
      if (Object.keys(saved).length > 0) {
        this.put(this.metrics, run.id, saved);
        this.put(this.stats, run.id, await firstValueFrom(this.rest.resultsStats(run.id)));
      }
    } catch (e) {
      this.put(this.resultErrors, run.id, e);
    }
  }

  private followRuns(): void {
    if (this.followingRuns || !this.runs().some(isActive)) {
      return;
    }
    this.followingRuns = true;
    this.later(async () => {
      await Promise.all(this.runs().filter(isActive).map(run => this.refreshRun(run)));
      this.followingRuns = false;
      this.followRuns();
    });
  }

  private async refreshRun(run: Execution): Promise<void> {
    try {
      const current = await firstValueFrom(this.rest.executionStatus(run.id));
      this.put(this.runConfig, run.id, current);
      this.connected.set(true);
      if (current.status === 'FINISHED') {
        await this.loadResults(current);
      }
    } catch (e) {
      if (e instanceof HttpErrorResponse && e.status === 0) {
        this.connected.set(false);
      }
    }
  }

  private async fill<T>(target: WritableSignal<T>, source: Observable<T>): Promise<void> {
    target.set(await firstValueFrom(source));
  }

  private put<T>(target: WritableSignal<Record<string, T>>, id: string, value: T): void {
    target.update(all => ({...all, [id]: value}));
  }

  private setHealth(id: string, health: Health): void {
    this.put(this.health, id, health);
  }

  private later(action: () => void): void {
    const timer = setTimeout(() => {
      this.timers.delete(timer);
      action();
    }, CHECK_INTERVAL);
    this.timers.add(timer);
  }

}

export function isActive(run: Execution): boolean {
  return run.status === 'INITIALIZING' || run.status === 'STARTED';
}
