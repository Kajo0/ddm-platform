package ddm.sample

import spock.lang.Specification

class WekaClassifierDescriptionSpec extends Specification {

    def "describes itself and every parameter it reads"() {
        given:
        def config = new WekaClassifier()

        expect:
        config.description()
        config.availableParameters()*.key == ['kernel', 'seed', 'options']
        config.availableParameters().every { it.desc }
    }

}
