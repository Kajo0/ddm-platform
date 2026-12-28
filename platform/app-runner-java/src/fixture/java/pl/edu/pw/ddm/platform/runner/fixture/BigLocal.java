package pl.edu.pw.ddm.platform.runner.fixture;

import pl.edu.pw.ddm.platform.interfaces.algorithm.central.LocalProcessor;
import pl.edu.pw.ddm.platform.interfaces.data.DataProvider;
import pl.edu.pw.ddm.platform.interfaces.data.ParamProvider;

public class BigLocal implements LocalProcessor<BigModel> {

    @Override
    public BigModel processLocal(DataProvider dataProvider, ParamProvider paramProvider) {
        return new BigModel(Integer.parseInt(paramProvider.provide("bytes")));
    }

}
