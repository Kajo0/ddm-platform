package pl.edu.pw.ddm.platform.core.data;

import java.io.File;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import lombok.Builder;
import lombok.NonNull;
import lombok.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;
import pl.edu.pw.ddm.platform.core.data.dto.DataDescDto;
import pl.edu.pw.ddm.platform.core.instance.InstanceFacade;
import pl.edu.pw.ddm.platform.core.util.Json;
import tools.jackson.core.JacksonException;

@Service
public class DataFacade {

    private final InstanceFacade instanceFacade;
    private final DataLoader dataLoader;
    private final DataPartitioner dataPartitioner;

    DataFacade(InstanceFacade instanceFacade, DataLoader dataLoader, DataPartitioner dataPartitioner) {
        this.instanceFacade = instanceFacade;
        this.dataLoader = dataLoader;
        this.dataPartitioner = dataPartitioner;
    }

    public LoadExtractTrainResponse loadExtractTrain(@NonNull LoadRequest request) {
        var dataOptions =
                new DataLoader.DataOptions(request.deductType, request.vectorizeStrings, request.extractTrainPercentage,
                        request.expandAmount, request.seed);

        List<String> ids;
        if (request.uri != null) {
            ids = dataLoader.saveExtractTrain(request.uri, request.separator, request.idIndex, request.labelIndex,
                    dataOptions);
        } else if (request.file != null) {
            ids = dataLoader.saveExtractTrain(request.file, request.separator, request.idIndex, request.labelIndex,
                    dataOptions);
        } else {
            throw new IllegalStateException("No URI or file provided to load.");
        }

        return LoadExtractTrainResponse.of(ids.get(0), ids.get(1));
    }

    public String load(@NonNull LoadRequest request) {
        var dataOptions =
                new DataLoader.DataOptions(request.deductType, request.vectorizeStrings, request.extractTrainPercentage,
                        request.expandAmount, request.seed);

        if (request.uri != null) {
            return dataLoader.save(request.uri, request.separator, request.idIndex, request.labelIndex, dataOptions);
        } else if (request.file != null) {
            return dataLoader.save(request.file, request.separator, request.idIndex, request.labelIndex, dataOptions);
        } else {
            throw new IllegalStateException("No URI or file provided to load.");
        }
    }

    public List<String> partitionData(@NonNull PartitionRequest request) {
        var data = dataLoader.getDataDesc(request.dataId);
        if (data == null) {
            throw new IllegalArgumentException("No data with id: " + request.dataId);
        }
        return dataPartitioner.partitionData(data, request.strategy, request.distanceFunction,
                request.strategyParams, request.partitions, request.seed);
    }

    public String scatter(@NonNull ScatterRequest request) {
        var req = InstanceFacade.AddressRequest.of(request.instanceId);
        var addr = instanceFacade.addresses(req);

        var data = dataLoader.getDataDesc(request.dataId);
        if (data == null) {
            throw new IllegalArgumentException("No data with id: " + request.dataId);
        }

        Map<String, Map<String, Long>> labelCounts;
        switch (DataLoader.TypeCode.fromCode(request.typeCode)) {
            case TRAIN:
                labelCounts = dataPartitioner.scatterTrain(addr, data, request.strategy, request.distanceFunction,
                        request.strategyParams, request.seed);
                break;
            case TEST:
                labelCounts = dataPartitioner.scatterTestEqually(addr, data, request.distanceFunction, request.seed);
                break;

            default:
                throw new IllegalStateException("should not be not accessed");
        }

        var scatterReq = InstanceFacade.DataScatteredRequest.builder()
                .instanceId(request.instanceId)
                .dataId(data.getId())
                .strategyName(request.strategy)
                .strategyParams(request.strategyParams)
                .distanceFunction(request.distanceFunction)
                .seed(request.seed)
                .labelCounts(labelCounts)
                .build();
        instanceFacade.updateDataScatter(scatterReq);

        return "ok_process-id";
    }

    public DataDescDto description(@NonNull DescriptionRequest request) {
        // TODO more checks
        return Optional.of(request)
                .map(DescriptionRequest::getDataId)
                .map(dataLoader::getDataDesc)
                .map(DataDescMapper.INSTANCE::map)
                .get();
    }

    // TODO remove debug
    public String info() {
        try {
            return Json.FILE.writeValueAsString(dataLoader.allDataInfo());
        } catch (JacksonException e) {
            return dataLoader.allDataInfo()
                    .toString();
        }
    }

    public String preview(@NonNull PreviewRequest request) {
        var data = dataLoader.getDataDesc(request.dataId);
        if (data == null) {
            throw new IllegalArgumentException("No data with id: " + request.dataId);
        }
        return Json.FILE.writeValueAsString(DatasetPreview.of(data, request.part, request.rows));
    }

    public boolean exists(@NonNull String dataId) {
        return dataLoader.getDataDesc(dataId) != null;
    }

    public void restore(@NonNull DataDescDto data, @NonNull byte[] content) {
        dataLoader.restore(DataDescMapper.INSTANCE.map(data), content);
    }

    public File dataFile(@NonNull LoadDataFileRequest request) {
        return dataLoader.load(request.dataId);
    }

    @Builder
    public static class LoadRequest {

        private final String uri;
        private final MultipartFile file;

        @NonNull
        private final String separator;

        private final Integer idIndex;
        private final Integer labelIndex;

        @Builder.Default
        private final boolean deductType = true;

        private final boolean vectorizeStrings;
        private final Integer extractTrainPercentage;
        private final Integer expandAmount;
        private final Long seed;
    }

    @Value(staticConstructor = "of")
    public static class LoadExtractTrainResponse {

        @NonNull
        private final String trainDataId;

        @NonNull
        private final String testDataId;
    }

    @Builder
    public static class PartitionRequest {

        @NonNull
        private final String dataId;

        private final int partitions;

        @NonNull
        private final String strategy;

        // name or id
        private final String distanceFunction;
        private final String strategyParams;

        private final Long seed;
    }

    @Builder
    public static class ScatterRequest {

        @NonNull
        private final String instanceId;

        @NonNull
        private final String dataId;

        @NonNull
        private final String strategy;

        // name or id
        private final String distanceFunction;
        private final String strategyParams;

        @NonNull
        private final String typeCode;

        private final Long seed;
    }

    @Value(staticConstructor = "of")
    public static class DescriptionRequest {

        @NonNull
        private final String dataId;
    }

    @Value(staticConstructor = "of")
    public static class LoadDataFileRequest {

        @NonNull
        private final String dataId;
    }

    @Value(staticConstructor = "of")
    public static class PreviewRequest {

        @NonNull
        private final String dataId;

        @NonNull
        private final String part;

        private final int rows;
    }

}
