package pl.edu.pw.ddm.platform.core.experiment;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Predicate;
import java.util.stream.Stream;

import com.google.common.base.Preconditions;
import lombok.SneakyThrows;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.info.BuildProperties;
import org.springframework.stereotype.Service;
import pl.edu.pw.ddm.platform.core.algorithm.AlgorithmFacade;
import pl.edu.pw.ddm.platform.core.data.DataFacade;
import pl.edu.pw.ddm.platform.core.data.DistanceFunctionFacade;
import pl.edu.pw.ddm.platform.core.data.PartitioningStrategyFacade;
import pl.edu.pw.ddm.platform.core.data.dto.DataDescDto;
import pl.edu.pw.ddm.platform.core.experiment.ExperimentSetup.Kind;
import pl.edu.pw.ddm.platform.core.experiment.ExperimentSetup.StoredFile;
import pl.edu.pw.ddm.platform.core.instance.InstanceFacade;

/**
 * Records what an experiment was run with, and brings it back
 */
@Slf4j
@Service
class ExperimentSetups {

    static final String DISTANCE_FUNCTION_ID = "distanceFunctionId";
    static final String DISTANCE_FUNCTION_NAME = "distanceFunctionName";

    private final InstanceFacade instanceFacade;
    private final DataFacade dataFacade;
    private final AlgorithmFacade algorithmFacade;
    private final PartitioningStrategyFacade strategyFacade;
    private final DistanceFunctionFacade distanceFunctionFacade;
    private final ExperimentFiles files;
    private final String platformVersion;

    ExperimentSetups(InstanceFacade instanceFacade, DataFacade dataFacade, AlgorithmFacade algorithmFacade,
                     PartitioningStrategyFacade strategyFacade, DistanceFunctionFacade distanceFunctionFacade,
                     ExperimentFiles files, ObjectProvider<BuildProperties> build) {
        this.instanceFacade = instanceFacade;
        this.dataFacade = dataFacade;
        this.algorithmFacade = algorithmFacade;
        this.strategyFacade = strategyFacade;
        this.distanceFunctionFacade = distanceFunctionFacade;
        this.files = files;
        this.platformVersion = Optional.ofNullable(build.getIfAvailable())
                .map(properties -> properties.get("commit"))
                .orElse(null);
    }

    ExperimentSetup record(Experiment experiment) {
        var setup = new ExperimentSetup();
        setup.setInstance(instanceFacade.describeSetup(experiment.getInstanceId()));
        setup.setPlatformVersion(platformVersion);
        setup.setCoordinatorJava(Runtime.version()
                .toString());

        List<StoredFile> stored = new ArrayList<>();
        Stream.of(experiment.getTrainDataId(), experiment.getTestDataId())
                .filter(Objects::nonNull)
                .distinct()
                .map(this::data)
                .forEach(stored::add);
        stored.add(algorithm(experiment.getAlgorithmId()));
        experiment.getPartitionings()
                .stream()
                .map(Experiment.Partitioning::getStrategy)
                .distinct()
                .map(strategyFacade::find)
                .flatMap(Optional::stream)
                .map(strategy -> keep(Kind.STRATEGY, strategy.getId(), strategy.getOriginalName(), strategy.getFile()))
                .forEach(stored::add);
        distanceFunctions(experiment)
                .stream()
                .map(distanceFunctionFacade::find)
                .flatMap(Optional::stream)
                .distinct()
                .map(function -> keep(Kind.DISTANCE_FUNCTION, function.getId(), function.getOriginalName(),
                        function.getFile()))
                .forEach(stored::add);
        setup.setFiles(stored);
        return setup;
    }

    synchronized void recreate(Experiment experiment) {
        var setup = experiment.getSetup();
        Preconditions.checkState(setup != null, "The setup of this experiment was not recorded.");
        setup.getFiles()
                .forEach(this::restore);
        if (!instanceFacade.exists(experiment.getInstanceId())) {
            instanceFacade.recreate(experiment.getInstanceId(), setup.getInstance());
        }
    }

    void removeFiles(ExperimentSetup removed, Collection<Experiment> others) {
        var used = others.stream()
                .map(Experiment::getSetup)
                .flatMap(ExperimentSetups::contents)
                .toList();
        contents(removed)
                .filter(Predicate.not(used::contains))
                .forEach(sha256 -> {
                    try {
                        files.remove(sha256);
                    } catch (IOException e) {
                        log.warn("File '{}' could not be removed.", sha256, e);
                    }
                });
    }

    private static Stream<String> contents(ExperimentSetup recorded) {
        return Stream.ofNullable(recorded)
                .flatMap(setup -> setup.getFiles()
                        .stream())
                .map(StoredFile::getSha256)
                .filter(Objects::nonNull);
    }

    private static LinkedHashSet<String> distanceFunctions(Experiment experiment) {
        var names = new LinkedHashSet<String>();
        names.add(experiment.getParams()
                .get(DISTANCE_FUNCTION_ID));
        names.add(experiment.getParams()
                .get(DISTANCE_FUNCTION_NAME));
        experiment.getPartitionings()
                .forEach(partitioning -> names.add(partitioning.getDistanceFunction()));
        names.remove(null);
        return names;
    }

    private StoredFile data(String id) {
        DataDescDto data = dataFacade.description(DataFacade.DescriptionRequest.of(id));
        data.setFilesLocations(null);
        var stored = keep(Kind.DATA, id, data.getOriginalName(),
                dataFacade.dataFile(DataFacade.LoadDataFileRequest.of(id)));
        stored.setData(data);
        return stored;
    }

    private StoredFile algorithm(String id) {
        var request = AlgorithmFacade.DescriptionRequest.of(id);
        return keep(Kind.ALGORITHM, id, algorithmFacade.description(request)
                .getOriginalName(), algorithmFacade.file(request));
    }

    private StoredFile keep(Kind kind, String id, String name, File file) {
        var stored = new StoredFile();
        stored.setKind(kind);
        stored.setId(id);
        stored.setName(name);
        stored.setSizeInBytes(file.length());
        try {
            stored.setSha256(files.keep(file));
        } catch (IOException e) {
            log.error("No copy of '{}' is kept, so it cannot be brought back later.", name, e);
        }
        return stored;
    }

    @SneakyThrows
    private void restore(StoredFile stored) {
        var loaded = loaded(stored);
        if (loaded.isPresent()) {
            Preconditions.checkState(stored.getSha256() == null || stored.getSha256()
                            .equals(ExperimentFiles.sha256(loaded.get())),
                    "%s is loaded now with other content than in this experiment. Restart the coordinator, "
                            + "then recreate the setup.", stored.getName());
            return;
        }
        File file = stored.getSha256() == null ? null : files.get(stored.getSha256());
        Preconditions.checkState(file != null && file.exists(), "The copy of %s is missing. Upload the file again.",
                stored.getName());
        byte[] content = Files.readAllBytes(file.toPath());
        switch (stored.getKind()) {
            case DATA -> dataFacade.restore(stored.getData(), content);
            case ALGORITHM -> algorithmFacade.load(AlgorithmFacade.LoadRequest.builder()
                    .name(stored.getName())
                    .jar(content)
                    .build());
            case STRATEGY -> strategyFacade.restore(stored.getName(), content);
            case DISTANCE_FUNCTION -> distanceFunctionFacade.restore(stored.getName(), content);
        }
    }

    private Optional<File> loaded(StoredFile stored) {
        String id = stored.getId();
        return switch (stored.getKind()) {
            case DATA -> dataFacade.exists(id)
                    ? Optional.of(dataFacade.dataFile(DataFacade.LoadDataFileRequest.of(id))) : Optional.empty();
            case ALGORITHM -> algorithmFacade.exists(id)
                    ? Optional.of(algorithmFacade.file(AlgorithmFacade.DescriptionRequest.of(id))) : Optional.empty();
            case STRATEGY -> strategyFacade.find(id)
                    .map(strategy -> strategy.getFile());
            case DISTANCE_FUNCTION -> distanceFunctionFacade.find(id)
                    .map(function -> function.getFile());
        };
    }

}
