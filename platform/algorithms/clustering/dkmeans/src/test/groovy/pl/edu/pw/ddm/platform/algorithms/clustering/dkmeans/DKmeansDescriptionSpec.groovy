package pl.edu.pw.ddm.platform.algorithms.clustering.dkmeans

import spock.lang.Specification

class DKmeansDescriptionSpec extends Specification {

    def "describes itself and every parameter it reads"() {
        given:
        def config = new DKmeans()

        expect:
        config.description()
        config.availableParameters()*.key == ['groups', 'iterations', 'init_kmeans_method', 'seed']
        config.availableParameters().every { it.desc }
    }

}
