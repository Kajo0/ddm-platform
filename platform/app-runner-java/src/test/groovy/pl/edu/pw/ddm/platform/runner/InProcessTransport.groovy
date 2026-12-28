package pl.edu.pw.ddm.platform.runner

import pl.edu.pw.ddm.platform.runner.models.ModelWrapper
import pl.edu.pw.ddm.platform.runner.transport.StageFailedException
import pl.edu.pw.ddm.platform.runner.transport.StageTask
import pl.edu.pw.ddm.platform.runner.transport.WorkerTransport
import pl.edu.pw.ddm.platform.runner.worker.StageExecutor

import java.nio.file.Path
import java.util.concurrent.CompletableFuture

class InProcessTransport implements WorkerTransport {

    private final Path datasets
    final CompletableFuture<Void> failure = new CompletableFuture<>()
    boolean closed

    InProcessTransport(Path datasets) {
        this.datasets = datasets
    }

    @Override
    int size() {
        3
    }

    @Override
    void start(List<Path> jars) {
    }

    @Override
    List<ModelWrapper> runAll(List<StageTask> tasks) {
        tasks.collect { task ->
            def init = task.init().toBuilder().datasetsPath(datasets.resolve("node-${task.nodeIndex()}").toString()).build()
            def local = new StageTask(task.kind(), task.processorClassName(), task.stageIndex(), task.nodeIndex(),
                    init, task.input())
            try {
                new StageExecutor("node-${task.nodeIndex()}").execute(local)
            } catch (Throwable e) {
                throw new StageFailedException(task.nodeIndex(), "node-${task.nodeIndex()}", e.toString())
            }
        }
    }

    @Override
    CompletableFuture<Void> failure() {
        failure
    }

    @Override
    void close() {
        closed = true
    }

}
