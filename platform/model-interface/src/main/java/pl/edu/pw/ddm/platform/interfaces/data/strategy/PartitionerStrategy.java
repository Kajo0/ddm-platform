package pl.edu.pw.ddm.platform.interfaces.data.strategy;

import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.Value;
import lombok.With;
import pl.edu.pw.ddm.platform.interfaces.ParamLimit;
import pl.edu.pw.ddm.platform.interfaces.data.DistanceFunction;

import java.io.IOException;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Random;

public interface PartitionerStrategy {

    String name();

    /**
     * What the nodes get, in one or two sentences
     */
    default String description() {
        return "";
    }

    /**
     * If samples of the same label differ between nodes, so label counts do not show the whole effect
     */
    default boolean changesFeatures() {
        return false;
    }

    default boolean usesDistanceFunction() {
        return false;
    }

    default Random prepareRandom(StrategyParameters strategyParameters) {
        if (strategyParameters.getSeed() != null) {
            return new Random(strategyParameters.getSeed());
        } else {
            return new Random();
        }
    }

    default List<CustomParamDesc> availableParameters() {
        return Collections.singletonList(CustomParamDesc.of("dummy", Void.class, "no desc provided"));
    }

    default String printAvailableParameters() {
        List<CustomParamDesc> params = availableParameters();
        if (params == null) {
            return "no params described";
        } else {
            StringBuilder str = new StringBuilder();
            for (CustomParamDesc param : params) {
                str.append(param.key);
                str.append(" [");
                str.append(param.type.getSimpleName());
                if (param.defaultValue != null) {
                    str.append(", default=");
                    str.append(param.defaultValue);
                }
                str.append("]: ");
                str.append(param.desc);
                Arrays.stream(param.options)
                        .forEach(o -> str.append(System.lineSeparator())
                                .append("  - ")
                                .append(o));
                str.append(System.lineSeparator());
            }
            return str.toString();
        }
    }

    List<Path> partition(DataDesc dataDesc,
                         StrategyParameters parameters,
                         PartitionFileCreator partitionFileCreator) throws IOException;

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor(access = AccessLevel.PRIVATE)
    class StrategyParameters {

        private Long seed;
        private int partitions;
        private DistanceFunction distanceFunction;
        private String customParams;
    }

    @Value
    @With(AccessLevel.PRIVATE)
    class CustomParamDesc {

        /**
         * Start value: one of the labels in the dataset
         */
        public static final String ANY_LABEL = "${any-label}";

        /**
         * Start value: one of the numeric attributes, counted from 0 without the id and the label
         */
        public static final String ATTRIBUTE = "${attribute}";

        public static CustomParamDesc of(String key, Class<?> type, String desc, String... options) {
            return new CustomParamDesc(key, type, desc, options, null, null, false, List.of(), List.of());
        }

        public CustomParamDesc defaultsTo(String value) {
            return withDefaultValue(value);
        }

        /**
         * Value to fill in for a new partitioning. A parameter without it is optional.
         */
        public CustomParamDesc startWith(String value) {
            return withStartValue(value);
        }

        /**
         * The options are all allowed values. Without it they are only examples.
         */
        public CustomParamDesc onlyListed() {
            return withOnlyListed(true);
        }

        /**
         * Limits that every number has to meet
         */
        public CustomParamDesc within(ParamLimit... limits) {
            return withLimits(List.of(limits));
        }

        /**
         * Values with a special meaning, allowed outside the limits
         */
        public CustomParamDesc alsoAllowing(String... values) {
            return withSpecialValues(List.of(values));
        }

        String key;
        Class<?> type;
        String desc;
        String[] options;
        String defaultValue;
        String startValue;
        boolean onlyListed;
        List<ParamLimit> limits;
        List<String> specialValues;
    }

    @Data
    class DataDesc {

        private String id;
        private String originalName;
        private String type;
        private Long sizeInBytes;
        private Long numberOfSamples;
        private String separator;
        private Integer idIndex;
        private Integer labelIndex;
        private Integer attributesAmount;
        private String[] colTypes;
        private List<String> filesLocations;
        private List<Long> sizesInBytes;
        private List<Long> numbersOfSamples;
    }

}
