package pl.edu.pw.ddm.platform.core.data;

import com.google.common.base.Preconditions;
import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.SneakyThrows;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.io.FileSystemResource;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.RestTemplate;
import pl.edu.pw.ddm.platform.core.instance.InstanceAgentAddressFactory;
import pl.edu.pw.ddm.platform.core.instance.dto.InstanceAddrDto;
import pl.edu.pw.ddm.platform.interfaces.data.DistanceFunction;
import pl.edu.pw.ddm.platform.interfaces.data.strategy.PartitionerStrategy;
import pl.edu.pw.ddm.platform.strategies.PartitionerStrategies;
import pl.edu.pw.ddm.platform.strategies.UniformPartitionerStrategy;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.stream.Collectors;

@Slf4j
@Service
@AllArgsConstructor(access = AccessLevel.PACKAGE)
class LocalDataPartitioner implements DataPartitioner {

    private static final int MAX_COUNTED_LABELS = 100;

    private final RestTemplate restTemplate;
    private final DistanceFunctionLoader distanceFunctionLoader;
    private final PartitionerStrategyLoader partitionerStrategyLoader;

    @SneakyThrows
    @Override
    public List<String> partitionData(DataLoader.DataDesc dataDesc,
                                      String strategy,
                                      String distanceFunction,
                                      String params,
                                      int nodes,
                                      Long seed) {
        log.info("Perform data {}='{}' partitioning using strategy '{}' with params '{}' and distance func '{}'" +
                        " into nodes '{}' with seed '{}'.",
                dataDesc.getId(),
                dataDesc.getOriginalName(),
                strategy,
                params,
                distanceFunction,
                nodes,
                seed);
        var fileCreator = new TempFileCreator();
        var strategyParams = PartitionerStrategy.StrategyParameters.builder()
                .partitions(nodes)
                .customParams(params)
                .distanceFunction(loadDistanceFunction(distanceFunction))
                .seed(seed)
                .build();
        List<Path> tempFiles = deductStrategy(strategy)
                .partition(DataDescMapper.INSTANCE.mapStrategy(dataDesc), strategyParams, fileCreator);

        // TODO FIXME return archive instead of non cleaned up temporary paths
//        fileCreator.cleanup();
        return tempFiles.stream()
                .map(Path::toString)
                .collect(Collectors.toList());
    }

    @SneakyThrows
    @Override
    public Map<String, Map<String, Long>> scatterTrain(List<InstanceAddrDto> addresses,
                                                       DataLoader.DataDesc dataDesc,
                                                       String strategy,
                                                       String distanceFunction,
                                                       String params,
                                                       Long seed) {
        log.info("Scattering train data '{}' with strategy '{}' and distance func '{}' into nodes '{}' with seed '{}'.",
                dataDesc,
                strategy,
                distanceFunction,
                addresses,
                seed);
        log.info("User params for '{}' partitioning strategy: '{}'", strategy, params);
        // TODO if data with same params already scattered - do not send again but think about naming that use only id without params

        List<InstanceAddrDto> workers = addresses.stream()
                .filter(InstanceAddrDto::isWorker)
                .collect(Collectors.toList());

        var fileCreator = new TempFileCreator();
        var strategyParams = PartitionerStrategy.StrategyParameters.builder()
                .partitions(workers.size())
                .customParams(params)
                .distanceFunction(loadDistanceFunction(distanceFunction))
                .seed(seed)
                .build();
        List<Path> tempFiles = deductStrategy(strategy)
                .partition(DataDescMapper.INSTANCE.mapStrategy(dataDesc), strategyParams, fileCreator);

        sendDataToNodes(workers, dataDesc, tempFiles, "train");
        var labelCounts = countLabels(workers, dataDesc, tempFiles);
        fileCreator.cleanup();
        for (Path tempFile : tempFiles) {
            Files.deleteIfExists(tempFile);
        }

        return labelCounts;
    }

    @SneakyThrows
    @Override
    public Map<String, Map<String, Long>> scatterTestEqually(List<InstanceAddrDto> addresses,
                                                             DataLoader.DataDesc dataDesc,
                                                             String distanceFunction,
                                                             Long seed) {
        log.info("Scattering test data '{}' equally into nodes '{}'.", dataDesc, addresses);

        List<InstanceAddrDto> workers = addresses.stream()
                .filter(InstanceAddrDto::isWorker)
                .collect(Collectors.toList());

        var fileCreator = new TempFileCreator();
        var strategyParams = PartitionerStrategy.StrategyParameters.builder()
                .partitions(workers.size())
                .distanceFunction(loadDistanceFunction(distanceFunction))
                .customParams(null)
                .seed(seed)
                .build();
        List<Path> tempFiles = new UniformPartitionerStrategy()
                .partition(DataDescMapper.INSTANCE.mapStrategy(dataDesc), strategyParams, fileCreator);

        sendDataToNodes(workers, dataDesc, tempFiles, "test");
        var labelCounts = countLabels(workers, dataDesc, tempFiles);
        fileCreator.cleanup();
        for (Path tempFile : tempFiles) {
            Files.deleteIfExists(tempFile);
        }

        return labelCounts;
    }

    private Map<String, Map<String, Long>> countLabels(List<InstanceAddrDto> workers,
                                                       DataLoader.DataDesc dataDesc,
                                                       List<Path> files) throws IOException {
        if (dataDesc.getLabelIndex() == null) {
            return null;
        }

        Map<String, Map<String, Long>> counts = new LinkedHashMap<>();
        Set<String> labels = new HashSet<>();
        for (int i = 0; i < workers.size(); ++i) {
            Map<String, Long> nodeCounts = new TreeMap<>();
            try (var reader = Files.newBufferedReader(files.get(i))) {
                String line;
                while ((line = reader.readLine()) != null) {
                    String label = line.split(dataDesc.getSeparator())[dataDesc.getLabelIndex()].trim();
                    nodeCounts.merge(label, 1L, Long::sum);
                    if (labels.add(label) && labels.size() > MAX_COUNTED_LABELS) {
                        return null;
                    }
                }
            }
            counts.put(workers.get(i).getId(), nodeCounts);
        }
        return counts;
    }

    private PartitionerStrategy deductStrategy(String strategy) {
        if (strategy == null) {
            log.info("Null strategy chosen so returning default one: '{}'.", PartitionerStrategies.UNIFORM);
            return new UniformPartitionerStrategy();
        }

        // TODO add more checks
        PartitionerStrategy partitioner = partitionerStrategyLoader.getStrategyImpl(strategy);
        Preconditions.checkNotNull(partitioner, "Unknown strategy id '%s' provided.", strategy);
        return partitioner;
    }

    private DistanceFunction loadDistanceFunction(String distanceFunctionId) {
        if (distanceFunctionId == null) {
            log.debug("No distance function provided.");
            return null;
        } else {
            return distanceFunctionLoader.getDistanceFunctionImpl(distanceFunctionId);
        }
    }

    private void sendDataToNodes(List<InstanceAddrDto> workers,
                                 DataLoader.DataDesc dataDesc,
                                 List<Path> tempFiles,
                                 String typeCode) {
        // TODO optimize
        for (int i = 0; i < workers.size(); ++i) {
            InstanceAddrDto addressDto = workers.get(i);
            Path tempDataFile = tempFiles.get(i);

            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.MULTIPART_FORM_DATA);

            MultiValueMap<String, Object> body = new LinkedMultiValueMap<>(1);
            // TODO it may be path as well for FileSystemResource
            body.add("dataFile", new FileSystemResource(tempDataFile));
            body.add("dataId", dataDesc.getId());
            body.add("separator", dataDesc.getSeparator());
            body.add("idIndex", dataDesc.getIdIndex());
            body.add("labelIndex", dataDesc.getLabelIndex());
            body.add("attributesAmount", dataDesc.getAttributesAmount());
            body.add("colTypes", String.join(",", dataDesc.getColTypes()));
            body.add("typeCode", typeCode);

            String url = InstanceAgentAddressFactory.sendData(addressDto);
            ResponseEntity<String> response = restTemplate.postForEntity(url,
                    new HttpEntity<>(body, headers),
                    String.class);
            log.debug("Scattering data post response: '{}'.", response.getBody());
        }
    }

}
