package pl.edu.pw.ddm.platform.core.experiment;

import java.util.List;
import java.util.Map;

import lombok.Data;

@Data
public class ExperimentRequest {

    private String instanceId;
    private String algorithmId;
    private String trainDataId;
    private String testDataId;
    private Map<String, String> params = Map.of();
    private int runs;
    private Long seed;
    private List<Partitioning> partitionings = List.of();

    @Data
    public static class Partitioning {

        private String code;
        private String name;
        private String strategy;
        private String strategyParams;
        private String distanceFunction;
    }

}
