package pl.edu.pw.ddm.platform.algorithm.classification.naivebayes

import spock.lang.Specification

class NaiveBayesDescriptionSpec extends Specification {

    def "describes itself and every parameter it reads"() {
        given:
        def config = new NaiveBayes()

        expect:
        config.description()
        config.availableParameters()*.key == []
        config.availableParameters().every { it.desc }
    }

}
