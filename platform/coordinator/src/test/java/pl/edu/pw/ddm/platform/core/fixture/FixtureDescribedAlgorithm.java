package pl.edu.pw.ddm.platform.core.fixture;

import java.util.List;

import pl.edu.pw.ddm.platform.interfaces.ParamLimit;
import pl.edu.pw.ddm.platform.interfaces.algorithm.AlgorithmConfig;
import pl.edu.pw.ddm.platform.interfaces.algorithm.DdmPipeline;

public class FixtureDescribedAlgorithm extends FixtureClustering implements AlgorithmConfig {

    @Override
    public DdmPipeline pipeline() {
        return null;
    }

    @Override
    public String description() {
        return "Finds groups.";
    }

    @Override
    public boolean onlyNumerical() {
        return true;
    }

    @Override
    public boolean onlyNumericLabels() {
        return true;
    }

    @Override
    public List<CustomParamDesc> availableParameters() {
        return List.of(
                CustomParamDesc.of("groups", Integer.class, null, "Number of groups", "3 - three groups")
                        .startWith(CustomParamDesc.LABEL_COUNT)
                        .within(ParamLimit.atLeast("1"))
                        .alsoAllowing("-1"),
                CustomParamDesc.of("epsilon", Double.class, "0.1", "Stop below this error"),
                CustomParamDesc.of("method", String.class, null, "First centroids",
                        "k-means++ - spread - over the data",
                        "Farthest first")
                        .onlyListed(),
                CustomParamDesc.of("debug", Boolean.class, "false", "Write more"));
    }

}
