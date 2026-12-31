package pl.edu.pw.ddm.platform.core.fixture;

import java.nio.file.Path;
import java.util.List;

import pl.edu.pw.ddm.platform.interfaces.data.strategy.PartitionFileCreator;
import pl.edu.pw.ddm.platform.interfaces.data.strategy.PartitionerStrategy;

public class FixtureUndescribedStrategy implements PartitionerStrategy {

    @Override
    public String name() {
        return "fixture-strategy";
    }

    @Override
    public List<Path> partition(DataDesc dataDesc, StrategyParameters parameters, PartitionFileCreator fileCreator) {
        return List.of();
    }

}
