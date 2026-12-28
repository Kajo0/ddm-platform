package pl.edu.pw.ddm.platform.core.coordinator

import org.springframework.mock.web.MockMultipartFile
import pl.edu.pw.ddm.platform.core.algorithm.AlgorithmFacade
import spock.lang.Specification

class AlgorithmCommandControllerSpec extends Specification {

    def controller = new AlgorithmCommandController(Stub(AlgorithmFacade) { load(_) >> 'id' })

    def "accepts a jar with the content type '#type'"() {
        expect:
        controller.loadAlgorithm(new MockMultipartFile('file', 'algorithm.jar', type, new byte[1])) == 'id'

        where:
        type << ['application/x-java-archive', 'application/java-archive', 'application/octet-stream', null]
    }

    def "rejects a file that is not a jar"() {
        when:
        controller.loadAlgorithm(new MockMultipartFile('file', 'data.csv', 'text/csv', new byte[1]))

        then:
        thrown(IllegalStateException)
    }

}
