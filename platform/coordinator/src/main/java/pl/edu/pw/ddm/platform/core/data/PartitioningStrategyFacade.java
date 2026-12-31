package pl.edu.pw.ddm.platform.core.data;

import pl.edu.pw.ddm.platform.core.util.Json;
import tools.jackson.core.JacksonException;
import lombok.AllArgsConstructor;
import lombok.NonNull;
import lombok.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

@Service
@AllArgsConstructor
public class PartitioningStrategyFacade {

    private final PartitionerStrategyLoader partitionerStrategyLoader;

    // FIXME change name everywhere to save?
    public String load(@NonNull PartitioningStrategyFacade.LoadRequest request) {
        return partitionerStrategyLoader.save(request.file);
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
