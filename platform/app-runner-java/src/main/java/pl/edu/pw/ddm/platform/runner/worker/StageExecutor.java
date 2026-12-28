package pl.edu.pw.ddm.platform.runner.worker;

import lombok.RequiredArgsConstructor;
import pl.edu.pw.ddm.platform.interfaces.algorithm.central.Processor;
import pl.edu.pw.ddm.platform.interfaces.mining.MiningMethod;
import pl.edu.pw.ddm.platform.interfaces.model.GlobalModel;
import pl.edu.pw.ddm.platform.runner.LocalExecutionRunner;
import pl.edu.pw.ddm.platform.runner.LocalFinalMethodCollector;
import pl.edu.pw.ddm.platform.runner.LocalProcessRunner;
import pl.edu.pw.ddm.platform.runner.LocalRepeatRunner;
import pl.edu.pw.ddm.platform.runner.LocalUpdateRunner;
import pl.edu.pw.ddm.platform.runner.models.ModelWrapper;
import pl.edu.pw.ddm.platform.runner.transport.StageTask;

@RequiredArgsConstructor
public class StageExecutor {

    private final String address;

    public ModelWrapper execute(StageTask task) throws Exception {
        var init = task.init();
        var index = task.stageIndex();
        return switch (task.kind()) {
            case LOCAL -> new LocalProcessRunner(init, processor(task), index, address).run(task.nodeIndex());
            case LOCAL_REPEAT -> new LocalRepeatRunner(init, processor(task), index, address)
                    .run((GlobalModel) task.input());
            case LOCAL_UPDATE -> new LocalUpdateRunner(init, processor(task), index, address)
                    .run((GlobalModel) task.input());
            case COLLECT_METHOD -> new LocalFinalMethodCollector(init, address).run((MiningMethod) task.input());
            case EXECUTE -> new LocalExecutionRunner(init, address).run();
        };
    }

    private static Class<? extends Processor> processor(StageTask task) throws ClassNotFoundException {
        return Class.forName(task.processorClassName()).asSubclass(Processor.class);
    }

}
