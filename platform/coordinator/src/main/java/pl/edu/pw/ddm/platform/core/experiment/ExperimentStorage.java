package pl.edu.pw.ddm.platform.core.experiment;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.List;
import java.util.Objects;

import lombok.SneakyThrows;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import pl.edu.pw.ddm.platform.core.util.Json;
import tools.jackson.core.JacksonException;

@Slf4j
@Service
class ExperimentStorage {

    private static final String SUFFIX = ".json";

    private final Path directory;

    @SneakyThrows
    ExperimentStorage(@Value("${paths.experiments}") String directory) {
        this.directory = Files.createDirectories(Path.of(directory));
    }

    void save(Experiment experiment) throws IOException {
        Path target = file(experiment.getId());
        Path temporary = target.resolveSibling(target.getFileName() + ".tmp");
        Files.write(temporary, Json.API.writerWithDefaultPrettyPrinter().writeValueAsBytes(experiment));
        Files.move(temporary, target, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
    }

    @SneakyThrows
    List<Experiment> load() {
        try (var files = Files.list(directory)) {
            return files.filter(file -> file.toString().endsWith(SUFFIX))
                    .map(this::read)
                    .filter(Objects::nonNull)
                    .toList();
        }
    }

    @SneakyThrows
    void remove(String id) {
        Files.deleteIfExists(file(id));
    }

    private Experiment read(Path file) {
        try {
            return Json.API.readValue(file.toFile(), Experiment.class);
        } catch (JacksonException e) {
            log.error("Experiment file '{}' cannot be read, so it is left out.", file, e);
            return null;
        }
    }

    private Path file(String id) {
        return directory.resolve(id + SUFFIX);
    }

}
