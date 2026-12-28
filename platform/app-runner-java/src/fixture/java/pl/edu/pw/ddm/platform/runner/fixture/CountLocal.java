package pl.edu.pw.ddm.platform.runner.fixture;

import pl.edu.pw.ddm.platform.interfaces.algorithm.central.LocalProcessor;
import pl.edu.pw.ddm.platform.interfaces.data.DataProvider;
import pl.edu.pw.ddm.platform.interfaces.data.ParamProvider;

public class CountLocal implements LocalProcessor<Count> {

    @Override
    public Count processLocal(DataProvider dataProvider, ParamProvider paramProvider) {
        int size = dataProvider.training().size();
        String fail = paramProvider.provide("fail");
        if (size == 2 && fail != null) {
            switch (fail) {
                case "throw" -> throw new IllegalStateException("fixture failure");
                case "oom" -> throw new OutOfMemoryError("fixture out of memory");
                case "exit" -> Runtime.getRuntime().halt(137);
                default -> {
                }
            }
        }
        return new Count(size);
    }

}
