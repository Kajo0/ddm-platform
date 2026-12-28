package pl.edu.pw.ddm.platform.core.instance

import pl.edu.pw.ddm.platform.core.util.Json
import spock.lang.Specification

class InstanceConfigSpec extends Specification {

    def config = new InstanceConfig()

    def setup() {
        config.add(new InstanceConfig.InstanceData('i', InstanceConfig.InstanceType.LOCAL_DOCKER, 'net', [:],
                new InstanceConfig.InstanceInfo()))
    }

    def "keeps label counts of scattered data"() {
        when:
        config.updateData('i', 'd', 'uniform', null, null, 1L, [w1: [a: 2L]])

        then:
        json().i.info.dataScatter.d.labelCounts == [w1: [a: 2]]
    }

    def "keeps distance functions sent to the instance once"() {
        when:
        2.times { config.updateDistanceFunction('i', 'f') }

        then:
        json().i.info.distanceFunctionScatter == ['f']
    }

    private json() {
        Json.FILE.readValue(Json.FILE.writeValueAsString(config.instanceMap), Map)
    }

}
