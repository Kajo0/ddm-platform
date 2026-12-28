package pl.edu.pw.ddm.platform.runner;

import java.time.LocalDateTime;

import lombok.AllArgsConstructor;
import pl.edu.pw.ddm.platform.interfaces.mining.MiningMethod;
import pl.edu.pw.ddm.platform.interfaces.model.LocalModel;
import pl.edu.pw.ddm.platform.runner.models.ModelWrapper;
import pl.edu.pw.ddm.platform.runner.models.StringLocalModel;
import pl.edu.pw.ddm.platform.runner.utils.MethodPersister;
import pl.edu.pw.ddm.platform.runner.utils.PersistentIdStamper;

@AllArgsConstructor
public class LocalFinalMethodCollector {

    private final InitParamsDto initParams;
    private final String address;

    public ModelWrapper run(MiningMethod method) throws Exception {
        Integer id = PersistentIdStamper.read();

        MethodPersister.save(initParams.getExecutionPath(), method, initParams.getExecutionId());

        LocalModel model = new StringLocalModel("ackTime=" + System.currentTimeMillis());
        ModelWrapper wrapper = ModelWrapper.local(model, address, id);
        wrapper.getTimeStatistics().setStart(LocalDateTime.now());
        wrapper.getTimeStatistics().setEnd(LocalDateTime.now());
        wrapper.getTimeStatistics().setDataLoadingMillis(0);

        return wrapper;
    }

}
