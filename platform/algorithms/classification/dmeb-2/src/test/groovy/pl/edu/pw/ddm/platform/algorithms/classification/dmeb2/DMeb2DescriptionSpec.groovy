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

}
