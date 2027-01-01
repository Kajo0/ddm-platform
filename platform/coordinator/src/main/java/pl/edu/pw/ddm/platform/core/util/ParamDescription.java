package pl.edu.pw.ddm.platform.core.util;

import java.util.Arrays;
import java.util.List;

import pl.edu.pw.ddm.platform.interfaces.ParamLimit;
import pl.edu.pw.ddm.platform.interfaces.algorithm.AlgorithmConfig;
import pl.edu.pw.ddm.platform.interfaces.data.strategy.PartitionerStrategy;

public record ParamDescription(String name, String type, String defaultValue, String startValue, String description,
                               List<Value> values, boolean onlyListed, List<ParamLimit> limits,
                               List<String> specialValues) {

    private static final String MEANING_SEPARATOR = " - ";
    private static final List<Value> YES_NO = List.of(new Value("true", null), new Value("false", null));

    public record Value(String value, String meaning) {

        static Value of(String option) {
            String[] parts = option.split(MEANING_SEPARATOR, 2);
            return new Value(parts[0].trim(), parts.length > 1 ? parts[1].trim() : null);
        }
    }

    /**
     * @return null when the algorithm does not describe its parameters
     */
    public static List<ParamDescription> of(AlgorithmConfig config) {
        var params = config.availableParameters();
        if (params == null || params.stream().anyMatch(p -> p.getType() == Void.class)) {
            return null;
        }
        return params.stream()
                .map(p -> of(p.getKey(), p.getType(), p.getDefaultValue(), p.getStartValue(), p.getDesc(),
                        p.getOptions(), p.isOnlyListed(), p.getLimits(), p.getSpecialValues()))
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
                .map(p -> of(p.getKey(), p.getType(), p.getDefaultValue(), p.getStartValue(), p.getDesc(),
                        p.getOptions(), p.isOnlyListed(), p.getLimits(), p.getSpecialValues()))
                .toList();
    }

    private static ParamDescription of(String name, Class<?> type, String defaultValue, String startValue,
                                       String description, String[] options, boolean onlyListed,
                                       List<ParamLimit> limits, List<String> specialValues) {
        boolean yesNo = type == Boolean.class && options.length == 0;
        var values = yesNo ? YES_NO : Arrays.stream(options).map(Value::of).toList();
        return new ParamDescription(name, type.getSimpleName(), defaultValue, startValue, description, values,
                yesNo || onlyListed, limits, specialValues);
    }

}
