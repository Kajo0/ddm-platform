package pl.edu.pw.ddm.platform.core.experiment;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import lombok.Data;

@Data
public class Experiment {

    private String id;
    private Status status;
    private String message;
    private LocalDateTime started;
    private LocalDateTime stopped;

    private String instanceId;
    private int workers;
    private ExperimentSetup setup;
    private String algorithmId;
    private String algorithmName;
    private String algorithmType;
    private String trainDataId;
    private String trainDataName;
    private String testDataId;
    private String testDataName;
    private Map<String, String> params;
    private int runs;
    private Long seed;
    private List<Partitioning> partitionings = new ArrayList<>();

    public enum Status {
        QUEUED, RUNNING, FINISHED, STOPPED, FAILED;

        boolean isActive() {
            return this == QUEUED || this == RUNNING;
        }
    }

    @Data
    public static class Partitioning {

        private String code;
        private String name;
        private String strategy;
        private String strategyParams;
        private String distanceFunction;
        private String message;
        private Map<String, Map<String, Long>> labelCounts;
        private List<Run> runs = new ArrayList<>();
    }

    @Data
    public static class Run {

        private String executionId;
        private String seed;
        private String status;
        private String message;
        private LocalDateTime started;
        private LocalDateTime stopped;
        private Map<String, Double> metrics;
        private Long processingTime;
        private Long trainingTime;
        private Long localBytes;
        private Long globalBytes;
        private Long trainingBytes;
    }

}
