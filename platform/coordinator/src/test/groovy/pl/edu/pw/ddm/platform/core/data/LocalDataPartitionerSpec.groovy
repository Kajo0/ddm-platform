package pl.edu.pw.ddm.platform.core.data

import org.springframework.http.ResponseEntity
import org.springframework.web.client.RestTemplate
import pl.edu.pw.ddm.platform.core.instance.dto.InstanceAddrDto
import pl.edu.pw.ddm.platform.strategies.SeparateByLabelsPartitionerStrategy
import pl.edu.pw.ddm.platform.strategies.UniformPartitionerStrategy
import spock.lang.Specification
import spock.lang.TempDir

import java.nio.file.Path

class LocalDataPartitionerSpec extends Specification {

    @TempDir
    Path dir

    def nodes = [
            new InstanceAddrDto(id: 'm', type: 'master', localhostName: 'm'),
            new InstanceAddrDto(id: 'w1', type: 'worker', address: 'localhost', agentPort: '1'),
            new InstanceAddrDto(id: 'w2', type: 'worker', address: 'localhost', agentPort: '2')
    ]

    def "counts labels of every worker for the strategy #name"() {
        when:
        def counts = partitioner(strategy).scatterTrain(nodes, data(['a'] * 6 + ['b'] * 6), name, null, null, 1L)

        then:
        counts.keySet() == ['w1', 'w2'] as Set
        counts.values()*.values().flatten().sum() == 12
        ['a', 'b'].every { label -> counts.values().sum { it[label] ?: 0 } == 6 }
        counts.values().every { it.size() == labelsPerNode }

        where:
        name              | strategy                                  | labelsPerNode
        'uniform'         | new UniformPartitionerStrategy()          | 2
        'separate-labels' | new SeparateByLabelsPartitionerStrategy() | 1
    }

    def "counts labels of test data"() {
        when:
        def counts = partitioner(null).scatterTestEqually(nodes, data(['a'] * 4), null, 1L)

        then:
        counts.values().every { it == [a: 2L] }
    }

    def "does not count labels when there are more than 100 of them"() {
        expect:
        partitioner(null).scatterTestEqually(nodes, data((0..<300).collect { "l$it" }), null, 1L) == null
    }

    private LocalDataPartitioner partitioner(strategy) {
        def rest = Stub(RestTemplate) { postForEntity(_, _, _) >> ResponseEntity.ok('ok') }
        new LocalDataPartitioner(rest, Stub(DistanceFunctionLoader), Stub(PartitionerStrategyLoader) {
            getStrategyImpl(_) >> strategy
        })
    }

    private DataLoader.DataDesc data(List<String> labels) {
        def file = dir.resolve('data.csv').toFile()
        file.text = labels.withIndex().collect { label, i -> "$i,${i}.5,$label" }.join('\n') + '\n'
        new DataLoader.DataDesc('1', 'data.csv', 'csv', file.length(), labels.size(), ',', 0, 2, 1,
                ['numeric', 'numeric', 'string'] as String[],
                new DataLoader.DataDesc.DataLocation([file.path], [file.length()], [labels.size() as long]))
    }

}
