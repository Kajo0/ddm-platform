package pl.edu.pw.ddm.platform.core.data

import pl.edu.pw.ddm.platform.core.FixtureJar
import pl.edu.pw.ddm.platform.core.fixture.FixtureDescribedStrategy
import pl.edu.pw.ddm.platform.core.fixture.FixtureDistance
import pl.edu.pw.ddm.platform.core.fixture.FixtureUndescribedStrategy
import pl.edu.pw.ddm.platform.core.util.ParamDescription
import pl.edu.pw.ddm.platform.interfaces.ParamLimit
import spock.lang.Specification

class ImplementationEvaluatorSpec extends Specification {

    def "finds a distance function inside a jar"() {
        expect:
        new ImplementationEvaluator()
                .callForDistanceFunctionName(FixtureJar.of(FixtureDistance))
                .implName == 'fixture-distance'
    }

    def "reads how a strategy describes itself"() {
        when:
        def result = new ImplementationEvaluator()
                .callForPartitionerStrategyDescription(FixtureJar.of(FixtureDescribedStrategy))

        then:
        result.strategyName == 'fixture-strategy'
        result.packageName == FixtureDescribedStrategy.packageName
        result.description == 'Splits the data.'
        result.usesDistanceFunction
        result.changesFeatures
        with(result.parameters[0]) {
            name == 'share'
            type == 'Double'
            defaultValue == '0.5'
            startValue == '0.7'
            values == [new ParamDescription.Value('0.7', 'most of it')]
            !onlyListed
            limits == [ParamLimit.above('0'), ParamLimit.below('${node-count}')]
        }
    }

    def "a strategy that describes nothing has no parameters"() {
        when:
        def result = new ImplementationEvaluator()
                .callForPartitionerStrategyDescription(FixtureJar.of(FixtureUndescribedStrategy))

        then:
        result.description == ''
        result.parameters == null
        !result.usesDistanceFunction
    }

}
