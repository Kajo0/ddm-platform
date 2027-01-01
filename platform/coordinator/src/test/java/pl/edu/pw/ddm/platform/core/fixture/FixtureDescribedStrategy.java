package pl.edu.pw.ddm.platform.core.fixture;

import java.nio.file.Path;
import java.util.List;

import pl.edu.pw.ddm.platform.interfaces.ParamLimit;
import pl.edu.pw.ddm.platform.interfaces.data.strategy.PartitionFileCreator;
import pl.edu.pw.ddm.platform.interfaces.data.strategy.PartitionerStrategy;

public class FixtureDescribedStrategy implements PartitionerStrategy {

    @Override
    public String name() {
        return "fixture-strategy";
    }

    @Override
    public List<Path> partition(DataDesc dataDesc, StrategyParameters parameters, PartitionFileCreator fileCreator) {
        return List.of();
    }

    @Override
    public String description() {
        return "Splits the data.";
    }

    @Override
    public boolean usesDistanceFunction() {
        return true;
    }

    @Override
    public boolean changesFeatures() {
        return true;
    }

    @Override
    public List<CustomParamDesc> availableParameters() {
        return List.of(CustomParamDesc.of("share", Double.class, "Share of the data", "0.7 - most of it")
                .defaultsTo("0.5")
                .within(ParamLimit.above("0"), ParamLimit.below(ParamLimit.NODE_COUNT))
                .startWith("0.7"));
    }

}
