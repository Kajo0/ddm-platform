package pl.edu.pw.ddm.platform.core.algorithm

import pl.edu.pw.ddm.platform.core.FixtureJar
import pl.edu.pw.ddm.platform.core.fixture.FixtureClustering
import pl.edu.pw.ddm.platform.core.fixture.FixtureDescribedAlgorithm
import pl.edu.pw.ddm.platform.core.fixture.FixtureUndescribedAlgorithm
import pl.edu.pw.ddm.platform.core.util.ParamDescription
import pl.edu.pw.ddm.platform.interfaces.ParamLimit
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

    def "reads how an algorithm describes itself"() {
        when:
        def result = new ProcessorPackageEvaluator().callForAlgorithmConfig(FixtureJar.of(FixtureClustering, FixtureDescribedAlgorithm))

        then:
        result.description == 'Finds groups.'
        result.onlyNumerical
        !result.onlyNominal
        result.onlyNumericLabels
        !result.onlySingleNode
        result.parameters*.name == ['groups', 'epsilon', 'method', 'debug']
        with(result.parameters[0]) {
            type == 'Integer'
            defaultValue == null
            startValue == '${label-count}'
            description == 'Number of groups'
            values == [new ParamDescription.Value('3', 'three groups')]
            !onlyListed
            limits == [new ParamLimit('>=', '1')]
            specialValues == ['-1']
        }
        result.parameters[1].defaultValue == '0.1'
        result.parameters[1].startValue == null
        result.parameters[1].values == []
        result.parameters[1].limits == []
        result.parameters[1].specialValues == []
        result.parameters[2].onlyListed
        result.parameters[2].values == [new ParamDescription.Value('k-means++', 'spread - over the data'),
                                        new ParamDescription.Value('Farthest first', null)]
        result.parameters[3].onlyListed
        result.parameters[3].values*.value == ['true', 'false']
    }

    def "an algorithm that describes nothing has no parameters"() {
        when:
        def result = new ProcessorPackageEvaluator().callForAlgorithmConfig(FixtureJar.of(FixtureClustering, FixtureUndescribedAlgorithm))

        then:
        result.description == ''
        result.parameters == null
    }

}
