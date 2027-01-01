package pl.edu.pw.ddm.platform.core.experiment;

import java.io.IOException;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;

import com.google.common.base.Preconditions;
import jakarta.annotation.PreDestroy;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import pl.edu.pw.ddm.platform.core.algorithm.AlgorithmFacade;
import pl.edu.pw.ddm.platform.core.data.DataFacade;
import pl.edu.pw.ddm.platform.core.data.DistanceFunctionFacade;
import pl.edu.pw.ddm.platform.core.execution.ExecutionFacade;
import pl.edu.pw.ddm.platform.core.execution.ExecutionResultsFacade;
import pl.edu.pw.ddm.platform.core.execution.dto.ExecutionDescDto;
import pl.edu.pw.ddm.platform.core.instance.InstanceFacade;
import pl.edu.pw.ddm.platform.core.instance.dto.InstanceAddrDto;
import pl.edu.pw.ddm.platform.core.results.ValidationResultsFacade;
import pl.edu.pw.ddm.platform.core.util.IdGenerator;
import pl.edu.pw.ddm.platform.core.util.Json;
import pl.edu.pw.ddm.platform.interfaces.mining.MiningMethod;
import pl.edu.pw.ddm.platform.metrics.Metrics;
import tools.jackson.core.type.TypeReference;

@Slf4j
@Service
class ExperimentRunner {

    private static final String SEED = "seed";
    private static final Duration NO_ANSWER_LIMIT = Duration.ofSeconds(90);
    private static final Set<String> COMPLETED = Set.of("FINISHED", "FAILED", "STOPPED");

    private final AlgorithmFacade algorithmFacade;
    private final DataFacade dataFacade;
    private final ExecutionFacade executionFacade;
    private final ExecutionResultsFacade resultsFacade;
    private final ValidationResultsFacade validationFacade;
    private final InstanceFacade instanceFacade;
    private final DistanceFunctionFacade distanceFunctionFacade;
    private final ExperimentSetups setups;
    private final ExperimentStorage storage;
    private final long checkIntervalMillis;

    private final Map<String, Experiment> experiments = new ConcurrentHashMap<>();
    private final List<Experiment> queue = new CopyOnWriteArrayList<>();
    private final Map<String, String> stopReasons = new ConcurrentHashMap<>();

    ExperimentRunner(AlgorithmFacade algorithmFacade, DataFacade dataFacade, ExecutionFacade executionFacade,
                     ExecutionResultsFacade resultsFacade, ValidationResultsFacade validationFacade,
                     InstanceFacade instanceFacade, DistanceFunctionFacade distanceFunctionFacade,
                     ExperimentSetups setups, ExperimentStorage storage,
                     @Value("${experiment.check-interval-millis}") long checkIntervalMillis) {
        this.algorithmFacade = algorithmFacade;
        this.dataFacade = dataFacade;
        this.executionFacade = executionFacade;
        this.resultsFacade = resultsFacade;
        this.validationFacade = validationFacade;
        this.instanceFacade = instanceFacade;
        this.distanceFunctionFacade = distanceFunctionFacade;
        this.setups = setups;
        this.storage = storage;
        this.checkIntervalMillis = checkIntervalMillis;
        storage.load()
                .forEach(this::restore);
    }

    synchronized String start(ExperimentRequest request) {
        Experiment experiment = describe(request);
        experiment.setSetup(setups.record(experiment));
        if (nextOn(request.getInstanceId()) != null || isOccupied(request.getInstanceId())) {
            experiment.setStatus(Experiment.Status.QUEUED);
            queue.add(experiment);
        }

        experiments.put(experiment.getId(), experiment);
        save(experiment);
        Thread.ofVirtual()
                .name("experiment-" + experiment.getId())
                .start(() -> run(experiment));
        return experiment.getId();
    }

    void stop(String id) {
        if (find(id).getStatus()
                .isActive()) {
            stopReasons.putIfAbsent(id, "Stopped by the user.");
        }
    }

    void recreate(String id) {
        setups.recreate(find(id));
    }

    synchronized void remove(String id) {
        Experiment removed = find(id);
        Preconditions.checkState(!removed.getStatus()
                .isActive(), "Stop the experiment first.");
        storage.remove(id);
        experiments.remove(id);
        setups.removeFiles(removed.getSetup(), experiments.values());
    }

    boolean isBusy(String instanceId) {
        return experiments.values()
                .stream()
                .anyMatch(e -> e.getStatus() == Experiment.Status.RUNNING && e.getInstanceId().equals(instanceId));
    }

    Experiment get(String id) {
        return copy(find(id));
    }

    List<Experiment> all() {
        return experiments.values()
                .stream()
                .map(this::copy)
                .sorted(Comparator.comparing(Experiment::getStarted).reversed())
                .toList();
    }

    @PreDestroy
    void shutdown() {
        experiments.values()
                .stream()
                .filter(e -> e.getStatus()
                        .isActive())
                .forEach(e -> {
                    stopReasons.put(e.getId(), "The coordinator was stopped.");
                    finish(e, Experiment.Status.STOPPED, "The coordinator was stopped.");
                });
    }

    private void restore(Experiment experiment) {
        experiments.put(experiment.getId(), experiment);
        if (experiment.getStatus()
                .isActive()) {
            finish(experiment, Experiment.Status.STOPPED, "The coordinator was stopped.");
        }
    }

    private Experiment describe(ExperimentRequest request) {
        Preconditions.checkArgument(!request.getPartitionings().isEmpty(), "Choose at least one partitioning.");
        Preconditions.checkArgument(request.getRuns() > 0, "The number of runs must be at least 1.");
        String seed = request.getParams().get(SEED);
        Preconditions.checkArgument(seed == null || seed.matches("-?\\d{1,18}"), "The seed must be a number: %s", seed);

        var algorithm = algorithmFacade.description(AlgorithmFacade.DescriptionRequest.of(request.getAlgorithmId()));
        boolean classification = MiningMethod.MethodType.CLASSIFICATION.equals(algorithm.getAlgorithmType());
        Preconditions.checkArgument(!classification || request.getTestDataId() != null, "Classification needs test data.");

        var experiment = new Experiment();
        experiment.setId(IdGenerator.instanceId());
        experiment.setStatus(Experiment.Status.RUNNING);
        experiment.setStarted(LocalDateTime.now());
        experiment.setInstanceId(request.getInstanceId());
        experiment.setWorkers((int) instanceFacade.addresses(InstanceFacade.AddressRequest.of(request.getInstanceId()))
                .stream()
                .filter(InstanceAddrDto::isWorker)
                .count());
        experiment.setAlgorithmId(request.getAlgorithmId());
        experiment.setAlgorithmName(algorithm.getAlgorithmName());
        experiment.setAlgorithmType(algorithm.getAlgorithmType());
        experiment.setTrainDataId(request.getTrainDataId());
        experiment.setTrainDataName(dataName(request.getTrainDataId()));
        if (request.getTestDataId() != null) {
            experiment.setTestDataId(request.getTestDataId());
            experiment.setTestDataName(dataName(request.getTestDataId()));
        }
        experiment.setParams(request.getParams());
        experiment.setRuns(request.getRuns());
        experiment.setSeed(request.getSeed());
        experiment.setPartitionings(request.getPartitionings()
                .stream()
                .map(ExperimentRunner::describe)
                .toList());
        return experiment;
    }

    private static Experiment.Partitioning describe(ExperimentRequest.Partitioning request) {
        var partitioning = new Experiment.Partitioning();
        partitioning.setCode(request.getCode());
        partitioning.setName(request.getName());
        partitioning.setStrategy(request.getStrategy());
        partitioning.setStrategyParams(request.getStrategyParams());
        partitioning.setDistanceFunction(request.getDistanceFunction());
        return partitioning;
    }

    private String dataName(String dataId) {
        return dataFacade.description(DataFacade.DescriptionRequest.of(dataId))
                .getOriginalName();
    }

    private Experiment nextOn(String instanceId) {
        return queue.stream()
                .filter(e -> e.getInstanceId()
                        .equals(instanceId))
                .findFirst()
                .orElse(null);
    }

    private boolean isOccupied(String instanceId) {
        return isBusy(instanceId) || executionFacade.isRunningOn(instanceId);
    }

    private void awaitTurn(Experiment experiment) {
        Instant lastAnswer = Instant.now();
        while (experiment.getStatus() == Experiment.Status.QUEUED) {
            checkStopped(experiment);
            if (!exists(experiment.getInstanceId())) {
                throw new IllegalStateException("The instance was removed before this experiment started.");
            }
            try {
                if (begin(experiment)) {
                    return;
                }
                lastAnswer = Instant.now();
            } catch (RuntimeException e) {
                if (lastAnswer.plus(NO_ANSWER_LIMIT)
                        .isBefore(Instant.now())) {
                    throw e;
                }
            }
            pause();
        }
    }

    private synchronized boolean begin(Experiment experiment) {
        if (nextOn(experiment.getInstanceId()) != experiment || isOccupied(experiment.getInstanceId())) {
            return false;
        }
        ExperimentSetup before = experiment.getSetup();
        ExperimentSetup now = setups.record(experiment);
        synchronized (experiment) {
            if (experiment.getStatus() == Experiment.Status.QUEUED) {
                experiment.setSetup(now);
                experiment.setStarted(LocalDateTime.now());
                experiment.setStatus(Experiment.Status.RUNNING);
                save(experiment);
            }
        }
        queue.remove(experiment);
        setups.removeFiles(before, experiments.values());
        return true;
    }

    private void run(Experiment experiment) {
        try {
            awaitTurn(experiment);
            checkStopped(experiment);
            algorithmFacade.broadcast(AlgorithmFacade.BroadcastRequest.builder()
                    .instanceId(experiment.getInstanceId())
                    .algorithmId(experiment.getAlgorithmId())
                    .build());
            String distanceFunctionId = experiment.getParams()
                    .get(ExperimentSetups.DISTANCE_FUNCTION_ID);
            if (distanceFunctionId != null) {
                distanceFunctionFacade.broadcast(DistanceFunctionFacade.BroadcastRequest.builder()
                        .instanceId(experiment.getInstanceId())
                        .distanceFunctionId(distanceFunctionId)
                        .build());
            }
            if (experiment.getTestDataId() != null) {
                dataFacade.scatter(DataFacade.ScatterRequest.builder()
                        .instanceId(experiment.getInstanceId())
                        .dataId(experiment.getTestDataId())
                        .strategy("uniform")
                        .typeCode("test")
                        .seed(experiment.getSeed())
                        .build());
            }
            for (var partitioning : experiment.getPartitionings()) {
                checkStopped(experiment);
                run(experiment, partitioning);
            }
            finish(experiment, Experiment.Status.FINISHED, null);
        } catch (StoppedException e) {
            finish(experiment, Experiment.Status.STOPPED, e.getMessage());
        } catch (Exception e) {
            log.error("Experiment '{}' failed.", experiment.getId(), e);
            finish(experiment, Experiment.Status.FAILED, messageOf(e));
        } finally {
            queue.remove(experiment);
            stopReasons.remove(experiment.getId());
        }
    }

    private void run(Experiment experiment, Experiment.Partitioning partitioning) {
        try {
            scatter(experiment, partitioning);
        } catch (Exception e) {
            log.warn("Partitioning '{}' failed.", partitioning.getCode(), e);
            update(experiment, () -> partitioning.setMessage(messageOf(e)));
            checkInstance(experiment);
            return;
        }
        for (int i = 0; i < experiment.getRuns(); ++i) {
            checkStopped(experiment);
            run(experiment, partitioning, i);
        }
    }

    private void scatter(Experiment experiment, Experiment.Partitioning partitioning) {
        dataFacade.scatter(DataFacade.ScatterRequest.builder()
                .instanceId(experiment.getInstanceId())
                .dataId(experiment.getTrainDataId())
                .strategy(partitioning.getStrategy())
                .strategyParams(partitioning.getStrategyParams())
                .distanceFunction(partitioning.getDistanceFunction())
                .typeCode("train")
                .seed(experiment.getSeed())
                .build());
        String scatter = instanceFacade.dataScatter(
                InstanceFacade.DataScatterRequest.of(experiment.getInstanceId(), experiment.getTrainDataId()));
        Map<String, Map<String, Long>> labelCounts = Json.FILE.convertValue(
                Json.FILE.readTree(scatter).get("labelCounts"), new TypeReference<>() {
                });
        update(experiment, () -> partitioning.setLabelCounts(labelCounts));
    }

    private void run(Experiment experiment, Experiment.Partitioning partitioning, int number) {
        Map<String, String> params = new HashMap<>(experiment.getParams());
        params.computeIfPresent(SEED, (name, seed) -> String.valueOf(Long.parseLong(seed) + number));

        var run = new Experiment.Run();
        run.setSeed(params.get(SEED));
        run.setStatus("STARTED");
        run.setStarted(LocalDateTime.now());
        update(experiment, () -> partitioning.getRuns().add(run));
        try {
            String executionId = executionFacade.start(ExecutionFacade.StartRequest.builder()
                    .instanceId(experiment.getInstanceId())
                    .algorithmId(experiment.getAlgorithmId())
                    .trainDataId(experiment.getTrainDataId())
                    .testDataId(experiment.getTestDataId())
                    .executionParams(params)
                    .build());
            update(experiment, () -> run.setExecutionId(executionId));

            ExecutionDescDto execution = waitFor(experiment, executionId);
            if ("FINISHED".equals(execution.getStatus())) {
                measure(experiment, run);
            } else {
                complete(experiment, run, execution.getStatus(), execution.getMessage());
            }
        } catch (StoppedException e) {
            complete(experiment, run, "STOPPED", null);
            throw e;
        } catch (Exception e) {
            log.warn("Run '{}' of experiment '{}' failed.", run.getExecutionId(), experiment.getId(), e);
            complete(experiment, run, "FAILED", messageOf(e));
            checkInstance(experiment);
        }
    }

    private ExecutionDescDto waitFor(Experiment experiment, String executionId) {
        var request = ExecutionFacade.StatusRequest.of(executionId);
        Instant lastAnswer = Instant.now();
        while (true) {
            try {
                ExecutionDescDto execution = executionFacade.status(request);
                lastAnswer = Instant.now();
                if (COMPLETED.contains(execution.getStatus())) {
                    return execution;
                }
            } catch (RuntimeException e) {
                boolean late = lastAnswer.plus(NO_ANSWER_LIMIT)
                        .isBefore(Instant.now());
                if (late || !exists(experiment.getInstanceId())) {
                    throw e;
                }
            }
            if (stopReasons.containsKey(experiment.getId())) {
                stopExecution(executionId);
                checkStopped(experiment);
            }
            pause();
        }
    }

    private void measure(Experiment experiment, Experiment.Run run) {
        String executionId = run.getExecutionId();
        boolean clustering = MiningMethod.MethodType.CLUSTERING.equals(experiment.getAlgorithmType());
        resultsFacade.collectResults(ExecutionResultsFacade.CollectResultsRequest.of(executionId));
        var metrics = validationFacade.validate(ValidationResultsFacade.ValidateRequest.builder()
                .executionId(executionId)
                .metrics(clustering
                        ? new String[]{Metrics.ADJUSTED_RAND_INDEX}
                        : new String[]{Metrics.ACCURACY, Metrics.PRECISION, Metrics.RECALL, Metrics.F_MEASURE})
                .build());
        var stats = resultsFacade.stats(ExecutionResultsFacade.StatsRequest.of(executionId));
        update(experiment, () -> {
            run.setMetrics(metrics.getMetrics());
            run.setProcessingTime(stats.getTime().getDdmTotalProcessing());
            run.setTrainingTime(stats.getTime().getDdmTotalTrainingProcessing());
            run.setLocalBytes((long) stats.getTransfer().getLocalBytes());
            run.setGlobalBytes((long) stats.getTransfer().getGlobalBytes());
            run.setTrainingBytes((long) stats.getData().getTrainingBytes());
            run.setStatus("FINISHED");
            run.setStopped(LocalDateTime.now());
        });
    }

    private void complete(Experiment experiment, Experiment.Run run, String status, String message) {
        update(experiment, () -> {
            run.setStatus(status);
            run.setMessage(message);
            run.setStopped(LocalDateTime.now());
        });
    }

    private void stopExecution(String executionId) {
        try {
            executionFacade.stop(ExecutionFacade.StopRequest.of(executionId));
        } catch (RuntimeException e) {
            log.warn("Execution '{}' could not be stopped.", executionId, e);
        }
    }

    private void checkStopped(Experiment experiment) {
        String reason = stopReasons.get(experiment.getId());
        if (reason != null) {
            throw new StoppedException(reason);
        }
    }

    private void checkInstance(Experiment experiment) {
        checkStopped(experiment);
        if (!exists(experiment.getInstanceId()) || !responds(experiment.getInstanceId())) {
            throw new IllegalStateException("The instance was removed or does not respond.");
        }
    }

    private boolean exists(String instanceId) {
        try {
            return !instanceFacade.addresses(InstanceFacade.AddressRequest.of(instanceId))
                    .isEmpty();
        } catch (RuntimeException e) {
            return false;
        }
    }

    private boolean responds(String instanceId) {
        try {
            return instanceFacade.status(InstanceFacade.StatusRequest.of(instanceId));
        } catch (RuntimeException e) {
            return false;
        }
    }

    private void finish(Experiment experiment, Experiment.Status status, String message) {
        synchronized (experiment) {
            if (!experiment.getStatus()
                    .isActive()) {
                return;
            }
            experiment.getPartitionings()
                    .stream()
                    .flatMap(partitioning -> partitioning.getRuns().stream())
                    .filter(run -> !COMPLETED.contains(run.getStatus()))
                    .forEach(run -> run.setStatus("STOPPED"));
            experiment.setMessage(message);
            experiment.setStopped(LocalDateTime.now());
            experiment.setStatus(status);
            save(experiment);
        }
    }

    private void update(Experiment experiment, Runnable change) {
        synchronized (experiment) {
            change.run();
            if (experiment.getStatus() == Experiment.Status.RUNNING) {
                save(experiment);
            }
        }
    }

    private void save(Experiment experiment) {
        try {
            storage.save(experiment);
        } catch (IOException e) {
            log.error("Experiment '{}' could not be saved.", experiment.getId(), e);
        }
    }

    private Experiment copy(Experiment experiment) {
        synchronized (experiment) {
            return Json.API.convertValue(experiment, Experiment.class);
        }
    }

    private Experiment find(String id) {
        return Optional.ofNullable(experiments.get(id))
                .orElseThrow(() -> new IllegalArgumentException("No experiment with id: " + id));
    }

    private void pause() {
        try {
            Thread.sleep(checkIntervalMillis);
        } catch (InterruptedException e) {
            throw new StoppedException("Interrupted.");
        }
    }

    private static String messageOf(Exception e) {
        return Objects.requireNonNullElse(e.getMessage(), e.toString());
    }

    private static class StoppedException extends RuntimeException {

        StoppedException(String reason) {
            super(reason);
        }
    }

}
