package pl.edu.pw.ddm.platform.runner.fixture;

import java.time.Duration;
import java.util.Collection;
import java.util.concurrent.locks.LockSupport;

import pl.edu.pw.ddm.platform.interfaces.algorithm.central.GlobalProcessor;
import pl.edu.pw.ddm.platform.interfaces.data.ParamProvider;

public class SumGlobal implements GlobalProcessor<Count, Count> {

    @Override
    public Count processGlobal(Collection<Count> localModels, ParamProvider paramProvider) {
        if ("global-oom".equals(paramProvider.provide("fail"))) {
            throw new OutOfMemoryError("fixture out of memory");
        }
        if ("global-sleep".equals(paramProvider.provide("fail"))) {
            LockSupport.parkNanos(Duration.ofMinutes(1).toNanos());
        }
        return new Count(localModels.stream().mapToInt(Count::value).sum());
    }

}
