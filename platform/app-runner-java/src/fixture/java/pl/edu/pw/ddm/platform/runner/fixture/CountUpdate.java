package pl.edu.pw.ddm.platform.runner.fixture;

import pl.edu.pw.ddm.platform.interfaces.algorithm.central.LocalUpdater;
import pl.edu.pw.ddm.platform.interfaces.data.DataProvider;
import pl.edu.pw.ddm.platform.interfaces.data.ParamProvider;

public class CountUpdate implements LocalUpdater<Count, Count, TotalClustering> {

    @Override
    public TotalClustering updateLocal(Count local, Count global, DataProvider dataProvider, ParamProvider paramProvider) {
        return new TotalClustering(global.value());
    }

}
