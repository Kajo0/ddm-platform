package pl.edu.pw.ddm.platform.core.instance;

import java.net.ServerSocket;
import java.time.ZoneId;
import java.util.HashMap;
import java.util.List;
import java.util.function.Supplier;

import com.github.dockerjava.api.DockerClient;
import com.github.dockerjava.api.model.HostConfig;
import com.github.dockerjava.api.model.PortBinding;
import jakarta.annotation.PreDestroy;
import lombok.SneakyThrows;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import pl.edu.pw.ddm.platform.core.util.IdGenerator;

@Slf4j
@Service
class LocalInstanceCreator implements InstanceCreator {

    private static final Long GB_BYTE_MULTIPLIER = 1024 * 1024 * 1024L;

    // according to https://medium.com/@christopher.batey/cpu-considerations-for-java-applications-running-in-docker-and-kubernetes-7925865235b7
    private static final Integer DEFAULT_CPU_SHARES = 1024;

    private final InstanceConfig instanceConfig;
    private final String coordinatorPort;
    private final String nodeAgentPort;
    private final Supplier<DockerClient> clients;

    @Autowired
    LocalInstanceCreator(InstanceConfig instanceConfig,
                         @Value("${server.port}") String serverPort,
                         @Value("${communiaction.node-agent-port}") String nodeAgentPort) {
        this(instanceConfig, serverPort, nodeAgentPort, DockerClients::create);
    }

    LocalInstanceCreator(InstanceConfig instanceConfig, String serverPort, String nodeAgentPort,
                         Supplier<DockerClient> clients) {
        this.instanceConfig = instanceConfig;
        this.coordinatorPort = serverPort;
        this.nodeAgentPort = nodeAgentPort;
        this.clients = clients;
    }

    @Override
    public String create(int workers, Integer cpuCores, Integer workerMemoryInGb, Integer masterMemoryInGb,
            Integer diskInGb) {
        var instanceId = IdGenerator.instanceId();
        create(instanceId, workers, cpuCores, workerMemoryInGb, masterMemoryInGb, diskInGb);
        return instanceId;
    }

    @Override
    public void create(String instanceId, int workers, Integer cpuCores, Integer workerMemoryInGb,
            Integer masterMemoryInGb, Integer diskInGb) {
        var client = clients.get();

        // Create network
        var networkName = "platform-network-" + instanceId;
        client.createNetworkCmd()
                .withName(networkName)
                .exec();

        // Create master node
        var agentPort = findOpenPort().toString();
        var masterName = "platform-master-" + instanceId;
        var hc = hostConfig(networkName, agentPort);
        if (cpuCores != null) {
//            hc.withCpuCount(cpuCores.longValue());
            hc.withCpuShares(DEFAULT_CPU_SHARES * cpuCores);
        }
        if (masterMemoryInGb != null) {
            hc.withMemory(masterMemoryInGb.longValue() * GB_BYTE_MULTIPLIER);
        }
        if (diskInGb != null) {
            hc.withDiskQuota(diskInGb.longValue() * GB_BYTE_MULTIPLIER);
        }

        log.debug("Creating master '{}'.", masterName);
        var masterContainer = client.createContainerCmd("ddm-platform-master")
                .withName(masterName)
                .withEnv(prepareEnv())
                .withHostConfig(hc)
                .exec();
        // FIXME clean on error
        log.debug("Starting master '{}' with id '{}'.", masterName, masterContainer.getId());
        client.startContainerCmd(masterContainer.getId())
                .exec();

        var masterId = IdGenerator.nodeId("master", masterContainer.getId());
        var nodes = new HashMap<String, InstanceConfig.InstanceNode>();
        nodes.put(masterId, new InstanceConfig.InstanceNode(masterId,
                masterContainer.getId(),
                masterName,
                "master",
                "localhost",
                null,
                null,
                false,
                null,
                null,
                agentPort,
                cpuCores,
                masterMemoryInGb,
                diskInGb,
                masterName,
                nodeAgentPort)
        );

        // Create worker nodes
        for (int i = 1; i <= workers; ++i) {
            var workerAgentPort = findOpenPort().toString();
            var containerName = "platform-worker-" + i + "-" + instanceId;
            var hcw = hostConfig(networkName, workerAgentPort);
            if (cpuCores != null) {
//                hcw.withCpuCount(cpuCores.longValue());
                hcw.withCpuShares(DEFAULT_CPU_SHARES * cpuCores);
            }
            if (workerMemoryInGb != null) {
                hcw.withMemory(workerMemoryInGb.longValue() * GB_BYTE_MULTIPLIER);
            }
            if (diskInGb != null) {
                hcw.withDiskQuota(diskInGb.longValue() * GB_BYTE_MULTIPLIER);
            }

            log.debug("Creating worker '{}'.", containerName);
            var container = client.createContainerCmd("ddm-platform-worker")
                    .withName(containerName)
                    .withEnv(prepareEnv())
                    .withHostConfig(hcw)
                    .exec();
            // FIXME clean on error
            log.debug("Starting worker '{}' with id '{}'.", containerName, container.getId());
            client.startContainerCmd(container.getId())
                    .exec();

            var workerId = IdGenerator.nodeId("worker", container.getId());
            nodes.put(workerId, new InstanceConfig.InstanceNode(
                    workerId,
                    container.getId(),
                    containerName,
                    "worker",
                    "localhost",
                    null,
                    null,
                    false,
                    null,
                    null,
                    workerAgentPort,
                    cpuCores,
                    workerMemoryInGb,
                    diskInGb,
                    containerName,
                    nodeAgentPort)
            );
        }

        var data = new InstanceConfig.InstanceData(
                instanceId,
                InstanceConfig.InstanceType.LOCAL_DOCKER,
                networkName,
                nodes,
                new InstanceConfig.InstanceInfo()
        );
        instanceConfig.add(data);
    }

    @Override
    public boolean destroy(String id) {
        var instance = instanceConfig.get(id);
        if (instance == null) {
            throw new IllegalArgumentException("No instance with id " + id + " to destroy.");
        }
        if (instance.getType() != InstanceConfig.InstanceType.LOCAL_DOCKER) {
            log.warn("Trying to destroy non local-docker instance.");
            return false;
        }

        var client = clients.get();
        // FIXME first workers, then master
        instance.getNodes()
                .values()
                .parallelStream()
                .map(InstanceConfig.InstanceNode::getContainerId)
                .forEach(containerId -> {
                    log.debug("Stopping container: '{}'.", containerId);
                    client.stopContainerCmd(containerId)
                            .exec();
                    log.debug("Removing container: '{}'.", containerId);
                    client.removeContainerCmd(containerId)
                            .exec();
                });

        log.debug("Removing network: '{}'.", instance.getNetworkName());
        client.removeNetworkCmd(instance.getNetworkName())
                .exec();

        return instanceConfig.remove(id) != null;
    }

    @Override
    public void destroyAll() {
        instanceConfig.getInstanceMap()
                .keySet()
                .parallelStream()
                .forEach(this::destroy);
    }

    @PreDestroy
    void destroy() {
        // TODO disable for persistent config
        log.info("PreDestroy " + this.getClass()
                .getSimpleName());

        destroyAll();
    }

    @SneakyThrows
    private Integer findOpenPort() {
        try (ServerSocket socket = new ServerSocket(0)) {
            return socket.getLocalPort();
        }
    }

    private HostConfig hostConfig(String networkName, String publishedAgentPort) {
        return new HostConfig()
                .withPortBindings(PortBinding.parse("127.0.0.1:" + publishedAgentPort + ":" + nodeAgentPort))
                .withExtraHosts("host.docker.internal:host-gateway")
                .withNetworkMode(networkName);
    }

    private List<String> prepareEnv() {
        return List.of("COORDINATOR_HOST=http://host.docker.internal", "COORDINATOR_PORT=" + coordinatorPort,
                "TZ=" + ZoneId.systemDefault().getId());
    }

}
