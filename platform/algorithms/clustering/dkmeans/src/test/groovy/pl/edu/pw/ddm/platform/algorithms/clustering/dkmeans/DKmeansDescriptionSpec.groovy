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

    def "lists the only values allowed"() {
        expect:
        new DKmeans().availableParameters()
                .findAll { it.onlyListed }
                .collectEntries { [it.key, it.options*.split(' - ')*.first()] } == [
                init_kmeans_method: ['k-means++', 'Random', 'Canopy', 'Farthest first']
        ]
    }

    def "tells the limits of every number but the seed"() {
        expect:
        new DKmeans().availableParameters()
                .findAll { it.type in [Integer, Double] && !it.limits }*.key - 'seed' == []
    }

}
