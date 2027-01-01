# DDM-PS-Eval platform

This platform has been developed for research purposes of the algorithms evaluation working in distributed environment especially with non-IID data partitioning.
It is a part of the PhD thesis [Evaluation of data partitioning strategies for distributed clustering and classification algorithms](https://repo.pw.edu.pl/info/phd/WUT065e1482656c4ad583f9cb37a0eee8b9).

Related publication: [Evaluation Platform for DDM Algorithms With the Usage of Non-Uniform Data Distribution Strategies](https://www.igi-global.com/article/evaluation-platform-for-ddm-algorithms-with-the-usage-of-non-uniform-data-distribution-strategies/290000)

## 1. Build

Needs Java 25 and Docker. One command builds the coordinator, the worker images and all sample jars:

```bash
cd platform
./build-all.sh
```

Everything to use later is in [`platform/coordinator/scripts/samples/`](./platform/coordinator/scripts/samples/):

| Use | Files |
|---|---|
| Datasets, already in the repository | `iris_numeric.data`, `iris_numeric.test`, `*.csv` |
| Clustering | `dkmeans.jar`, `aoptkm.jar`, `lct.jar`, `dbirch.jar`, `k-means-weka.jar` |
| Classification | `naive-bayes.jar`, `svm-2lvl.jar`, `dmeb.jar`, `dmeb-2.jar`, `svm-weka.jar`, `random-classifier.jar` |
| Own partitioning strategy, own distance function | `dense-and-outliers-strategy.jar`, `equality-distance.jar` |

**[The sample guide](./platform/coordinator/scripts/samples/README.md) says which columns, strategy parameters and algorithm
parameters to enter for each of them.**

## 2. Start the coordinator

Keep it running in its own terminal. It listens on port 7000.

```bash
cd platform
./gradlew :coordinator:bootRun
```

Then use the script or the notebook.

## 3a. Run from the script

Needs Python 3 with `requests`.

```bash
cd platform/coordinator/scripts
python3 dev_setup.py setup       # create 4 workers, send iris data and DK-means
python3 dev_setup.py execute     # start a run
python3 dev_setup.py status      # repeat until it says FINISHED
python3 dev_setup.py validate    # quality
python3 dev_setup.py stats       # time and size of the models sent
python3 dev_setup.py lastlog     # logs of all nodes
python3 dev_setup.py clear       # remove all instances
```

Add `onenode` to use one worker, e.g. `python3 dev_setup.py setup onenode`.

To change the data, algorithm, strategy or parameters, edit the lines marked `SETUP`, then load them and run again:

```bash
grep -n SETUP dev_setup.py
python3 dev_setup.py reload
python3 dev_setup.py execute
```

To run a series of experiments, set them in the function `schedule`. It creates its own instances and **removes all instances
at the end**:

```bash
python3 dev_setup.py schedule | tee execlog.txt
grep -m 1 CSV_READY_HEADER execlog.txt | sed 's/.*CSV_READY_HEADER //'
grep CSV_READY_VALUES execlog.txt | sed 's/.*CSV_READY_VALUES //'
```

Other commands: `inststatus` (are the nodes healthy), `results` (collect result files), `logs` (collect logs),
`info data|alg|func|strgy|exec|inst` (what is loaded).

## 3b. Run from the notebook

Needs Node 26.

```bash
cd notebook/angular-web-ui
nvm install
npm install
npm start
```

Open http://localhost:4200. The steps are listed on the left, the selected one opens next to them. The files below
are in `platform/coordinator/scripts/samples/`.

**1. Instance.** Set *Workers* to 3, choose *Create instance* and wait for "ready".

![Instance with three workers](./readme-img/1_instance.png)

**2. Data.** Choose `iris_numeric.data`, *Label column* 4, *Load dataset*. Rows and labels of the
selected dataset are shown. Then select a strategy, fill in its parameters and choose *Scatter to nodes*. The bars show how many
samples of each label every node got.

![Rows of the dataset with the label column](./readme-img/2_data.png)

![Strategy, its parameters and the label spread](./readme-img/3_partitioning.png)

For classification also load `iris_numeric.test` with *Label column* 4 and scatter it as *Test data*.

**3. Algorithm.** Choose `dkmeans.jar`, *Upload algorithm*, then *Send to instance*. The page explains
the algorithm, its parameters and their values.

![Algorithm and its parameters](./readme-img/4_algorithm.png)

**4. Run.** Select the algorithm and the training data, change the parameters if needed and choose *Start run*. For
classification select the test data too.

![Run settings and parameters](./readme-img/5_run.png)

**5. Results.** This page opens when a run starts. Select a run in the table to see its quality, time, transfer,
parameters and logs. *Calculate
AMI* is a separate button because it can take minutes on large datasets. *Models sent, compared with training data* below 100%
means that less was sent than by copying all data to one place.

![Time of every stage](./readme-img/6_results.png)

To compare algorithms or strategies, scatter or send another one and run again: all runs stay in the table until the
coordinator stops.

### Run an experiment

*Experiments* runs one algorithm many times on many partitionings of the same data and compares them with uniform data. It needs
an instance that is ready, a loaded dataset and an uploaded algorithm. It scatters the data and sends the algorithm itself.

1. Open *Experiments*, *New experiment*, select the algorithm and the training data, for classification also the test data.
2. The 11 partitionings of the thesis are filled in for your dataset. Untick or edit them, or add your own. `cs-dao` needs
   `dense-and-outliers-strategy.jar`: choose *Upload jar* next to it.
   Values that are not possible for the dataset or the number of nodes are marked and block the start. *Reset to defaults* brings
   the filled in values back.
3. Set *Runs per partitioning* and choose *Start experiment*. It starts as 30 for algorithms with a `seed` and 1 for the others.

Every partitioning is created once and used by all its runs. The seed of the algorithm grows by 1 with every run. The coordinator
runs the experiment, so the page can be closed. The instance cannot be used for anything else until the experiment ends.

You can prepare the next experiment meanwhile: *Add to queue* starts it by itself when the instance is free. Experiments on one
instance run in the order they were added. *Take out of queue* cancels a waiting one. The queue is lost when the coordinator stops.

![Summary of an experiment](./readme-img/7_experiment.png)

Above the chart choose *Quality*, *Time* or *Models sent*, as values or as the difference from uniform data. The table *Impact of
the partitioning* uses the levels and colors of the thesis: up to 2 none, below 5 low, below 10 medium, 10 or more high, and green for
better. Quality is compared in percentage points, time in percent.

Select a partitioning to see its label spread and single runs. *Copy settings* starts a new experiment from an old one and
*Download CSV* gives one row per run. Experiments are saved in `~/ddm-experiments` (`paths.experiments` in
[`application.yml`](./platform/coordinator/src/main/resources/application.yml)) and stay after a restart. Logs and stage times of
their runs are kept only until the coordinator stops.

An experiment also saves its setup: nodes, CPU, memory and disk, the computer, Java and platform versions, and copies of its data and
jars (in `~/ddm-experiments/files`, one copy of every file). When its instance is gone, *Recreate instance* creates it again with the
same id and settings and loads the files. Then choose *Copy settings* to run the experiment again. Experiments from before this was
added cannot be recreated. CPU is a priority between containers, not a limit, so times depend on what else the computer does.

## 4. Stop

First remove the instances: `python3 dev_setup.py clear`, or *Destroy* in the notebook. Then press Ctrl+C in the coordinator
terminal. Otherwise the worker containers keep running.

## Limits

| What | Limit | Where it comes from |
|---|---|---|
| Dataset file uploaded to the coordinator | 1000 MB | `spring.servlet.multipart` in the coordinator's [`application.yml`](./platform/coordinator/src/main/resources/application.yml) |
| Part of the dataset sent to one worker | 1000 MB | The same setting in the node agent's [`application.yml`](./platform/node-agent/src/main/resources/application.yml) |
| Algorithm, strategy or distance function jar | 1000 MB | The same settings |
| One model sent between nodes | below 2 GB | Java array size; tested with 600 MB in both directions |
| Worker not responding | 60 s, then the execution fails | `worker.response-timeout` in the node agent's [`application.yml`](./platform/node-agent/src/main/resources/application.yml) |
| Executions at the same time | 1 per instance | Node agent on the master |

The **largest dataset is 1000 MB**, also when one worker gets all of it.

The dataset must also fit in memory: each worker loads its whole part into the worker memory of the instance, where it can take
several times more space than the file. The largest complete run so far used 98 MB (1.2 million rows, 3 workers with 4 GB).

## More

- [Coordinator](./platform/coordinator/README.md): details, manual instance setup
- [Notebook](./notebook/angular-web-ui/README.md): development, coordinator address
- [Partitioning strategies](./platform/strategies/README.md)
