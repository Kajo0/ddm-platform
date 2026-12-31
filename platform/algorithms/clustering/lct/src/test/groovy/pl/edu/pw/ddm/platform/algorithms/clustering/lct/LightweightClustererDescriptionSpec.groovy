package pl.edu.pw.ddm.platform.algorithms.clustering.lct

import spock.lang.Specification

class LightweightClustererDescriptionSpec extends Specification {

    def "describes itself and every parameter it reads"() {
        given:
        def config = new LightweightClusterer()

        expect:
        config.description()
        config.availableParameters()*.key == ['groups', 'iterations', 'init_kmeans_method', 'b', 'seed']
        config.availableParameters().every { it.desc }
    }

}
