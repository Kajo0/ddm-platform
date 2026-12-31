package pl.edu.pw.ddm.platform.core.fixture;

import pl.edu.pw.ddm.platform.interfaces.algorithm.AlgorithmConfig;
import pl.edu.pw.ddm.platform.interfaces.algorithm.DdmPipeline;

public class FixtureUndescribedAlgorithm extends FixtureClustering implements AlgorithmConfig {

    @Override
    public DdmPipeline pipeline() {
        return null;
    }

}
