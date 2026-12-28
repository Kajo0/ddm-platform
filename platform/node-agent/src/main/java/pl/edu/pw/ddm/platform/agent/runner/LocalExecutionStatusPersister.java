package pl.edu.pw.ddm.platform.agent.runner;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Set;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import pl.edu.pw.ddm.platform.runner.utils.ExecutionStatusPersister;

@Service
class LocalExecutionStatusPersister {

    private static final Set<String> COMPLETED = Set.of("FINISHED", "ERROR", "STOPPED");

    @Value("${paths.execution.path}")
    private String executionPath;

    @Value("${paths.execution.status-filename}")
    private String statusFilename;

    void stop(String executionId) {
        persister(executionId).stop("Stop on demand.");
    }

    boolean completed(String executionId) {
        try {
            return Files.exists(statusFile(executionId))
                    && COMPLETED.contains(ExecutionStatusPersister.of(executionPath, executionId)
                    .load(executionId)
                    .getStage());
        } catch (Exception e) {
            return false;
        }
    }

    boolean failUnlessCompleted(String executionId, String message) {
        var persister = persister(executionId);
        if (COMPLETED.contains(persister.load(executionId).getStage())) {
            return false;
        }
        persister.error(message);
        return true;
    }

    private ExecutionStatusPersister persister(String executionId) {
        var persister = ExecutionStatusPersister.of(executionPath, executionId);
        if (!readable(persister, executionId)) {
            persister.init(executionId);
        }
        return persister;
    }

    private boolean readable(ExecutionStatusPersister persister, String executionId) {
        try {
            return Files.exists(statusFile(executionId)) && persister.load(executionId) != null;
        } catch (Exception e) {
            return false;
        }
    }

    private Path statusFile(String executionId) {
        return Path.of(executionPath, executionId, statusFilename);
    }

}
