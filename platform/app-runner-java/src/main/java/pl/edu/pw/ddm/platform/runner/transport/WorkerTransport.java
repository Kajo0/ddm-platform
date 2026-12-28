package pl.edu.pw.ddm.platform.runner.transport;

import java.nio.file.Path;
import java.util.List;

import pl.edu.pw.ddm.platform.runner.models.ModelWrapper;

public interface WorkerTransport extends AutoCloseable {

    int size();

    void start(List<Path> jars);

    List<ModelWrapper> runAll(List<StageTask> tasks);

    @Override
    void close();

}
