package ddm.sample

import spock.lang.Specification

class RandomClassifierDescriptionSpec extends Specification {

    def "describes itself and every parameter it reads"() {
        given:
        def config = new RandomClassifier()

        expect:
        config.description()
        config.availableParameters()*.key == []
        config.availableParameters().every { it.desc }
    }

}
