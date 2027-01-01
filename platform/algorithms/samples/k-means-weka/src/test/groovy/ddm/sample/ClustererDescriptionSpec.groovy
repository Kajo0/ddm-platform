package ddm.sample

import spock.lang.Specification

class ClustererDescriptionSpec extends Specification {

    def "describes itself and every parameter it reads"() {
        given:
        def config = new Clusterer()

        expect:
        config.description()
        config.availableParameters()*.key == ['groups', 'iterations', 'preCalcCentroids', 'init_kmeans_method', 'seed']
        config.availableParameters().every { it.desc }
    }

    def "lists the only values allowed"() {
        expect:
        new Clusterer().availableParameters()
                .findAll { it.onlyListed }
                .collectEntries { [it.key, it.options*.split(' - ')*.first()] } == [
                init_kmeans_method: ['k-means++', 'Random', 'Canopy', 'Farthest first']
        ]
    }

    def "tells the limits of every number but the seed"() {
        expect:
        new Clusterer().availableParameters()
                .findAll { it.type in [Integer, Double] && !it.limits }*.key - 'seed' == []
    }

}
