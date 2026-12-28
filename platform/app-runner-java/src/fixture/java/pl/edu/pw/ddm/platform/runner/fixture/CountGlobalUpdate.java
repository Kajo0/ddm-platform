package pl.edu.pw.ddm.platform.runner.fixture;

import java.util.Collection;

import pl.edu.pw.ddm.platform.interfaces.algorithm.central.GlobalUpdater;
import pl.edu.pw.ddm.platform.interfaces.data.ParamProvider;

public class CountGlobalUpdate implements GlobalUpdater<Count, TotalClustering> {

    @Override
    public TotalClustering updateGlobal(Collection<Count> localModels, ParamProvider paramProvider) {
        return new TotalClustering(localModels.stream().mapToInt(Count::value).sum());
    }

}
