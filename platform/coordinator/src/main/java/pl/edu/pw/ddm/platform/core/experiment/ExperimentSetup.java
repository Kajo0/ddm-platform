package pl.edu.pw.ddm.platform.core.experiment;

import java.util.List;

import lombok.Data;
import pl.edu.pw.ddm.platform.core.data.dto.DataDescDto;
import pl.edu.pw.ddm.platform.core.instance.dto.InstanceSetupDto;

@Data
public class ExperimentSetup {

    private InstanceSetupDto instance;
    private String platformVersion;
    private String coordinatorJava;
    private List<StoredFile> files = List.of();

    public enum Kind {
        DATA, ALGORITHM, STRATEGY, DISTANCE_FUNCTION
    }

    @Data
    public static class StoredFile {

        private Kind kind;
        private String id;
        private String name;
        private Long sizeInBytes;
        private String sha256;
        private DataDescDto data;
    }

}
