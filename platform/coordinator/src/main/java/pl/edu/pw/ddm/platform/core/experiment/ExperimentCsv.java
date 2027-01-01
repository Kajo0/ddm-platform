package pl.edu.pw.ddm.platform.core.experiment;

import java.io.StringWriter;
import java.util.Map;
import java.util.Optional;

import lombok.SneakyThrows;
import lombok.experimental.UtilityClass;
import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVPrinter;
import pl.edu.pw.ddm.platform.core.util.Json;

@UtilityClass
class ExperimentCsv {

    private final String[] HEADER = {"data", "nodes", "partitioning", "strategy", "strategyParams", "algorithm",
            "algorithmParams", "run", "seed", "status", "ARI", "accuracy", "f-measure", "recall", "precision",
            "ddmTotalProcessing", "ddmTotalTrainingProcessing", "localBytes", "globalBytes", "trainingBytes",
            "bytes ratio", "executionId", "message"};

    @SneakyThrows
    String write(Experiment experiment) {
        var text = new StringWriter();
        var format = CSVFormat.DEFAULT.builder()
                .setHeader(HEADER)
                .setRecordSeparator('\n')
                .get();
        String params = Json.API.writeValueAsString(experiment.getParams());
        try (var csv = new CSVPrinter(text, format)) {
            for (var partitioning : experiment.getPartitionings()) {
                int number = 1;
                for (var run : partitioning.getRuns()) {
                    Map<String, Double> metrics = Optional.ofNullable(run.getMetrics()).orElse(Map.of());
                    csv.printRecord(experiment.getTrainDataName(), experiment.getWorkers(), partitioning.getCode(),
                            partitioning.getStrategy(), partitioning.getStrategyParams(), experiment.getAlgorithmName(),
                            params, number++, run.getSeed(), run.getStatus(), metrics.get("ARI"),
                            metrics.get("accuracy"), metrics.get("f-measure"), metrics.get("recall"),
                            metrics.get("precision"), run.getProcessingTime(), run.getTrainingTime(),
                            run.getLocalBytes(), run.getGlobalBytes(), run.getTrainingBytes(), bytesRatio(run),
                            run.getExecutionId(), run.getMessage());
                }
            }
        }
        return text.toString();
    }

    private Double bytesRatio(Experiment.Run run) {
        if (run.getTrainingBytes() == null || run.getTrainingBytes() == 0) {
            return null;
        }
        return (double) (run.getLocalBytes() + run.getGlobalBytes()) / run.getTrainingBytes();
    }

}
