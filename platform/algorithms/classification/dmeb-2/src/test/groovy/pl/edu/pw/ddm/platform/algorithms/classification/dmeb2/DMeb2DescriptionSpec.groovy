package pl.edu.pw.ddm.platform.algorithms.classification.dmeb2

import spock.lang.Specification

class DMeb2DescriptionSpec extends Specification {

    def "describes itself and every parameter it reads"() {
        given:
        def config = new DMeb2()

        expect:
        config.description()
        config.availableParameters()*.key == [
                'kernel', 'meb_clusters', 'knn_k', 'use_local_classifier', 'init_kmeans_method',
                'seed', 'local_method_for_svs_clusters', 'local_method_for_non_multiclass_clusters',
                'random_percent', 'close_to_percent', 'global_expand_percent', 'use_first_level_only',
                'global_normalization', 'debug'
        ]
        config.availableParameters().every { it.desc }
    }

    def "lists the only values allowed"() {
        expect:
        new DMeb2().availableParameters()
                .findAll { it.onlyListed }
                .collectEntries { [it.key, it.options*.split(' - ')*.first()] } == [
                kernel: ['rbf', 'linear'],
                init_kmeans_method: ['k-means++', 'Random', 'Canopy', 'Farthest first'],
                local_method_for_svs_clusters: ['all_with_svs', 'all_with', 'close_to', 'random', 'leave_border',
                                              'svs_only', 'just_random'],
                local_method_for_non_multiclass_clusters: ['squash_to_centroid', 'squash_to_median', 'random', 'leave_border',
                                                         'metrics_collect']
        ]
    }

    def "tells the limits of every number but the seed"() {
        expect:
        new DMeb2().availableParameters()
                .findAll { it.type in [Integer, Double] && !it.limits }*.key - 'seed' == []
    }

}
