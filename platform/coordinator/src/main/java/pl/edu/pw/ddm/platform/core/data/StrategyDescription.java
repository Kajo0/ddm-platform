package pl.edu.pw.ddm.platform.core.data;

import java.util.List;

import pl.edu.pw.ddm.platform.core.util.ParamDescription;
import pl.edu.pw.ddm.platform.interfaces.data.strategy.PartitionerStrategy;

record StrategyDescription(String packageName, String strategyName, String description,
                           List<ParamDescription> parameters, boolean changesFeatures, boolean usesDistanceFunction) {

    static StrategyDescription of(PartitionerStrategy strategy) {
        return new StrategyDescription(strategy.getClass().getPackageName(), strategy.name(), strategy.description(),
                ParamDescription.of(strategy), strategy.changesFeatures(), strategy.usesDistanceFunction());
    }

}
