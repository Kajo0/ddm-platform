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

    def "tells the limits of numbers"() {
        expect:
        limits(new UnbalancedPartitionerStrategy()) == [nodeThreshold: '>= 1, < ${node-count}', unbalancedness: '> 0, <= 0.5']
        limits(new CovariateShiftPartitionerStrategy()) == [shift: '> 0, <= 0.5, <= 1 / ${splits}', splits: '>= 2, or -1']
        limits(new ConceptDriftPartitionerStrategy()) == [drifts: '>= 2, <= ${node-count}, or -1', discreteRanges: '>= 2, or -1']
        limits(new ConceptShiftPartitionerStrategy()) == [shifts: '>= 1, < ${node-count}']
        limits(new MostOfOnePlusSomePartitionerStrategy()) == [
                additionalClassesNumber : '>= 0 - ${label-count}, <= ${label-count}',
                emptyWorkerFill         : '>= 0, <= ${label-count}',
                fillEmptyButPercent     : '>= 0, < 1',
                additionalClassesPercent: '>= 0, < 1 - ${fillEmptyButPercent}'
        ]
    }

    private static limits(strategy) {
        strategy.availableParameters()
                .findAll { it.limits }
                .collectEntries {
                    [it.key, (it.limits.collect { "$it.relation $it.value" } + it.specialValues.collect { "or $it" }).join(', ')]
                }
    }

    private static listed(strategy) {
        strategy.availableParameters()
                .findAll { it.onlyListed }
                .collectEntries { [it.key, it.options*.split(' - ')*.first()] }
    }

}
