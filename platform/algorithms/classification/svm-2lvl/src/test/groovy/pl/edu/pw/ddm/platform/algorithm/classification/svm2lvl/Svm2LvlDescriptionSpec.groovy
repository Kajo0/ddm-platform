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

}
