package pl.edu.pw.ddm.platform.core.instance;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.Value;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Service;
import pl.edu.pw.ddm.platform.core.util.Json;
import tools.jackson.core.JacksonException;

@Service
class InstanceConfig {

    @Getter
    private final Map<String, InstanceData> instanceMap = new ConcurrentHashMap<>();

    InstanceData add(InstanceData data) {
        return instanceMap.put(data.id, data);
    }

    InstanceData get(String id) {
        return instanceMap.get(id);
    }

    InstanceData remove(String id) {
        return instanceMap.remove(id);
    }

    boolean updateAlive(String id, String nodeId, boolean alive) {
        InstanceNode node = node(id, nodeId);
        boolean previous = node.alive;
        node.alive = alive;

        return previous != alive;
    }

    boolean updateLocalhostName(String id, String nodeId, String name) {
        InstanceNode node = node(id, nodeId);
        String previous = node.localhostName;
        node.localhostName = name;

        return !StringUtils.equals(previous, name);
    }

    boolean updateLocalhostIp(String id, String nodeId, String ip) {
        InstanceNode node = node(id, nodeId);
        String previous = node.localhostIp;
        node.localhostIp = ip;

        return !StringUtils.equals(previous, ip);
    }

    boolean updateAlgorithm(String id, String algorithmId) {
        var scatter = instanceMap.get(id)
                .info
                .algorithmScatter;
        if (scatter.contains(algorithmId)) {
            return false;
        } else {
            return scatter.add(algorithmId);
        }
    }

    public void clearAlgorithm(String algorithmId) {
        instanceMap.values()
                .stream()
                .map(InstanceData::getInfo)
                .map(InstanceInfo::getAlgorithmScatter)
                .forEach(as -> as.remove(algorithmId));
    }

    boolean updateDistanceFunction(String id, String distanceFunctionId) {
        var scatter = instanceMap.get(id)
                .info
                .distanceFunctionScatter;
        return !scatter.contains(distanceFunctionId) && scatter.add(distanceFunctionId);
    }

    boolean updateData(String id, String dataId, String strategyName, String strategyParams, String distanceFunction,
                       Long seed, Map<String, Map<String, Long>> labelCounts) {
        var scatter = InstanceInfo.ScatteringInfo.of(strategyName, strategyParams, distanceFunction, seed, labelCounts);
        return instanceMap.get(id)
                .info
                .dataScatter
                .put(dataId, scatter) != null;
    }

    private InstanceNode node(String id, String nodeId) {
        return instanceMap.get(id)
                .nodes
                .get(nodeId);
    }

    @Value
    static class InstanceData {

        private String id;
        private InstanceType type;
        private String networkName;
        private Map<String, InstanceNode> nodes;
        private InstanceInfo info;

        @Override
        public String toString() {
            try {
                return Json.FILE.writeValueAsString(this);
            } catch (JacksonException e) {
                return super.toString();
            }
        }
    }

    // TODO make it more immutable and allow update only certain fields
    @Getter
    @AllArgsConstructor
    static class InstanceNode {

        private String id;
        private String containerId;
        private String name;
        private String type;
        private String address;
        private String localhostName;
        private String localhostIp;
        private boolean alive;
        private String port;
        private String uiPort;
        private String agentPort;
        private Integer cpu;
        private Integer memory;
        private Integer disk;
        private String internalAddress;
        private String internalAgentPort;

        @Override
        public String toString() {
            try {
                return Json.FILE.writeValueAsString(this);
            } catch (JacksonException e) {
                return super.toString();
            }
        }
    }

    @Getter
    static class InstanceInfo {

        private Map<String, ScatteringInfo> dataScatter = new HashMap<>();
        private List<String> algorithmScatter = new ArrayList<>();
        private List<String> distanceFunctionScatter = new ArrayList<>();

        @Getter
        @Value(staticConstructor = "of")
        static class ScatteringInfo {

            private String strategyName;
            private String strategyParams;
            private String distanceFunction;
            private Long seed;
            private Map<String, Map<String, Long>> labelCounts;
        }

        @Override
        public String toString() {
            try {
                return Json.FILE.writeValueAsString(this);
            } catch (JacksonException e) {
                return super.toString();
            }
        }
    }

    enum InstanceType {
        LOCAL_DOCKER,
        MANUAL_SETUP
    }

}
