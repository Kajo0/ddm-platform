package pl.edu.pw.ddm.platform.runner.fixture;

import java.util.Collection;

import pl.edu.pw.ddm.platform.interfaces.algorithm.central.GlobalProcessor;
import pl.edu.pw.ddm.platform.interfaces.data.ParamProvider;

public class SumGlobal implements GlobalProcessor<Count, Count> {

    @Override
    public Count processGlobal(Collection<Count> localModels, ParamProvider paramProvider) {
        if ("global-oom".equals(paramProvider.provide("fail"))) {
            throw new OutOfMemoryError("fixture out of memory");
        }
        return new Count(localModels.stream().mapToInt(Count::value).sum());
    }

}
