package pl.edu.pw.ddm.platform.algorithms.clustering.aoptkm.impl

import spock.lang.Specification

class AoptkmDDMDescriptionSpec extends Specification {

    def "describes itself and every parameter it reads"() {
        given:
        def config = new AoptkmDDM()

        expect:
        config.description()
        config.availableParameters()*.key == [
                'groups', 'iterations', 'epsilon', 'init_kmeans_method', 'seed', 'noOneGroup',
                'minKGroups', 'exactKGroups', 'increaseModel'
        ]
        config.availableParameters().every { it.desc }
    }

}
