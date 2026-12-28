package pl.edu.pw.ddm.platform.agent.runner;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;

@Data
@ConfigurationProperties(prefix = "apps")
class AppAlgorithmsConfig {

    private RunnerConfig runner;

    @Data
    static class RunnerConfig {

        private String path;
    }

}
