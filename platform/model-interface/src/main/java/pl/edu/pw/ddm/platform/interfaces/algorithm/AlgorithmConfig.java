package pl.edu.pw.ddm.platform.interfaces.algorithm;

import lombok.AccessLevel;
import lombok.Value;
import lombok.With;
import pl.edu.pw.ddm.platform.interfaces.ParamLimit;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

public interface AlgorithmConfig {

    DdmPipeline pipeline();

    /**
     * What the algorithm does, in one or two sentences
     */
    default String description() {
        return "";
    }

    /**
     * If the algorithm works only with numerical data
     */
    default boolean onlyNumerical() {
        return false;
    }

    /**
     * If the algorithm works only with nominal data
     */
    default boolean onlyNominal() {
        return false;
    }

    /**
     * If the algorithm works only with labels that are numbers
     */
    default boolean onlyNumericLabels() {
        return false;
    }

    /**
     * If the algorithm works only on single node - non-distributed implementation
     */
    default boolean onlySingleNode() {
        return false;
    }

    /**
     * List of available parameters used by the algorithm with description
     */
    default List<CustomParamDesc> availableParameters() {
        return Collections.singletonList(CustomParamDesc.of("dummy", Void.class, null, "no desc provided"));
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
                str.append(", default=");
                str.append(param.defaultValue);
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

    @Value
    @With(AccessLevel.PRIVATE)
    class CustomParamDesc {

        /**
         * Start value: number of labels in the training data
         */
        public static final String LABEL_COUNT = "${label-count}";

        /**
         * Start value: a new random number
         */
        public static final String RANDOM_SEED = "${random-seed}";

        public static CustomParamDesc of(String key,
                                         Class<?> type,
                                         String defaultValue,
                                         String desc,
                                         String... options) {
            return new CustomParamDesc(key, type, defaultValue, desc, options, null, false, List.of(), List.of());
        }

        /**
         * Value to fill in for a new run. A parameter without it is optional.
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
        String defaultValue;
        String desc;
        String[] options;
        String startValue;
        boolean onlyListed;
        List<ParamLimit> limits;
        List<String> specialValues;
    }

}
