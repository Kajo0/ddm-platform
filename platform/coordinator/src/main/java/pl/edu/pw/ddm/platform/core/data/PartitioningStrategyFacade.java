package pl.edu.pw.ddm.platform.core.data;

import java.util.Optional;

import pl.edu.pw.ddm.platform.core.data.dto.StoredJarDto;
import pl.edu.pw.ddm.platform.core.util.Json;
import tools.jackson.core.JacksonException;
import lombok.AllArgsConstructor;
import lombok.NonNull;
import lombok.SneakyThrows;
import lombok.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

@Service
@AllArgsConstructor
public class PartitioningStrategyFacade {

    private final PartitionerStrategyLoader partitionerStrategyLoader;

    // FIXME change name everywhere to save?
    @SneakyThrows
    public String load(@NonNull PartitioningStrategyFacade.LoadRequest request) {
        return partitionerStrategyLoader.save(request.file.getOriginalFilename(), request.file.getBytes());
    }

    public Optional<StoredJarDto> find(@NonNull String nameOrId) {
        return partitionerStrategyLoader.allStrategiesInfo()
                .values()
                .stream()
                .filter(desc -> nameOrId.equals(desc.getId()) || nameOrId.equals(desc.getStrategyName()))
                .findFirst()
                .map(desc -> new StoredJarDto(desc.getId(), desc.getOriginalName(), partitionerStrategyLoader.load(desc.getId())));
    }

    public String restore(@NonNull String name, @NonNull byte[] jar) {
        return partitionerStrategyLoader.save(name, jar);
    }

    // TODO remove debug
    public String info() {
        try {
            return Json.FILE.writeValueAsString(partitionerStrategyLoader.allStrategiesInfo());
        } catch (JacksonException e) {
            return partitionerStrategyLoader.allStrategiesInfo()
                    .toString();
        }
    }

    public String builtInInfo() {
        return Json.FILE.writeValueAsString(partitionerStrategyLoader.builtInStrategiesInfo());
    }

    @Value(staticConstructor = "of")
    public static class LoadRequest {

        @NonNull
        private final MultipartFile file;
    }

}
