package pl.edu.pw.ddm.platform.agent.healthcheck;

import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

@Slf4j
@Service
class NodeHealthCheckService implements HealthCheckService {

    @Override
    public boolean ready() {
        // TODO check if the node is working and connected etc
        log.info("Checking health (ok).");
        return true;
    }

}
