package pl.edu.pw.ddm.platform.runner;

import java.time.LocalDateTime;
import java.util.Optional;

import lombok.AllArgsConstructor;
import pl.edu.pw.ddm.platform.interfaces.algorithm.central.LocalRepeater;
import pl.edu.pw.ddm.platform.interfaces.algorithm.central.Processor;
import pl.edu.pw.ddm.platform.interfaces.data.ParamProvider;
import pl.edu.pw.ddm.platform.interfaces.model.BaseModel;
import pl.edu.pw.ddm.platform.interfaces.model.GlobalModel;
import pl.edu.pw.ddm.platform.interfaces.model.LocalModel;
import pl.edu.pw.ddm.platform.runner.data.NodeDataProvider;
import pl.edu.pw.ddm.platform.runner.data.NodeParamProvider;
import pl.edu.pw.ddm.platform.runner.models.ModelWrapper;
import pl.edu.pw.ddm.platform.runner.utils.AlgorithmProcessorInitializer;
import pl.edu.pw.ddm.platform.runner.utils.ModelPersister;
import pl.edu.pw.ddm.platform.runner.utils.PersistentIdStamper;
import pl.edu.pw.ddm.platform.runner.utils.TransferSizeUtil;

@AllArgsConstructor
public class LocalRepeatRunner {

    private final InitParamsDto initParams;
    private final Class<? extends Processor> processor;
    private final int stageIndex;
    private final String address;

    public ModelWrapper run(GlobalModel globalModel) throws Exception {
        Integer id = PersistentIdStamper.read();

        NodeDataProvider dataProvider = new NodeDataProvider(initParams.getDatasetsPath(), initParams.getTrainDataId(), initParams.getTestDataId());
        ParamProvider paramProvider = new NodeParamProvider(initParams.findDistanceFunction(), initParams.getExecutionParams());

        LocalModel previousModel = ModelPersister.loadLastLocal(initParams.getExecutionPath(), stageIndex, initParams.getExecutionId());

        LocalRepeater<LocalModel, LocalModel, GlobalModel> lp = AlgorithmProcessorInitializer.initProcessor(
                initParams.getAlgorithmPackageName(),
                (Class<LocalRepeater<LocalModel, LocalModel, GlobalModel>>) processor,
                LocalRepeater.class
        );

        System.out.println(paramProvider.prettyPrintParams());

        LocalDateTime start = LocalDateTime.now();
        LocalModel model = lp.repeatLocal(globalModel, previousModel, dataProvider, paramProvider);
        LocalDateTime end = LocalDateTime.now();

        ModelPersister.saveLocal(initParams.getExecutionPath(), model, stageIndex, initParams.getExecutionId());

        ModelWrapper wrapper = ModelWrapper.local(model, address, id);
        wrapper.getTimeStatistics().setStart(start);
        wrapper.getTimeStatistics().setEnd(end);
        wrapper.getTimeStatistics().setDataLoadingMillis(dataProvider.getLoadingMillis());

        wrapper.getDatasetStatistics().setTrainingSamplesAmount(dataProvider.trainingSize());
        double avg = dataProvider.trainingSample10()
                .stream()
                .map(TransferSizeUtil::sizeOf)
                .mapToInt(i -> i)
                .average()
                .orElse(-1);
        wrapper.getDatasetStatistics().setAvgSampleSize((int) avg);
        Optional.of(model)
                .map(BaseModel::customMetrics)
                .ifPresent(wrapper.getDatasetStatistics()::setCustomMetrics);

        return wrapper;
    }

}
