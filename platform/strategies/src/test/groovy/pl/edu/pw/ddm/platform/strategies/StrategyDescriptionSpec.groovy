package pl.edu.pw.ddm.platform.strategies

import pl.edu.pw.ddm.platform.strategies.conceptdrift.ConceptDriftPartitionerStrategy
import pl.edu.pw.ddm.platform.strategies.conceptshift.ConceptShiftPartitionerStrategy
import pl.edu.pw.ddm.platform.strategies.covariateshift.CovariateShiftPartitionerStrategy
import pl.edu.pw.ddm.platform.strategies.mostof.MostOfOnePlusSomePartitionerStrategy
import spock.lang.Specification

class StrategyDescriptionSpec extends Specification {

    def "#name describes itself and every parameter it reads"() {
        expect:
        strategy.name() == name
        strategy.description()
        strategy.availableParameters()*.key == params
        strategy.availableParameters().every { it.desc }
        strategy.changesFeatures() == changesFeatures

        where:
        strategy                                   | name                    | changesFeatures | params
        new UniformPartitionerStrategy()           | 'uniform'               | false           | []
        new SeparateByLabelsPartitionerStrategy()  | 'separate-labels'       | false           | ['labels']
        new MostOfOnePlusSomePartitionerStrategy() | 'most-of-one-plus-some' | false           | ['additionalClassesNumber', 'emptyWorkerFill', 'fillEmptyButPercent', 'additionalClassesPercent']
        new UnbalancedPartitionerStrategy()        | 'unbalancedness'        | false           | ['proportional', 'nodeThreshold', 'unbalancedness']
        new CovariateShiftPartitionerStrategy()    | 'covariate-shift'       | true            | ['attribute', 'shift', 'splits', 'method']
        new ConceptDriftPartitionerStrategy()      | 'concept-drift'         | true            | ['drifts', 'discreteRanges', 'label']
        new ConceptShiftPartitionerStrategy()      | 'concept-shift'         | true            | ['shifts', 'label']
    }

    def "lists the only values allowed"() {
        expect:
        listed(new UnbalancedPartitionerStrategy()) == [proportional: ['1', '0']]
        listed(new CovariateShiftPartitionerStrategy()) == [method: ['0', '1', '2', '3', '4', '5']]
        listed(new MostOfOnePlusSomePartitionerStrategy()) == [:]
    }

    private static listed(strategy) {
        strategy.availableParameters()
                .findAll { it.onlyListed }
                .collectEntries { [it.key, it.options*.split(' - ')*.first()] }
    }

}
