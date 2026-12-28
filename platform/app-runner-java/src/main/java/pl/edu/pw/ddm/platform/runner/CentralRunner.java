package pl.edu.pw.ddm.platform.runner;

import java.io.IOException;
import java.io.Serializable;
import java.net.URI;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.stream.IntStream;

import lombok.SneakyThrows;
import pl.edu.pw.ddm.platform.interfaces.algorithm.DdmPipeline;
import pl.edu.pw.ddm.platform.interfaces.model.LocalModel;
import pl.edu.pw.ddm.platform.runner.models.GlobalMethodModelWrapper;
import pl.edu.pw.ddm.platform.runner.models.ModelWrapper;
import pl.edu.pw.ddm.platform.runner.models.TimeStatistics;
import pl.edu.pw.ddm.platform.runner.transport.HttpWorkerTransport;
import pl.edu.pw.ddm.platform.runner.transport.StageKind;
import pl.edu.pw.ddm.platform.runner.transport.StageTask;
import pl.edu.pw.ddm.platform.runner.transport.WorkerTransport;
import pl.edu.pw.ddm.platform.runner.utils.CentralDdmSummarizer;
import pl.edu.pw.ddm.platform.runner.utils.ExecutionStatisticsPersister;
import pl.edu.pw.ddm.platform.runner.utils.ExecutionStatusPersister;

public final class CentralRunner {

    private final JsonArgsDto args;
    private final InitParamsDto initParams;
    private final ExecutionStatusPersister statusPersister;
    private final WorkerTransport transport;

    private List<ModelWrapper> localModels;
    private ModelWrapper globalModel;

    private CentralDdmSummarizer summarizer;
    private boolean failed;

    public CentralRunner(JsonArgsDto args, WorkerTransport transport) {
        this.args = args;
        this.transport = transport;
        this.initParams = CentralRunner.createInitParams(args);
        printRunConfig();

        this.statusPersister = ExecutionStatusPersister.of(initParams.getExecutionPath(), initParams.getExecutionId());
        this.statusPersister.init(initParams.getExecutionId());
    }

    // TODO think if not remove or sth and log.info it
    private void printRunConfig() {
        System.out.println("------------------------------------------------------------------------");
        System.out.println("-             CentralRunner CONFIG                                     -");
        System.out.println("------------------------------------------------------------------------");
        System.out.println("  masterNode                  = " + args.getMasterNode());
        System.out.println("  workerNodes                 = " + args.getWorkerNodes());
        System.out.println("  algorithmId                 = " + args.getAlgorithmId());
        System.out.println("  algorithmPackageName        = " + args.getAlgorithmPackageName());
        System.out.println("  pipeline                    = " + args.getPipeline());
        System.out.println("  executionPath               = " + args.getExecutionPath());
        System.out.println("  datasetsPath                = " + args.getDatasetsPath());
        System.out.println("  trainDataId                 = " + args.getTrainDataId());
        System.out.println("  testDataId                  = " + args.getTestDataId());
        System.out.println("  executionId                 = " + args.getExecutionId());
        System.out.println("  distanceFunctionName        = " + args.getDistanceFunctionName());
        System.out.println("  distanceFunctionPackageName = " + args.getDistanceFunctionPackageName());
        System.out.println("  executionParams             = " + args.getExecutionParams());
        System.out.println("------------------------------------------------------------------------");
    }

    public static void main(String[] args) throws IOException {
        // TODO args with num dataId and maybe start parameters
        if (args.length != 1) {
            System.err.println("No json arg provided.");
            System.exit(1);
        }

        var dto = JsonArgsDto.fromJson(args[0]);
        var agents = dto.getWorkerNodes()
                .stream()
                .map(node -> URI.create("http://" + node))
                .toList();
        var transport = new HttpWorkerTransport(agents, dto.getExecutionId(), dto.getCpuCount(), dto.getMemoryInGb());
        var runner = new CentralRunner(dto, transport);
        runner.run();
        System.exit(runner.failed ? 1 : 0);
    }

    public void run() {
        try {
            transport.start(args.getWorkerJars()
                    .stream()
                    .map(Path::of)
                    .toList());
            runInternal();
        } catch (Throwable e) {
            failed = true;
            System.err.println("Exception occurred: " + e);
            e.printStackTrace();
            statusPersister.error(e.toString());
        } finally {
            transport.close();
        }
    }

    private void runInternal() {
        // TODO send clear ID to every agent
        statusPersister.started();

        TimeStatistics stats = new TimeStatistics();
        TimeStatistics trainingStats = new TimeStatistics();
        TimeStatistics validationStats = new TimeStatistics();
        summarizer = new CentralDdmSummarizer(args.getMasterNode(), args.getWorkerNodes(), stats, trainingStats, validationStats);

        stats.setStart(LocalDateTime.now());
        trainingStats.setStart(LocalDateTime.now());
        args.pipeline()
                .getStages()
                .forEach(this::processStage);
        trainingStats.setEnd(LocalDateTime.now());

        statusPersister.validate();

        validationStats.setStart(LocalDateTime.now());
        List<ModelWrapper> acks = executeMethod();
        validationStats.setEnd(LocalDateTime.now());

        summarizer.setExecutionAcks(acks);
        stats.setEnd(LocalDateTime.now());

        statusPersister.summarize();
        ExecutionStatisticsPersister.save(initParams.getExecutionPath(), summarizer.prepareStats(), initParams.getExecutionId());
        summarizer.printModelsSummary()
                .printDispersionSummary()
                .printTimeSummary()
                .printTransferSummary()
                .printAvgDataSizeSummary()
                .printCustomMetricsSummary();

        statusPersister.finish();
    }

    private void processStage(DdmPipeline.ProcessingStage processingStage) {
        DdmPipeline.Stage stage = processingStage.getStage();

        switch (stage) {
            case LOCAL: {
                statusPersister.processLocal();
                localModels = processLocal(processingStage);
                summarizer.addLocalModels(localModels);
                return;
            }
            case GLOBAL: {
                statusPersister.processGlobal();
                globalModel = processGlobal(processingStage);
                summarizer.addGlobalModel(globalModel);
                return;
            }
            case LOCAL_REPEAT: {
                statusPersister.repeatLocal();
                localModels = repeatLocal(processingStage);
                summarizer.addLocalModels(localModels);
                return;
            }
            case GLOBAL_UPDATE: {
                statusPersister.updateGlobal();
                // global model is method wrapped into model
                globalModel = updateGlobal(processingStage);
                summarizer.addGlobalModel(globalModel);
                return;
            }
            case LOCAL_UPDATE: {
                statusPersister.updateLocal();
                localModels = updateLocal(processingStage);
                summarizer.addLocalModels(localModels);
                return;
            }
            default:
                throw new UnsupportedOperationException("Unknown DDM pipeline processing stage");
        }
    }

    private List<ModelWrapper> processLocal(DdmPipeline.ProcessingStage processingStage) {
        return onEveryNode(StageKind.LOCAL, processingStage, null);
    }

    @SneakyThrows
    private ModelWrapper processGlobal(DdmPipeline.ProcessingStage processingStage) {
        var runner = new GlobalProcessRunner(initParams, processingStage.processor(), processingStage.getStageIndex());
        return whileWorkersAlive(() -> runner.run(lastLocalModels()));
    }

    private List<ModelWrapper> repeatLocal(DdmPipeline.ProcessingStage processingStage) {
        return onEveryNode(StageKind.LOCAL_REPEAT, processingStage, globalModel.getGlobalModel());
    }

    private List<ModelWrapper> updateLocal(DdmPipeline.ProcessingStage processingStage) {
        var model = globalModel == null ? null : globalModel.getGlobalModel();
        return onEveryNode(StageKind.LOCAL_UPDATE, processingStage, model);
    }

    @SneakyThrows
    private ModelWrapper updateGlobal(DdmPipeline.ProcessingStage processingStage) {
        var runner = new GlobalUpdateRunner(initParams, processingStage.processor(), processingStage.getStageIndex());
        ModelWrapper model = whileWorkersAlive(() -> runner.run(lastLocalModels()));

        // resend mining method to local nodes
        onEveryNode(StageKind.COLLECT_METHOD, null, model.getMiningMethod());

        return ModelWrapper.global(GlobalMethodModelWrapper.of(model.getMiningMethod()), null);
    }

    private ModelWrapper whileWorkersAlive(Callable<ModelWrapper> stage) throws Throwable {
        var result = new CompletableFuture<ModelWrapper>();
        transport.failure().whenComplete((nothing, error) -> result.completeExceptionally(error));
        Thread.ofPlatform()
                .daemon()
                .start(() -> {
                    try {
                        result.complete(stage.call());
                    } catch (Throwable e) {
                        result.completeExceptionally(e);
                    }
                });
        try {
            return result.get();
        } catch (ExecutionException e) {
            throw e.getCause();
        }
    }

    private List<ModelWrapper> executeMethod() {
        return onEveryNode(StageKind.EXECUTE, null, null);
    }

    private List<LocalModel> lastLocalModels() {
        return localModels.stream()
                .map(ModelWrapper::getLocalModel)
                .toList();
    }

    private List<ModelWrapper> onEveryNode(StageKind kind, DdmPipeline.ProcessingStage stage, Serializable input) {
        var processor = stage == null ? null : stage.getProcessorClassName();
        var index = stage == null ? 0 : stage.getStageIndex();
        return transport.runAll(IntStream.range(0, transport.size())
                .mapToObj(node -> new StageTask(kind, processor, index, node, initParams, input))
                .toList());
    }

    private static InitParamsDto createInitParams(JsonArgsDto args) {
        return InitParamsDto.builder()
                .executionPath(args.getExecutionPath())
                .datasetsPath(args.getDatasetsPath())
                .trainDataId(args.getTrainDataId())
                .testDataId(args.getTestDataId())
                .executionId(args.getExecutionId())
                .algorithmPackageName(args.getAlgorithmPackageName())
                .distanceFunctionName(args.getDistanceFunctionName())
                .distanceFunctionPackageName(args.getDistanceFunctionPackageName())
                .executionParams(args.getExecutionParams())
                .build();
    }

}
