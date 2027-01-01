package pl.edu.pw.ddm.platform.interfaces;

/**
 * Limit of a numeric parameter, e.g. {@code >= 1}. The value is a number, one of the names below, the name of another
 * parameter as in {@code ${splits}}, or two of them with {@code -} or {@code /}, e.g. {@code 1 / ${splits}}.
 * A limit that cannot be calculated is not checked.
 */
public record ParamLimit(String relation, String value) {

    public static final String NODE_COUNT = "${node-count}";
    public static final String LABEL_COUNT = "${label-count}";
    public static final String SAMPLE_COUNT = "${sample-count}";

    public static ParamLimit atLeast(String value) {
        return new ParamLimit(">=", value);
    }

    public static ParamLimit above(String value) {
        return new ParamLimit(">", value);
    }

    public static ParamLimit atMost(String value) {
        return new ParamLimit("<=", value);
    }

    public static ParamLimit below(String value) {
        return new ParamLimit("<", value);
    }

}
