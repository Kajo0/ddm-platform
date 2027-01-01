package pl.edu.pw.ddm.platform.core.instance

import com.github.dockerjava.api.DockerClient
import com.github.dockerjava.api.command.CreateContainerCmd
import com.github.dockerjava.api.command.CreateContainerResponse
import com.github.dockerjava.api.model.HostConfig
import pl.edu.pw.ddm.platform.core.instance.dto.InstanceSetupDto
import spock.lang.Specification

import java.time.ZoneId

class LocalInstanceCreatorSpec extends Specification {

    List<Map> containers = []
    InstanceConfig config = new InstanceConfig()

    def "publishes ports on 127.0.0.1 only"() {
        when:
        create(2)

        then:
        def bindings = containers.collectMany { it.host.portBindings.bindings.values().collectMany { it as List } }
        bindings.size() == 3
        bindings.every { it.hostIp == '127.0.0.1' }
    }

    def "workers report container name and 7100"() {
        when:
        def nodes = config.get(create(2)).nodes.values()

        then:
        nodes.every { it.internalAddress == it.name && it.internalAgentPort == '7100' }
        nodes.count { it.type == 'worker' } == 2
    }

    def "containers can reach the host"() {
        when:
        create(1)

        then:
        containers.every { it.host.extraHosts as List == ['host.docker.internal:host-gateway'] }
        containers.every { it.env == ['COORDINATOR_HOST=http://host.docker.internal', 'COORDINATOR_PORT=7000',
                                       "TZ=${ZoneId.systemDefault().id}"]*.toString() }
    }

    def "an instance can be created again with its old id"() {
        given:
        def first = create(1)
        def facade = new InstanceFacade(config, creator(), null, null, new InstanceSetupReader({ throw new IllegalStateException() }), null)
        def setup = new InstanceSetupDto(type: 'LOCAL_DOCKER', nodes: [
                new InstanceSetupDto.Node(type: 'master', cpu: 1, memoryInGb: 4, diskInGb: 5),
                new InstanceSetupDto.Node(type: 'worker', cpu: 1, memoryInGb: 2, diskInGb: 5),
                new InstanceSetupDto.Node(type: 'worker', cpu: 1, memoryInGb: 2, diskInGb: 5)])

        when:
        facade.recreate(first, setup)

        then:
        thrown(IllegalStateException)

        when:
        config.remove(first)
        facade.recreate(first, setup)

        then:
        def nodes = config.get(first).nodes.values()
        nodes.findAll { it.type == 'worker' }*.memory == [2, 2]
        nodes.find { it.type == 'master' }.memory == 4
        nodes.every { it.cpu == 1 && it.disk == 5 && it.name.endsWith(first) }
    }

    def "manual setup defaults internal address to address"() {
        given:
        def request = InstanceFacade.SetupRequest.builder()
                .ddmModel('central')
                .node(node('master', 'master', null, null))
                .node(node('worker', 'worker', 'inner', '7200'))
                .build()

        when:
        def nodes = new ManualInstanceSetupValidator(request).toInstanceData().nodes.values()

        then:
        def master = nodes.find { it.type == 'master' }
        master.internalAddress == 'host-master'
        master.internalAgentPort == '10050'
        def worker = nodes.find { it.type == 'worker' }
        worker.internalAddress == 'inner'
        worker.internalAgentPort == '7200'
    }

    private static InstanceFacade.SetupRequest.ManualSetupNode node(String name, String type, String internal,
            String internalPort) {
        InstanceFacade.SetupRequest.ManualSetupNode.builder()
                .name(name)
                .type(type)
                .address("host-$name")
                .port('1')
                .agentPort('10050')
                .internalAddress(internal)
                .internalAgentPort(internalPort)
                .cpu(2)
                .memoryInGb(2)
                .build()
    }

    private String create(int workers) {
        creator().create(workers, 1, 2, 2, null)
    }

    private LocalInstanceCreator creator() {
        def client = Stub(DockerClient)
        client.createContainerCmd(_) >> { container() }
        new LocalInstanceCreator(config, '7000', '7100', { client })
    }

    private CreateContainerCmd container() {
        def record = [:]
        containers << record
        def response = new CreateContainerResponse()
        response.id = "container-id-${containers.size()}-0123456789".toString()
        def command = Stub(CreateContainerCmd)
        command.withName(_) >> command
        command.withEnv(_ as List) >> { List args -> record.env = args[0]; command }
        command.withHostConfig(_) >> { HostConfig host -> record.host = host; command }
        command.exec() >> response
        command
    }

}
