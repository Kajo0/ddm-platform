package pl.edu.pw.ddm.platform.core.instance;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Comparator;
import java.util.function.Supplier;

import com.github.dockerjava.api.DockerClient;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import pl.edu.pw.ddm.platform.core.instance.dto.InstanceSetupDto;

@Slf4j
@Service
class InstanceSetupReader {

    private static final String JAVA_VERSION = "JAVA_VERSION=";

    private final Supplier<DockerClient> clients;

    @Autowired
    InstanceSetupReader() {
        this(DockerClients::create);
    }

    InstanceSetupReader(Supplier<DockerClient> clients) {
        this.clients = clients;
    }

    InstanceSetupDto read(InstanceConfig.InstanceData instance) {
        boolean local = instance.getType() == InstanceConfig.InstanceType.LOCAL_DOCKER;
        var client = local ? clients.get() : null;
        var setup = new InstanceSetupDto();
        setup.setType(instance.getType()
                .name());
        setup.setNodes(instance.getNodes()
                .values()
                .stream()
                .sorted(Comparator.comparing(InstanceConfig.InstanceNode::getType)
                        .thenComparing(InstanceConfig.InstanceNode::getName, Comparator.nullsLast(Comparator.naturalOrder())))
                .map(node -> read(node, client))
                .toList());
        if (local) {
            setup.setHost(host(client));
        }
        return setup;
    }

    private InstanceSetupDto.Node read(InstanceConfig.InstanceNode node, DockerClient client) {
        var setup = new InstanceSetupDto.Node();
        setup.setType(node.getType());
        setup.setCpu(node.getCpu());
        setup.setMemoryInGb(node.getMemory());
        setup.setDiskInGb(node.getDisk());
        if (client != null) {
            try {
                var container = client.inspectContainerCmd(node.getContainerId())
                        .exec();
                setup.setImage(container.getImageId());
                setup.setJava(Arrays.stream(container.getConfig()
                                .getEnv())
                        .filter(variable -> variable.startsWith(JAVA_VERSION))
                        .map(variable -> variable.substring(JAVA_VERSION.length()))
                        .findFirst()
                        .orElse(null));
            } catch (RuntimeException e) {
                log.warn("Image of node '{}' is not known.", node.getName(), e);
            }
        }
        return setup;
    }

    private InstanceSetupDto.Host host(DockerClient client) {
        try {
            var info = client.infoCmd()
                    .exec();
            var host = new InstanceSetupDto.Host();
            host.setCores(info.getNCPU());
            host.setMemoryInBytes(info.getMemTotal());
            host.setSystem(info.getOperatingSystem());
            host.setDocker(info.getServerVersion());
            host.setProcessor(processor());
            return host;
        } catch (RuntimeException e) {
            log.warn("The Docker host is not known.", e);
            return null;
        }
    }

    private static String processor() {
        try (var lines = Files.lines(Path.of("/proc/cpuinfo"))) {
            return lines.filter(line -> line.startsWith("model name"))
                    .map(line -> line.substring(line.indexOf(':') + 1)
                            .trim())
                    .findFirst()
                    .orElse(null);
        } catch (IOException e) {
            return null;
        }
    }

}
