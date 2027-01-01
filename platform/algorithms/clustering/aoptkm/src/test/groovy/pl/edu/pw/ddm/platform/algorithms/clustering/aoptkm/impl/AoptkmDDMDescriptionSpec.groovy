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

    def "lists the only values allowed"() {
        expect:
        new AoptkmDDM().availableParameters()
                .findAll { it.onlyListed }
                .collectEntries { [it.key, it.options*.split(' - ')*.first()] } == [
                init_kmeans_method: ['k-means++', 'Random', 'Canopy', 'Farthest first']
        ]
    }

    def "tells the limits of every number but the seed"() {
        expect:
        new AoptkmDDM().availableParameters()
                .findAll { it.type in [Integer, Double] && !it.limits }*.key - 'seed' == []
    }

}
