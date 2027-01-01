# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

## Layout

DDM-PS-Eval: a research platform (PhD thesis work) for evaluating distributed clustering/classification algorithms under non-IID data partitioning. `platform/` is the Java backend, `notebook/angular-web-ui/` an Angular 22 UI.

Java is a historical choice; the author would choose Python today. That does not imply a rewrite unless asked. The platform used Spark before.

## Build

One Gradle build rooted at `platform/` (Gradle 9, Java 25, versions in `gradle/libs.versions.toml`). Any JDK that runs Gradle 9 works as long as Java 25 is installed for the toolchain.

```bash
cd platform
./build-all.sh                                  # everything, incl. sample jars and Docker images
./coordinator/scripts/buildAndCopySamples.sh    # sample algorithm/strategy jars only
./coordinator/docker/prepareImages.sh           # node images (node agent + app runner)
```

The Docker images hold built jars: after changing `node-agent` or `app-runner-java`, run `prepareImages.sh` again.

## Test

Tests are Spock (Groovy). There is no linter; formatting follows `.editorconfig` (120 columns).

```bash
cd platform
./gradlew test                                                 # all modules
./gradlew :metrics:test
./gradlew :metrics:test --tests '*DdmAdjustedRandIndexSpec'    # single spec
./gradlew :node-agent:largeTest                                # large models and datasets
```

Web UI (Node 26, see `.nvmrc`): `npm install`, `npm start` (port 4200), `npm test` (Vitest). State is in `ExperimentStore` (signals), pure logic in `src/app/logic`. The coordinator address is in `public/config.json`.

## Run

```bash
cd platform && ./gradlew :coordinator:bootRun    # port 7000, needs local Docker and built images
cd coordinator/scripts && python3 dev_setup.py setup                       # then: inststatus, execute, status, results, validate, stats, clear
python3 dev_setup.py <command> onenode                         # single-node variant
```

Prefer `bootRun` over the fat jar (uploaded-jar classloading breaks there). Run `dev_setup.py clear` before killing a `bootRun` process, or the worker containers are left behind. The script keeps the last used IDs in `last_exec.properties`. Its data, algorithms and strategies are set in the code, at lines marked `SETUP`. `coordinator/scripts/samples/README.md` lists the columns of each dataset and the parameters of each algorithm. Uploads, results and logs go to `/tmp/coordinator`, which the coordinator empties when it stops. Devtools restarts a `bootRun` coordinator when its classes are compiled, which also removes its instances and uploads. The `instance-manual-setup` profile attaches to already running workers instead of creating them (see `coordinator/README.md`).

## Architecture

Execution path: client (`dev_setup.py` or web UI) → **coordinator** (Spring Boot; creates instances, stores uploads, partitions data and scatters it to nodes, collects results, computes metrics) → **node-agent** on each container (port 7100; receives data and jars) → the master's agent starts a driver JVM (`CentralRunner` from **app-runner-java**) → the driver runs global stages itself and sends local stages to every worker agent, which forwards them to a worker JVM (`WorkerMain`) that lives for one execution.

Data is already on each node, placed by the coordinator, so only stage inputs and models travel (Java serialization). Local models reach the global stage in partition order. A failed node fails the execution; one execution per instance at a time. Container ports are published on `127.0.0.1` only.

Measured model bytes, times and status files (`status.json`, `stats.json`) are read by the coordinator, so keep their formats.

Experiments (`core/experiment` in the coordinator, *Experiments* in the UI): `ExperimentRunner` runs one algorithm n times on each of
many partitionings, in one background thread. Each partitioning is scattered once; only the algorithm seed changes (start + run
number), so the spread shows the randomness of the algorithm, not of the partitioning. Results are JSON files in `~/ddm-experiments`. `BusyInstanceInterceptor` refuses other runs and scatters on that instance (409).
A second experiment on the same instance is `QUEUED` and starts when the instance is free.
`ExperimentSetups` records the instance, versions and uploaded files (copies by SHA-256 in `files/`) and recreates them under the
same ids. `setup` is null in older experiments.
The thesis partitionings are in `logic/partitionings.ts`, the summary rules in `logic/experiment-summary.ts`.

Plug-ins are jars built against `model-interface`, discovered by reflection:

- Algorithm: a `MiningMethod` (classifier/clusterer) plus an `AlgorithmConfig` returning a `DdmPipeline`. `CentralDdmPipeline` is a typed builder: `local → global → (repeatLocal → global)* → lastLocal | lastGlobal`, or `onlyLocal`.
- Partitioning strategy: `PartitionerStrategy`. Built-ins are in `strategies/`; see its README for codenames and parameters.
- Distance function: `DistanceFunction`.

Algorithms and strategies describe themselves with `description()` and `availableParameters()`; the web UI has no list of its own.
`CustomParamDesc.startWith(...)` is the value the UI fills in; a parameter without it is optional. `.onlyListed()` says that the
options (`value - meaning`) are all allowed values, so the UI shows a list. `.within(...)` gives the limits of a number, also by
nodes, labels, samples or another parameter (`ParamLimit`), and `.alsoAllowing(...)` special values such as -1. Only the UI checks
them. When code reads a new parameter, describe it there.

`testing/interfaces-impl` re-implements the runner and data providers in-process, so algorithm specs run without nodes or Docker. It is a parallel copy of `app-runner-java` logic: a change to runtime behaviour usually needs both.

Quality metrics live in `metrics/` and run on the coordinator, not on workers.
