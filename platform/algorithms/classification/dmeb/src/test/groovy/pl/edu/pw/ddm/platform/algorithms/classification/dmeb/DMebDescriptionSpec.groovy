package pl.edu.pw.ddm.platform.algorithms.classification.dmeb

import spock.lang.Specification

class DMebDescriptionSpec extends Specification {

    def "describes itself and every parameter it reads"() {
        given:
        def config = new DMeb()

        expect:
        config.description()
        config.availableParameters()*.key == ['kernel', 'meb_clusters', 'init_kmeans_method', 'seed', 'debug']
        config.availableParameters().every { it.desc }
    }

    def "lists the only values allowed"() {
        expect:
        new DMeb().availableParameters()
                .findAll { it.onlyListed }
                .collectEntries { [it.key, it.options*.split(' - ')*.first()] } == [
                kernel: ['rbf', 'linear'],
                init_kmeans_method: ['k-means++', 'Random', 'Canopy', 'Farthest first']
        ]
    }

    def "tells the limits of every number but the seed"() {
        expect:
        new DMeb().availableParameters()
                .findAll { it.type in [Integer, Double] && !it.limits }*.key - 'seed' == []
    }

}
