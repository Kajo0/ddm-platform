import {Component, computed, effect, inject, linkedSignal, output, signal, untracked, viewChild} from '@angular/core';
import {FormsModule} from '@angular/forms';
import {MatButton} from '@angular/material/button';
import {MatFormField, MatHint, MatLabel} from '@angular/material/form-field';
import {MatInput} from '@angular/material/input';
import {MatMenu, MatMenuItem, MatMenuTrigger} from '@angular/material/menu';
import {MatOption, MatSelect} from '@angular/material/select';
import {firstValueFrom} from 'rxjs';
import {DatasetFacts, factsOf, startingParams} from '../../logic/described-params';
import {difference} from '../../logic/experiment-setup';
import {workers} from '../../logic/instance';
import {keepChoice} from '../../logic/keep-choice';
import {labelProblem, problemsOf, scopeOf} from '../../logic/limits';
import {Param, toJson, valuesOf} from '../../logic/params';
import {
  copiedRows, DENSE_AND_OUTLIERS, DENSE_AND_OUTLIERS_JAR, PartitioningRow, presetRows, REFERENCE, resetRows, toChoice
} from '../../logic/partitionings';
import {readableParams, startingStrategyParams, withDataset} from '../../logic/strategies';
import {Experiment} from '../../model/experiment-info';
import {ANY_LABEL, ATTRIBUTE, ParamInfo} from '../../model/param-info';
import {ExperimentStore, isActive} from '../../services/experiment.store';
import {RestService} from '../../services/rest.service';
import {ActionNote} from '../action-note/action-note';
import {Action} from '../action/action';
import {FileField} from '../file-field/file-field';
import {ParamField} from '../param-field/param-field';
import {ParamsEditor} from '../params-editor/params-editor';

interface Dataset extends DatasetFacts {
  id: string | null;
  name: string;
}

const SHARED: ParamInfo[] = [
  {
    name: 'attribute', startValue: ATTRIBUTE,
    description: 'Used only by cs-dsad: nodes get different ranges of this attribute. 0 is the first column, the label column is not counted'
  },
  {
    name: 'label', startValue: ANY_LABEL,
    description: 'Used only by cd-sba (nodes get different kinds of samples with this label) and cs-cl (this label is renamed on some nodes)'
  }
].map(param => ({...param, type: 'String', defaultValue: null, values: [], onlyListed: false}));

@Component({
  selector: 'app-experiment-form',
  imports: [
    FormsModule, MatButton, MatFormField, MatHint, MatLabel, MatInput, MatSelect, MatOption, MatMenu, MatMenuItem, MatMenuTrigger,
    ActionNote, FileField, ParamField, ParamsEditor
  ],
  templateUrl: './experiment-form.html',
  styleUrl: './experiment-form.scss'
})
export class ExperimentForm {

  readonly started = output<string>();

  readonly store = inject(ExperimentStore);
  private readonly rest = inject(RestService);
  private readonly editor = viewChild(ParamsEditor);

  readonly starting = new Action();
  readonly uploading = new Action();
  readonly readableParams = readableParams;
  readonly choiceOf = toChoice;
  readonly shared = SHARED;

  private readonly copied = signal<Experiment | null>(null);
  readonly differs = computed(() => difference(this.copied()?.setup, this.store.instance()));

  readonly algorithmId = keepChoice(() => this.store.algorithms().map(algorithm => algorithm.id));
  readonly trainDataId = keepChoice(() => this.store.data().map(data => data.id));
  readonly chosenTestDataId = signal<string | null>(null);
  readonly testDataId = computed(() => this.store.dataset(this.chosenTestDataId() ?? '') ? this.chosenTestDataId() : null);
  readonly chosenDistance = signal('euclidean');
  readonly distance = computed(() => {
    const value = this.chosenDistance();
    return value === 'none' || this.store.distanceFunctions().some(({id}) => id === value) ? value : 'euclidean';
  });

  readonly algorithm = computed(() => this.store.algorithm(this.algorithmId() ?? ''), {equal: (a, b) => a?.id === b?.id});
  readonly dataset = linkedSignal<{ id: string | null; labels: string[] | null; nodes: number | null }, Dataset>({
    source: () => {
      const instance = this.store.instance();
      return {
        id: this.trainDataId(), labels: this.store.labels()[this.trainDataId() ?? ''] ?? null,
        nodes: instance && workers(instance)
      };
    },
    computation: ({id, labels, nodes}, previous) => {
      const data = this.store.dataset(id ?? '');
      return {
        id,
        name: data?.originalName ?? '',
        ...factsOf(data, labels ?? (previous?.value.id === id ? previous.value.labels : null),
          nodes ?? previous?.value.nodes ?? null)
      };
    },
    equal: (a, b) => a.id === b.id && a.nodes === b.nodes && a.labels?.join('\n') === b.labels?.join('\n')
  });
  private readonly labelCount = computed(() => this.dataset().labels?.length || 3);
  readonly defaults = computed<Param[]>(() => {
    const algorithm = this.algorithm();
    this.trainDataId();
    return algorithm ? startingParams(algorithm.parameters, algorithm.algorithmType, this.labelCount(),
      Math.floor(Math.random() * 1_000_000)) : [];
  });
  readonly params = linkedSignal(() => this.defaults());
  readonly seeded = computed(() => this.params().some(({name, value}) => name === 'seed' && value !== ''));
  readonly random = computed(() => {
    const described = this.algorithm()?.parameters;
    return !described || described.some(({name}) => name === 'seed');
  });
  readonly runs = linkedSignal<number | null>(() => this.random() ? 30 : 1);
  readonly runsHint = computed(() => {
    if (!this.random()) {
      return 'This algorithm has no seed, so every run gives the same quality. More runs only measure time';
    }
    return this.seeded() ? 'Every run adds 1 to the seed of the algorithm, so runs differ but can be repeated'
      : 'Without a seed parameter the runs differ and cannot be repeated';
  });
  readonly seed = signal<number | null>(1);

  readonly presets = computed(() => presetRows(this.dataset(), this.dataset().name));
  readonly rows = linkedSignal<PartitioningRow[]>(() => this.presets());
  readonly changed = computed(() => JSON.stringify(resetRows(this.rows(), this.presets())) !== JSON.stringify(this.rows()));
  readonly edited = signal<string | null>(null);
  readonly editedScope = computed(() => {
    const row = this.rows().find(({code}) => code === this.edited());
    return row ? scopeOf(this.store.strategy(row.strategy)?.parameters ?? null, row.params, this.dataset()) : this.dataset();
  });
  readonly strategies = computed(() => [...this.store.builtInStrategies(), ...this.store.strategies()]);

  readonly selected = computed(() => this.rows().filter(row => row.selected && this.store.strategy(row.strategy)));
  readonly problems = computed(() => Object.fromEntries(this.selected()
    .map(row => [row.code, Object.entries(problemsOf(this.store.strategy(row.strategy)!.parameters, row.params, this.dataset()))] as const)
    .filter(([, problems]) => problems.length)));
  readonly total = computed(() => this.selected().length * (this.runs() ?? 0));
  readonly withoutReference = computed(() => !this.selected().some(row => row.strategy === REFERENCE));
  readonly waitsFor = computed(() => {
    const ahead = this.store.ahead();
    if (ahead) {
      return ahead === 1 ? 'the current experiment ends' : `the ${ahead} experiments before it end`;
    }
    return this.store.runs().some(run => run.instanceId === this.store.selectedInstanceId() && isActive(run)) ? 'the current run ends' : '';
  });
  readonly blocked = computed(() => {
    if (!this.store.ready()) {
      return 'Needs an instance that is ready.';
    }
    if (!this.trainDataId() || !this.algorithm()) {
      return `Needs ${this.trainDataId() ? 'an uploaded algorithm' : 'a loaded dataset'}.`;
    }
    if (this.algorithm()!.algorithmType === 'classification' && !this.testDataId()) {
      return 'Classification needs test data.';
    }
    const unusable = labelProblem(this.algorithm()!, this.store.dataset(this.trainDataId()!));
    if (unusable) {
      return unusable;
    }
    if (this.invalid()) {
      return 'Correct the parameters of the algorithm first.';
    }
    const wrong = Object.keys(this.problems());
    if (wrong.length) {
      return `Correct or untick ${wrong.join(', ')} first.`;
    }
    if (!this.selected().length) {
      return 'Choose at least one partitioning.';
    }
    return (this.runs() ?? 0) >= 1 && Number.isInteger(this.runs()) ? '' : 'Enter how many runs to do.';
  });
  private readonly invalid = computed(() => !!this.editor()?.error()
    || Object.keys(problemsOf(this.algorithm()?.parameters ?? null, valuesOf(this.params()), this.dataset())).length > 0);

  constructor() {
    effect(() => {
      const data = this.store.dataset(this.trainDataId() ?? '');
      if (data && this.store.section() === 'experiments') {
        untracked(() => this.store.loadLabels(data.id));
      }
    });
  }

  change(code: string, part: Partial<PartitioningRow>): void {
    this.rows.update(rows => rows.map(row => row.code === code ? {...row, ...part} : row));
  }

  resetPartitionings(): void {
    this.rows.set(resetRows(this.rows(), this.presets()));
  }

  presetOf(row: PartitioningRow): PartitioningRow | undefined {
    return this.presets().find(({code}) => code === row.code);
  }

  sameAsPreset(row: PartitioningRow): boolean {
    const preset = this.presetOf(row)!;
    return preset.name === row.name && JSON.stringify(toChoice(preset)) === JSON.stringify(toChoice(row));
  }

  setParam(row: PartitioningRow, name: string, value: string): void {
    this.change(row.code, {params: {...row.params, [name]: value}});
  }

  sharedValue(name: string): string {
    return this.rows().find(row => !row.own && name in row.params)?.params[name] ?? '';
  }

  setShared(name: string, value: string): void {
    this.rows.update(rows => rows.map(row =>
      !row.own && name in row.params ? {...row, params: {...row.params, [name]: value}} : row));
  }

  add(strategy: string): void {
    const described = this.store.strategy(strategy)?.parameters ?? [];
    const number = Math.max(0, ...this.rows().map(row => Number(/^own-(\d+)$/.exec(row.code)?.[1] ?? 0))) + 1;
    const code = `own-${number}`;
    this.rows.update(rows => [...rows, {
      code, name: strategy, category: '', strategy, freeParams: '', note: '', own: true, selected: true,
      params: withDataset(described, startingStrategyParams(described), this.dataset()),
      distanceFunction: this.asksForDistance(strategy) ? 'euclidean' : null
    }]);
    this.edited.set(code);
  }

  remove(code: string): void {
    this.rows.update(rows => rows.filter(row => row.code !== code));
  }

  asksForDistance(strategy: string): boolean {
    const info = this.store.strategy(strategy);
    return !!info && (info.usesDistanceFunction || !info.parameters);
  }

  jarOf(strategy: string): string {
    return strategy === DENSE_AND_OUTLIERS ? DENSE_AND_OUTLIERS_JAR : `the jar of ${strategy}`;
  }

  upload(file: File | null): void {
    if (file) {
      this.uploading.run('Uploading the jar', async () => {
        await firstValueFrom(this.rest.dataPartitionStrategyUpload(file));
        await this.store.loadStrategies();
        return `${file.name} uploaded.`;
      });
    }
  }

  async copy(experiment: Experiment): Promise<void> {
    this.copied.set(experiment);
    if (this.store.instances().some(({id}) => id === experiment.instanceId)) {
      this.store.selectedInstanceId.set(experiment.instanceId);
    }
    const data = this.store.dataset(experiment.trainDataId)
      ?? this.store.data().find(({originalName}) => originalName === experiment.trainDataName);
    const algorithm = this.store.algorithm(experiment.algorithmId)
      ?? this.store.algorithms().find(({algorithmName}) => algorithmName === experiment.algorithmName);
    const test = this.store.dataset(experiment.testDataId ?? '')
      ?? this.store.data().find(({originalName}) => originalName === experiment.testDataName);
    if (data) {
      await this.store.loadLabels(data.id);
      this.trainDataId.set(data.id);
    }
    if (algorithm) {
      this.algorithmId.set(algorithm.id);
    }
    this.chosenTestDataId.set(test?.id ?? null);

    const {distanceFunctionId, distanceFunctionName, ...params} = experiment.params;
    this.chosenDistance.set(distanceFunctionId ?? distanceFunctionName ?? 'euclidean');
    this.params.set(Object.entries(params).map(([name, value]) => ({name, value})));
    this.runs.set(experiment.runs);
    this.seed.set(experiment.seed ?? null);
    this.rows.set(copiedRows(experiment.partitionings, this.presets()));
    this.edited.set(null);
  }

  start(): Promise<void> {
    return this.starting.run('Starting the experiment', async () => {
      const own = this.store.distanceFunctions().some(({id}) => id === this.distance());
      const params: Record<string, string> = JSON.parse(toJson(this.params()));
      if (!Object.keys(params).some(name => name.startsWith('distanceFunction'))) {
        params[own ? 'distanceFunctionId' : 'distanceFunctionName'] = this.distance();
      }
      const id = await firstValueFrom(this.rest.experimentStart({
        instanceId: this.store.selectedInstanceId()!,
        algorithmId: this.algorithmId()!,
        trainDataId: this.trainDataId()!,
        testDataId: this.testDataId(),
        params,
        runs: this.runs()!,
        seed: this.seed(),
        partitionings: this.selected().map(toChoice)
      }));
      await this.store.loadExperiment(id);
      this.copied.set(null);
      this.started.emit(id);
    });
  }

}
