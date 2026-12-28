package pl.edu.pw.ddm.platform.agent.configuration;

import java.nio.file.AccessDeniedException;

import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

@Slf4j
@Service
class DockerConfigurationService implements ConfigurationService {

    @Override
    public void setup(String masterPublicAddr) throws AccessDeniedException {
        log.info("Nothing to set up for provided master public address '{}'.", masterPublicAddr);
    }

}
