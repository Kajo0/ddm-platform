import {Component, computed, inject} from '@angular/core';
import {progress} from '../../logic/experiment-summary';
import {HEALTH_TEXT, workers} from '../../logic/instance';
import {Section} from '../../logic/steps';
import {ExperimentStore, isActive} from '../../services/experiment.store';

interface Step {
  section: Section;
  name: string;
  state: string;
  done?: boolean;
  busy?: boolean;
}

@Component({
  selector: 'app-step-list',
  templateUrl: './step-list.html',
  styleUrl: './step-list.scss'
})
export class StepList {

  readonly store = inject(ExperimentStore);

  private readonly running = computed(() => this.store.runs().find(isActive));

  readonly steps = computed<Step[]>(() => {
    const done = this.store.done();
    return [
      {section: 'instance', name: 'Instance', state: this.instance(), done: done.instance && this.store.ready()},
      {section: 'data', name: 'Data', state: this.data(), done: done.data},
      {section: 'algorithm', name: 'Algorithm', state: this.algorithm(), done: done.algorithm},
      {section: 'run', name: 'Run', state: this.run()}
    ];
  });

  readonly experiments = computed<Step>(() => {
    const running = this.store.experiments().find(({status}) => status === 'RUNNING');
    const waiting = this.store.experiments().filter(({status}) => status === 'QUEUED').length;
    const count = this.store.experiments().length;
    const {done, total} = running ? progress(running) : {done: 0, total: 0};
    return {
      section: 'experiments',
      name: 'Experiments',
      busy: !!running,
      state: running ? `${done} of ${total} runs${waiting ? `, ${waiting} waiting` : ''}` : count === 1 ? '1 experiment' : count ? `${count} experiments` : 'None yet'
    };
  });

  readonly results = computed<Step>(() => {
    const running = this.running();
    const count = this.store.runs().length;
    return {
      section: 'results',
      name: 'Results',
      busy: !!running,
      state: running ? `${this.store.algorithm(running.algorithmId)?.algorithmName ?? 'A run'} is running`
        : count === 1 ? '1 run' : count ? `${count} runs` : 'No runs yet'
    };
  });

  private instance(): string {
    const instance = this.store.instance();
    return instance
      ? `${workers(instance)} workers, ${HEALTH_TEXT[this.store.health()[instance.id] ?? 'starting'].toLowerCase()}`
      : 'None yet';
  }

  private data(): string {
    const scattered = Object.entries(this.store.instance()?.info.dataScatter ?? {});
    if (!scattered.length) {
      return this.store.data().length ? 'Not on the nodes yet' : 'None yet';
    }
    const [id, {strategyName}] = scattered[0];
    return `${this.store.dataset(id)?.originalName ?? id}, ${strategyName}`
      + (scattered.length > 1 ? ` and ${scattered.length - 1} more` : '');
  }

  private algorithm(): string {
    return this.store.sentAlgorithms().map(algorithm => algorithm.algorithmName).join(', ')
      || (this.store.algorithms().length ? 'Not on the nodes yet' : 'None yet');
  }

  private run(): string {
    if (this.store.busy()) {
      return 'An experiment is running';
    }
    const done = this.store.done();
    return done.data && done.algorithm && this.store.ready() ? 'Ready to start' : 'Needs the steps above';
  }

}
