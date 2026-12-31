package pl.edu.pw.ddm.platform.core.util;

import java.util.List;

import pl.edu.pw.ddm.platform.interfaces.algorithm.AlgorithmConfig;
import pl.edu.pw.ddm.platform.interfaces.data.strategy.PartitionerStrategy;

public record ParamDescription(String name, String type, String defaultValue, String startValue, String description,
                               List<String> examples) {

    /**
     * @return null when the algorithm does not describe its parameters
     */
    public static List<ParamDescription> of(AlgorithmConfig config) {
        var params = config.availableParameters();
        if (params == null || params.stream().anyMatch(p -> p.getType() == Void.class)) {
            return null;
        }
        return params.stream()
                .map(p -> new ParamDescription(p.getKey(), p.getType().getSimpleName(), p.getDefaultValue(),
                        p.getStartValue(), p.getDesc(), List.of(p.getOptions())))
                .toList();
    }

    /**
     * @return null when the strategy does not describe its parameters
     */
    public static List<ParamDescription> of(PartitionerStrategy strategy) {
        var params = strategy.availableParameters();
        if (params == null || params.stream().anyMatch(p -> p.getType() == Void.class)) {
            return null;
        }
        return params.stream()
                .map(p -> new ParamDescription(p.getKey(), p.getType().getSimpleName(), p.getDefaultValue(),
                        p.getStartValue(), p.getDesc(), List.of(p.getOptions())))
                .toList();
    }

}
