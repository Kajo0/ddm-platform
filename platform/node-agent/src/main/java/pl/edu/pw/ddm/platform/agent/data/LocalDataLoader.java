package pl.edu.pw.ddm.platform.agent.data;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Properties;

import jakarta.annotation.PostConstruct;
import lombok.SneakyThrows;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import pl.edu.pw.ddm.platform.agent.data.dto.DataDesc;

@Slf4j
@Service
class LocalDataLoader implements DataLoader {

    @Value("${paths.datasets}")
    private String datasetsPath;

    @SneakyThrows
    @Override
    public boolean save(InputStream content, DataType type, DataDesc dataDesc) {
        Path path = Paths.get(datasetsPath, dataDesc.getId(), type.getCode());
        Files.createDirectories(path.getParent());

        boolean exist = Files.deleteIfExists(path);
        if (exist) {
            log.info("Previous data file deleted.");
        }

        log.info("Saving {} data with id '{}'.", type, dataDesc.getId());
        Files.copy(content, path);
        saveDescription(dataDesc);

        return exist;
    }

    private void saveDescription(DataDesc dataDesc) throws IOException {
        Properties prop = new Properties();
        prop.setProperty(DescriptionKey.SEPARATOR.getCode(), dataDesc.getSeparator());
        prop.setProperty(DescriptionKey.ID_INDEX.getCode(), String.valueOf(dataDesc.getIdIndex()));
        prop.setProperty(DescriptionKey.LABEL_INDEX.getCode(), String.valueOf(dataDesc.getLabelIndex()));
        prop.setProperty(DescriptionKey.ATTRIBUTES_AMOUNT.getCode(), String.valueOf(dataDesc.getAttributesAmount()));
        prop.setProperty(DescriptionKey.COLUMNS_TYPES.getCode(), String.join(",", dataDesc.getColTypes()));

        Path path = Paths.get(datasetsPath, dataDesc.getId(), DataType.DESCRIPTION.getCode());
        prop.store(Files.newOutputStream(path), null);
    }

    @PostConstruct
    void init() throws IOException {
        Files.createDirectories(Paths.get(datasetsPath));
    }

    // TODO remove after destroy? when not docker

}
