package pl.edu.pw.ddm.platform.core.execution

import org.springframework.util.MultiValueMap
import org.springframework.web.client.RestTemplate
import pl.edu.pw.ddm.platform.core.instance.dto.InstanceAddrDto
import spock.lang.Specification

class InMemoryExecutionStarterSpec extends Specification {

    def "master memory is sent for the driver next to the worker memory"() {
        given:
        def sent = null
        def rest = new RestTemplate() {
            @Override
            <T> T postForObject(String url, Object request, Class<T> type, Object... variables) {
                sent = request
                'exec' as T
            }
        }
        def master = new InstanceAddrDto(type: 'master', address: 'localhost', agentPort: '1', memory: 4)

        when:
        new InMemoryExecutionStarter(rest).start(master, 'i', 'a', 't', null, null, 'none', 1, 2, [:])

        then:
        (sent as MultiValueMap).getFirst('memoryInGb') == '2'
        (sent as MultiValueMap).getFirst('driverMemoryInGb') == '4'
    }

}
