package pl.edu.pw.ddm.platform.algorithm.classification.svm2lvl

import spock.lang.Specification

class Svm2LvlDescriptionSpec extends Specification {

    def "describes itself and every parameter it reads"() {
        given:
        def config = new Svm2Lvl()

        expect:
        config.description()
        config.availableParameters()*.key == [
                'kernel', 'groups', 'knn_k', 'local_method_name', 'first_level_classification_result',
                'use_local_classifier', 'init_kmeans_method', 'seed', 'random_percent',
                'global_expand_percent', 'local_filtering_method', 'local_filtering_percent',
                'each_votes', 'use_first_global_level_only', 'global_normalization', 'debug'
        ]
        config.availableParameters().every { it.desc }
    }

    def "lists the only values allowed"() {
        expect:
        new Svm2Lvl().availableParameters()
                .findAll { it.onlyListed }
                .collectEntries { [it.key, it.options*.split(' - ')*.first()] } == [
                kernel: ['rbf', 'linear'],
                local_method_name: ['only_with_svs', 'centroids', 'centroids_with_svs', 'centroids_add_random',
                                  'centroids_per_class', 'centroids_per_class_add_random', 'centroid_with_metrics',
                                  'convex_hull', 'convex_hull_add_random', 'just_random'],
                init_kmeans_method: ['k-means++', 'Random', 'Canopy', 'Farthest first'],
                local_filtering_method: ['none', 'random', 'class_random', 'partitioning_random']
        ]
    }

    def "tells the limits of every number but the seed"() {
        expect:
        new Svm2Lvl().availableParameters()
                .findAll { it.type in [Integer, Double] && !it.limits }*.key - 'seed' == []
    }

}
