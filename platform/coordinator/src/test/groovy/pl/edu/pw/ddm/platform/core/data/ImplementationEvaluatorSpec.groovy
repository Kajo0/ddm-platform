package pl.edu.pw.ddm.platform.core.data

import pl.edu.pw.ddm.platform.core.FixtureJar
import pl.edu.pw.ddm.platform.core.fixture.FixtureDistance
import spock.lang.Specification

class ImplementationEvaluatorSpec extends Specification {

    def "finds a distance function inside a jar"() {
        expect:
        new ImplementationEvaluator()
                .callForDistanceFunctionName(FixtureJar.of(FixtureDistance))
                .implName == 'fixture-distance'
    }

}
