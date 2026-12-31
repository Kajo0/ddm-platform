package pl.edu.pw.ddm.platform.core.data;

import java.io.File;
import java.util.List;
import java.util.Map;

import lombok.Value;
import org.springframework.web.multipart.MultipartFile;
import pl.edu.pw.ddm.platform.core.util.ParamDescription;
import pl.edu.pw.ddm.platform.interfaces.data.strategy.PartitionerStrategy;

interface PartitionerStrategyLoader {

    String save(MultipartFile file);

    File load(String strategyId);

    StrategyDesc getStrategyDesc(String strategyId);

    PartitionerStrategy getStrategyImpl(String strategyNameOrId);

    Map<String, StrategyDesc> allStrategiesInfo();

    List<StrategyDescription> builtInStrategiesInfo();

    @Value
    class StrategyDesc {

        private String id;
        private String originalName;
        private String packageName;
        private String strategyName;
        private Long sizeInBytes;
        private String location;
        private String description;
        private List<ParamDescription> parameters;
        private boolean changesFeatures;
        private boolean usesDistanceFunction;
    }

}
