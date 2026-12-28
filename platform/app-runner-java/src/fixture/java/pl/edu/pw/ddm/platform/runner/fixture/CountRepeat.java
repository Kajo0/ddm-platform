package pl.edu.pw.ddm.platform.runner.fixture;

import pl.edu.pw.ddm.platform.interfaces.algorithm.central.LocalRepeater;
import pl.edu.pw.ddm.platform.interfaces.data.DataProvider;
import pl.edu.pw.ddm.platform.interfaces.data.ParamProvider;

public class CountRepeat implements LocalRepeater<Count, Count, Count> {

    @Override
    public Count repeatLocal(Count global, Count previous, DataProvider dataProvider, ParamProvider paramProvider) {
        return new Count(dataProvider.training().size() + global.value());
    }

}
