package pl.edu.pw.ddm.platform.core.instance;

import java.net.InetAddress;
import java.net.UnknownHostException;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import com.google.common.base.Preconditions;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.NonNull;
import lombok.RequiredArgsConstructor;
import lombok.Singular;
import lombok.Value;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.env.Environment;
import org.springframework.core.env.Profiles;
import org.springframework.stereotype.Service;
import pl.edu.pw.ddm.platform.core.instance.dto.InstanceAddrDto;
import pl.edu.pw.ddm.platform.core.instance.dto.InstanceSetupDto;
import pl.edu.pw.ddm.platform.core.util.Json;
import pl.edu.pw.ddm.platform.core.util.ProfileConstants;
import tools.jackson.core.JacksonException;

@Slf4j
@Service
@RequiredArgsConstructor
public class InstanceFacade {

    private final InstanceConfig instanceConfig;
    private final InstanceCreator creator;
    private final StatusProvider statusProvider;
    private final SetupUpdater setupUpdater;
    private final InstanceSetupReader setupReader;
    private final Environment env;

    @org.springframework.beans.factory.annotation.Value("${communiaction.node-agent-port}")
    private String nodeAgentPort;

    public String setup(@NonNull SetupRequest request) {
        ManualInstanceSetupValidator validator = new ManualInstanceSetupValidator(request);
        validator.validate();

        var data = validator.toInstanceData();
        log.info("Setup instance config: '{}'.", data);
        instanceConfig.add(data);

        return data.getId();
    }

    public String create(@NonNull CreateRequest request) {
        return creator.create(request.workerNodes, request.cpuCount, request.workerMemoryInGb, request.masterMemoryInGb,
                request.diskInGb);
    }

    public boolean exists(@NonNull String instanceId) {
        return instanceConfig.get(instanceId) != null;
    }

    public InstanceSetupDto describeSetup(@NonNull String instanceId) {
        var instance = instanceConfig.get(instanceId);
        Preconditions.checkArgument(instance != null, "No instance with id: %s", instanceId);
        return setupReader.read(instance);
    }

    public void recreate(@NonNull String instanceId, @NonNull InstanceSetupDto setup) {
        Preconditions.checkState(InstanceConfig.InstanceType.LOCAL_DOCKER.name()
                .equals(setup.getType()), "Only an instance in local Docker can be recreated.");
        Preconditions.checkState(!exists(instanceId), "Instance '%s' still exists.", instanceId);
        var master = onlyOneKind(setup, "master");
        var worker = onlyOneKind(setup, "worker");
        int workers = (int) setup.getNodes()
                .stream()
                .filter(node -> "worker".equals(node.getType()))
                .count();
        creator.create(instanceId, workers, worker.getCpu(), worker.getMemoryInGb(), master.getMemoryInGb(),
                worker.getDiskInGb());
    }

    private static InstanceSetupDto.Node onlyOneKind(InstanceSetupDto setup, String type) {
        return setup.getNodes()
                .stream()
                .filter(node -> type.equals(node.getType()))
                .findFirst()
                .orElseThrow(() -> new IllegalStateException("No " + type + " in the recorded instance."));
    }

    public String destroy(@NonNull DestroyRequest request) {
        return creator.destroy(request.instanceId) ? "ok" : "nook";
    }

    public String destroyAll() {
        creator.destroyAll();
        return "ok";
    }

    public List<InstanceAddrDto> addresses(@NonNull AddressRequest request) {
        // TODO NPE fix add checks somewhere
        List<InstanceAddrDto> addr = instanceConfig.get(request.instanceId)
                .getNodes()
                .values()
                .stream()
                .map(InstanceConfigMapper.INSTANCE::map)
                .collect(Collectors.toUnmodifiableList());

        // TODO debug - remove on release
        if (env.acceptsProfiles(Profiles.of(ProfileConstants.LOCAL_MASTER))) {
            InstanceAddrDto masterAddr = addr.stream()
                    .filter(InstanceAddrDto::isMaster)
                    .findFirst()
                    .orElseThrow(() -> new IllegalStateException("No master node found for instance: " + request.instanceId));
            try {
                masterAddr.setAddress(InetAddress.getLocalHost().getHostAddress());
                masterAddr.setAgentPort(nodeAgentPort);
            } catch (UnknownHostException e) {
                log.error("Getting localhost address error.", e);
            }
        }

        return addr;
    }

    public boolean status(@NonNull StatusRequest request) {
        return instanceConfig.get(request.instanceId)
                .getNodes()
                .values()
                .stream()
                .allMatch(n -> {
                    boolean status = statusProvider.checkStatus(n);
                    instanceConfig.updateAlive(request.instanceId, n.getId(), status);
                    return status;
                });
    }

    public boolean updateConfig(@NonNull UpdateConfigRequest request) {
        var instance = instanceConfig.get(request.instanceId);
        var nodes = instance.getNodes()
                .values();

        nodes.forEach(n -> {
            var config = statusProvider.collectConfig(n);
            instanceConfig.updateLocalhostName(request.instanceId, n.getId(), config.getLocalHostName());
            instanceConfig.updateLocalhostIp(request.instanceId, n.getId(), config.getLocalHostIp());
        });

        return nodes.stream()
                .allMatch(node -> setupUpdater.updateSetup(instance, node));
    }

    public boolean updateAlgorithmScatter(@NonNull InstanceFacade.AlgorithmScatteredRequest request) {
        var instance = instanceConfig.get(request.instanceId);
        Preconditions.checkNotNull(instance, "No instance with id '%s'.", request.instanceId);

        var inserted = instanceConfig.updateAlgorithm(request.instanceId, request.algorithmId);
        if (inserted) {
            log.info("Algorithm '{}' scatter info inserted for instance '{}'.", request.instanceId,
                    request.algorithmId);
        } else {
            log.info("Algorithm '{}' scatter info already present for instance '{}'.", request.instanceId,
                    request.algorithmId);
        }
        return inserted;
    }

    public void algorithmUpdate(String algorithmId) {
        log.info("Clearing algorithm '{}' from config.", algorithmId);
        instanceConfig.clearAlgorithm(algorithmId);
    }

    public boolean updateDistanceFunctionScatter(@NonNull String instanceId, @NonNull String distanceFunctionId) {
        Preconditions.checkNotNull(instanceConfig.get(instanceId), "No instance with id '%s'.", instanceId);
        return instanceConfig.updateDistanceFunction(instanceId, distanceFunctionId);
    }

    public boolean updateDataScatter(@NonNull DataScatteredRequest request) {
        var instance = instanceConfig.get(request.instanceId);
        Preconditions.checkNotNull(instance, "No instance with id '%s'.", request.instanceId);

        var updated = instanceConfig.updateData(
                request.instanceId,
                request.dataId,
                request.strategyName,
                request.strategyParams,
                request.distanceFunction,
                request.seed,
                request.labelCounts
        );
        if (updated) {
            log.info("Data '{}' scatter info already present for instance '{}'.", request.instanceId,
                    request.dataId);
        } else {
            log.info("Data '{}' scatter info inserted for instance '{}'.", request.instanceId,
                    request.dataId);
        }
        return updated;
    }

    // TODO think about structured response
    public String dataScatter(@NonNull DataScatterRequest request) {
        var info = instanceConfig.get(request.instanceId)
                .getInfo()
                .getDataScatter()
                .get(request.dataId);
        try {
            return Json.FILE.writeValueAsString(info);
        } catch (JacksonException e) {
            return String.valueOf(info);
        }
    }

    // TODO remove debug
    public String info() {
        try {
            return Json.FILE.writeValueAsString(instanceConfig.getInstanceMap());
        } catch (JacksonException e) {
            return instanceConfig.getInstanceMap()
                    .toString();
        }
    }

    @Getter
    @Builder
    public static class SetupRequest {

        @NonNull
        private final String ddmModel;

        @Singular("node")
        private final List<ManualSetupNode> nodes;

        @Getter
        @Builder
        @NoArgsConstructor
        @AllArgsConstructor
        public static class ManualSetupNode {

            private String name;

            @NonNull
            private String type;

            @NonNull
            private String address;

            @NonNull
            private String port;

            private String uiPort;

            @NonNull
            private String agentPort;

            @NonNull
            private Integer cpu;

            @NonNull
            private Integer memoryInGb;

            private String internalAddress;

            private String internalAgentPort;
        }

    }

    @Builder
    public static class CreateRequest {

        @NonNull
        private final String ddmModel;

        @NonNull
        private final Integer workerNodes;

        private final Integer cpuCount;
        private final Integer workerMemoryInGb;
        private final Integer masterMemoryInGb;
        private final Integer diskInGb;
    }

    @Value(staticConstructor = "of")
    public static class DestroyRequest {

        @NonNull
        private final String instanceId;
    }

    @Value(staticConstructor = "of")
    public static class AddressRequest {

        @NonNull
        private final String instanceId;
    }

    @Value(staticConstructor = "of")
    public static class StatusRequest {

        @NonNull
        private final String instanceId;
    }

    @Value(staticConstructor = "of")
    public static class UpdateConfigRequest {

        @NonNull
        private final String instanceId;
    }

    @Value(staticConstructor = "of")
    public static class AlgorithmScatteredRequest {

        @NonNull
        private final String instanceId;

        @NonNull
        private final String algorithmId;
    }

    @Builder
    public static class DataScatteredRequest {

        @NonNull
        private final String instanceId;

        @NonNull
        private final String dataId;

        private final String strategyName;
        private final String strategyParams;
        private final String distanceFunction;
        private final Long seed;
        private final Map<String, Map<String, Long>> labelCounts;
    }

    @Value(staticConstructor = "of")
    public static class DataScatterRequest {

        @NonNull
        private final String instanceId;

        @NonNull
        private final String dataId;
    }

}
