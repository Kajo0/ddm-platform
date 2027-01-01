package pl.edu.pw.ddm.platform.algorithms.clustering.dbirch

import spock.lang.Specification

class DBirchConfigDescriptionSpec extends Specification {

    def "describes itself and every parameter it reads"() {
        given:
        def config = new DBirchConfig()

        expect:
        config.description()
        config.availableParameters()*.key == ['groups', 'g_groups', 'branching_factor', 'threshold', 'g_threshold']
        config.availableParameters().every { it.desc }
    }

    def "tells the limits of every number but the seed"() {
        expect:
        new DBirchConfig().availableParameters()
                .findAll { it.type in [Integer, Double] && !it.limits }*.key - 'seed' == []
    }

}
