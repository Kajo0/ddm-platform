package pl.edu.pw.ddm.platform.core.algorithm

import pl.edu.pw.ddm.platform.core.FixtureJar
import pl.edu.pw.ddm.platform.core.fixture.FixtureClustering
import spock.lang.Specification

class ProcessorPackageEvaluatorSpec extends Specification {

    def "finds a mining method inside a jar"() {
        when:
        def result = new ProcessorPackageEvaluator().callForPackageName(FixtureJar.of(FixtureClustering))

        then:
        result.packageName == FixtureClustering.packageName
        result.algorithmName == 'fixture'
        result.algorithmType == 'clustering'
    }

}
