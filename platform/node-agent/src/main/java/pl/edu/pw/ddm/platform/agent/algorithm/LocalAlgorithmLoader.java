package pl.edu.pw.ddm.platform.agent.algorithm;

import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Properties;

import com.google.common.base.Preconditions;
import jakarta.annotation.PostConstruct;
import lombok.SneakyThrows;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.util.FileSystemUtils;
import pl.edu.pw.ddm.platform.agent.algorithm.dto.AlgorithmDesc;

@Slf4j
@Service
class LocalAlgorithmLoader implements AlgorithmLoader {

    @Value("${paths.algorithms.path}")
    private String algorithmsPath;

    @Value("${paths.algorithms.desc-filename}")
    private String descriptionFilename;

    @SneakyThrows
    @Override
    public boolean save(InputStream content, AlgorithmDesc algorithmDesc) {
        Path path = Paths.get(algorithmsPath, algorithmDesc.getId(), algorithmDesc.getId());
        boolean exist = Files.exists(path.getParent());
        if (exist) {
            log.info("Previous algorithm file deleted.");
        }
        FileSystemUtils.deleteRecursively(path.getParent());
        Files.createDirectories(path.getParent());

        log.info("Saving algorithm file with id '{}'.", algorithmDesc.getId());
        Files.copy(content, path);
        saveDescription(algorithmDesc);

        return exist;
    }

    @Override
    public Path pathToFile(String algorithmId) {
        log.info("Loading algorithm file path with id '{}'.", algorithmId);
        Path path = Paths.get(algorithmsPath, algorithmId, algorithmId);
        Preconditions.checkState(Files.exists(path), "Algorithm file with id %s not found.", algorithmId);
        return path;
    }

    @Override
    public AlgorithmDesc description(String algorithmId) {
        return loadDescription(algorithmId);
    }

    private void saveDescription(AlgorithmDesc algorithmDesc) throws IOException {
        Properties prop = new Properties();
        prop.setProperty(DescriptionKey.ID.getCode(), algorithmDesc.getId());
        prop.setProperty(DescriptionKey.PACKAGE.getCode(), algorithmDesc.getPackageName());
        prop.setProperty(DescriptionKey.PIPELINE.getCode(), algorithmDesc.getPipeline());

        Path path = Paths.get(algorithmsPath, algorithmDesc.getId(), descriptionFilename);
        prop.store(Files.newOutputStream(path), null);
    }

    @SneakyThrows
    private AlgorithmDesc loadDescription(String algorithmId) {
        Properties prop = new Properties();
        File file = Paths.get(algorithmsPath, algorithmId, descriptionFilename).toFile();
        try (FileInputStream fis = new FileInputStream(file)) {
            prop.load(fis);
        }

        return AlgorithmDesc.builder()
                .id(prop.getProperty(DescriptionKey.ID.getCode()))
                .packageName(prop.getProperty(DescriptionKey.PACKAGE.getCode()))
                .pipeline(prop.getProperty(DescriptionKey.PIPELINE.getCode()))
                .build();
    }

    @PostConstruct
    void init() throws IOException {
        Files.createDirectories(Paths.get(algorithmsPath));
    }

    // TODO clear on destroy when no docker?

}
