import {Component, computed, effect, inject, linkedSignal, signal, untracked, viewChildren} from '@angular/core';
import {FormsModule} from '@angular/forms';
import {MatButton} from '@angular/material/button';
import {MatCheckbox} from '@angular/material/checkbox';
import {MatFormField, MatHint, MatLabel} from '@angular/material/form-field';
import {MatInput} from '@angular/material/input';
import {MatOptgroup, MatOption, MatSelect, MatSelectTrigger} from '@angular/material/select';
import {firstValueFrom} from 'rxjs';
import {factsOf} from '../../logic/described-params';
import {formatBytes} from '../../logic/format';
import {workers} from '../../logic/instance';
import {problemsOf, scopeOf} from '../../logic/limits';
import {encodeStrategyParams, readableParams, startingStrategyParams, withDataset} from '../../logic/strategies';
import {ANY_LABEL, LABEL_COUNT} from '../../model/param-info';
import {ExperimentStore} from '../../services/experiment.store';
import {DataRole, RestService} from '../../services/rest.service';
import {ActionNote} from '../action-note/action-note';
import {Action} from '../action/action';
import {DataPreview} from '../data-preview/data-preview';
import {FileField} from '../file-field/file-field';
import {LabelSpreadChart} from '../label-spread/label-spread';
import {ParamField} from '../param-field/param-field';
import {StepPanel} from '../step-panel/step-panel';

@Component({
  selector: 'app-data-step',
  imports: [
    FormsModule, MatButton, MatCheckbox, MatFormField, MatHint, MatLabel, MatInput, MatSelect, MatOption, MatOptgroup, MatSelectTrigger,
    StepPanel, ActionNote, FileField, LabelSpreadChart, DataPreview, ParamField
  ],
  templateUrl: './data-step.html',
  styleUrl: './data-step.scss'
})
export class DataStep {

  readonly store = inject(ExperimentStore);
  private readonly rest = inject(RestService);

  readonly uploading = new Action();
  readonly scattering = new Action();
  readonly extending = new Action();
  readonly formatBytes = formatBytes;
  readonly readableParams = readableParams;
  private readonly fileFields = viewChildren(FileField);

  readonly source = signal<'file' | 'url'>('file');
  readonly file = signal<File | null>(null);
  readonly url = signal('');
  readonly separator = signal(',');
  readonly labelIndex = signal<number | null>(null);
  readonly idIndex = signal<number | null>(null);
  readonly deductType = signal(true);
  readonly vectorizeStrings = signal(false);
  readonly trainPercentage = signal<number | null>(null);
  readonly expandAmount = signal<number | null>(null);
  readonly uploadSeed = signal<number | null>(null);

  readonly dataId = linkedSignal<string | null>(() => {
    const ids = this.store.data().map(data => data.id);
    const current: string | null = untracked(() => this.lastDataId());
    return current && ids.includes(current) ? current : ids[0] ?? null;
  });
  private readonly lastDataId = signal<string | null>(null);
  readonly role = signal<DataRole>('train');
  readonly strategy = signal('uniform');
  readonly distanceFunction = signal<string | null>('euclidean');
  readonly seed = signal<number | null>(1);
  readonly freeParams = signal('');
  readonly partitions = signal<number | null>(3);
  readonly partitionFiles = signal<string[]>([]);

  readonly chosenStrategy = computed(() => this.store.strategy(this.strategy()));
  private readonly enteredParams = linkedSignal<Record<string, string>>(() =>
    startingStrategyParams(this.chosenStrategy()?.parameters ?? null));
  private readonly facts = computed(() => {
    const instance = this.store.instance();
    return factsOf(this.chosen(), this.store.labels()[this.dataId() ?? ''] ?? null, instance && workers(instance));
  });
  readonly strategyParams = computed(() =>
    withDataset(this.chosenStrategy()?.parameters ?? [], this.enteredParams(), this.facts()));
  private readonly needsLabels = computed(() =>
    !!this.chosenStrategy()?.parameters?.some(param => param.startValue === ANY_LABEL
      || param.limits?.some(({value}) => value.includes(LABEL_COUNT))));
  readonly scope = computed(() =>
    scopeOf(this.chosenStrategy()?.parameters ?? null, this.strategyParams(), this.facts()));
  readonly invalid = computed(() => this.role() === 'train' && this.problems(this.facts().nodes ?? null).length > 0);
  readonly fileProblems = computed(() => this.problems(this.partitions()));

  readonly asksForDistance = computed(() => {
    const strategy = this.chosenStrategy();
    return !!strategy && (strategy.usesDistanceFunction || !strategy.parameters);
  });

  readonly extensionFile = signal<File | null>(null);
  readonly extensionType = signal<'strategy' | 'distance'>('strategy');

  readonly chosen = computed(() => this.store.dataset(this.dataId() ?? ''));
  readonly canUpload = computed(() => {
    const file = this.file();
    const source = this.source() === 'file' ? !!file && file.size <= 1000 * 1024 * 1024 : !!this.url().trim();
    const share = this.trainPercentage();
    return source && !!this.separator() && this.labelIndex() !== null && this.labelIndex()! >= 0
      && (share === null || share >= 1 && share <= 99);
  });

  readonly scattered = computed(() => Object.entries(this.store.instance()?.info.dataScatter ?? {})
    .map(([id, scatter]) => ({
      id,
      scatter,
      name: this.store.dataset(id)?.originalName ?? id,
      changesFeatures: this.store.strategy(scatter.strategyName)?.changesFeatures
    })));

  constructor() {
    effect(() => this.lastDataId.set(this.dataId()));
    effect(() => {
      const data = this.chosen();
      if (data && this.needsLabels()) {
        untracked(() => this.store.loadLabels(data.id));
      }
    });
  }

  private problems(nodes: number | null): [string, string][] {
    return Object.entries(problemsOf(this.chosenStrategy()?.parameters ?? null, this.strategyParams(), {...this.facts(), nodes}));
  }

  setParam(name: string, value: string): void {
    this.enteredParams.update(params => ({...params, [name]: value}));
  }

  upload(): Promise<void> {
    return this.uploading.run('Loading the dataset', async () => {
      const options = {
        separator: this.separator(),
        labelIndex: this.labelIndex()!,
        idIndex: this.idIndex(),
        deductType: this.deductType(),
        vectorizeStrings: this.vectorizeStrings(),
        extractTrainPercentage: this.trainPercentage(),
        expandAmount: this.expandAmount(),
        seed: this.uploadSeed()
      };
      const ids = await firstValueFrom(this.source() === 'file'
        ? this.rest.dataUpload(this.file()!, options)
        : this.rest.dataLoadUri(this.url().trim(), options));
      await this.store.loadData();
      this.dataId.set(ids.split(',')[0]);
      this.url.set('');
      this.fileFields().forEach(field => field.clear());
      return ids.includes(',') ? 'Loaded as separate training and test datasets.' : 'Dataset loaded.';
    });
  }

  scatter(): Promise<void> {
    return this.scattering.run('Scattering the data', async () => {
      const partitioning = this.role() === 'test' ? {strategy: 'uniform', seed: this.seed()} : this.partitioning();
      await firstValueFrom(this.rest.dataScatter(this.store.selectedInstanceId()!, this.dataId()!,
        {...partitioning, typeCode: this.role()}));
      await this.store.loadInstances();
    });
  }

  createPartitionFiles(): Promise<void> {
    return this.scattering.run('Creating partition files', async () => {
      this.partitionFiles.set([]);
      this.partitionFiles.set(await firstValueFrom(this.rest.dataPartition(this.dataId()!,
        {...this.partitioning(), partitions: this.partitions()!})));
    });
  }

  uploadExtension(): Promise<void> {
    return this.extending.run('Uploading the jar', async () => {
      const file = this.extensionFile()!;
      if (this.extensionType() === 'strategy') {
        const id = await firstValueFrom(this.rest.dataPartitionStrategyUpload(file));
        await this.store.loadStrategies();
        this.strategy.set(this.store.strategies().find(strategy => strategy.id === id)?.strategyName ?? this.strategy());
      } else {
        await firstValueFrom(this.rest.dataDistanceFunctionUpload(file));
        await this.store.loadDistanceFunctions();
      }
      this.fileFields().forEach(field => field.clear());
      return `${file.name} uploaded. It is now in the list.`;
    });
  }

  sendDistanceFunction(id: string): Promise<void> {
    return this.extending.run('Sending the distance function', async () => {
      await firstValueFrom(this.rest.dataDistanceFunctionBroadcast(this.store.selectedInstanceId()!, id));
      await this.store.loadInstances();
    });
  }

  onInstance(distanceFunctionId: string): boolean {
    return !!this.store.instance()?.info.distanceFunctionScatter?.includes(distanceFunctionId);
  }

  private partitioning() {
    return {
      strategy: this.strategy(),
      strategyParams: this.chosenStrategy()?.parameters ? encodeStrategyParams(this.strategyParams()) : this.freeParams() || null,
      distanceFunction: this.asksForDistance() ? this.distanceFunction() : null,
      seed: this.seed()
    };
  }

}
