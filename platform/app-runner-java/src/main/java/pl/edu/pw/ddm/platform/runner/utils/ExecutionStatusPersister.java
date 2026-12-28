package pl.edu.pw.ddm.platform.runner.utils;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.time.LocalDateTime;
import java.util.List;

import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.Singular;
import lombok.SneakyThrows;

@AllArgsConstructor(staticName = "of")
public class ExecutionStatusPersister {
    private final static String FILE = ControlFileNames.STATUS;

    private final String executionPath;
    private final String executionId;

    public void init(String appId) {
        ExecutionStatus status = ExecutionStatus.builder()
                .appId(appId)
                .startTime(LocalDateTime.now())
                .lastUpdate(LocalDateTime.now())
                .stage(ExecutionStage.INITIALIZING.code)
                .build();
        save(status);
    }

    // TODO handle errors somehow by catching it and rethrowing
    public void error(String msg) {
        ExecutionStatus status = load(executionId);
        status.setStage(ExecutionStage.ERROR.code);
        status.setMessage(msg);
        save(status);
    }

    public void started() {
        next(ExecutionStage.STARTED);
    }

    public void processLocal() {
        next(ExecutionStage.PROCESSING_LOCAL);
    }

    public void processGlobal() {
        next(ExecutionStage.PROCESSING_GLOBAL);
    }

    public void repeatLocal() {
        next(ExecutionStage.REPEATING_LOCAL);
    }

    public void updateLocal() {
        next(ExecutionStage.UPDATING_LOCAL);
    }

    public void updateGlobal() {
        next(ExecutionStage.UPDATING_GLOBAL);
    }

    public void validate() {
        next(ExecutionStage.VALIDATION);
    }

    public void summarize() {
        next(ExecutionStage.SUMMARIZING);
    }

    public void stop(String message) {
        ExecutionStatus status = load(executionId);
        status.next(ExecutionStage.STOPPED);
        status.setMessage(message);
        save(status);
    }

    public void finish() {
        next(ExecutionStage.FINISHED);
    }

    @SneakyThrows
    public ExecutionStatus load(String executionId) {
        Path path = Paths.get(executionPath, executionId, FILE);
        return Json.MAPPER.readValue(path.toFile(), ExecutionStatus.class);
    }

    private void next(ExecutionStage stage) {
        ExecutionStatus status = load(executionId);
        status.next(stage);
        save(status);
    }

    @SneakyThrows
    private void save(ExecutionStatus status) {
        Path path = Paths.get(executionPath, executionId, FILE);
        Files.createDirectories(path.getParent());
        Path temporary = path.resolveSibling(FILE + ".tmp");
        Files.write(temporary, Json.MAPPER.writeValueAsString(status).getBytes());
        Files.move(temporary, path, StandardCopyOption.ATOMIC_MOVE);
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ExecutionStatus {

        private String appId;
        private int stageIndex;
        private String stage;
        private String message;
        private LocalDateTime startTime;
        private LocalDateTime lastUpdate;

        @Singular("hist")
        private List<ExecutionEntry> history;

        void next(ExecutionStage nextStage) {
            history.add(ExecutionEntry.of(stage, lastUpdate, LocalDateTime.now()));
            stage = nextStage.code;
            lastUpdate = LocalDateTime.now();
            ++stageIndex;
        }
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor(staticName = "of")
    public static class ExecutionEntry {

        private String stage;
        private LocalDateTime start;
        private LocalDateTime stop;
    }

    @AllArgsConstructor(access = AccessLevel.PRIVATE)
    public enum ExecutionStage {
        INITIALIZING("INITIALIZING"),
        ERROR("ERROR"),
        STARTED("STARTED"),
        STOPPED("STOPPED"),
        PROCESSING_LOCAL("PROCESSING_LOCAL"),
        REPEATING_LOCAL("REPEATING_LOCAL"),
        PROCESSING_GLOBAL("PROCESSING_GLOBAL"),
        UPDATING_LOCAL("UPDATING_LOCAL"),
        UPDATING_GLOBAL("UPDATING_GLOBAL"),
        VALIDATION("VALIDATION"),
        SUMMARIZING("SUMMARIZING"),
        FINISHED("FINISHED");

        private final String code;
    }

}
