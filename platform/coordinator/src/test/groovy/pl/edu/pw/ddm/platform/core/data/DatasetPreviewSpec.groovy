package pl.edu.pw.ddm.platform.core.data

import spock.lang.Specification
import spock.lang.TempDir

import java.nio.file.Path

class DatasetPreviewSpec extends Specification {

    @TempDir
    Path dir

    def "shows the first rows with marked columns"() {
        when:
        def preview = DatasetPreview.of(data(['0,5.1,A,1.4', '1,4.9,B,1.5', '2,4.7,A,1.6']), 'head', 2)

        then:
        preview.columns*.role == ['id', 'attribute', 'label', 'attribute']
        preview.columns*.attribute == [null, 0, null, 1]
        preview.rows == [['0', '5.1', 'A', '1.4'], ['1', '4.9', 'B', '1.5']]
        preview.labelCounts == [A: 2L, B: 1L]
        preview.samples == 3
        preview.attributesAmount == 2
    }

    def "shows the last rows in file order"() {
        expect:
        DatasetPreview.of(data(['0,1,A,1', '1,1,A,1', '2,1,A,1']), 'tail', 2).rows*.first() == ['1', '2']
    }

    def "shows random rows without repeating any"() {
        given:
        def data = data((0..99).collect { "$it,1,A,1".toString() })

        when:
        def draws = (1..10).collect { DatasetPreview.of(data, 'random', 5).rows*.first() }

        then:
        draws.every { it.toSet().size() == 5 }
        draws.toSet().size() > 1
        draws.flatten().any { it.toInteger() >= 50 }
    }

    def "shows all rows of a dataset smaller than asked for (#part)"() {
        expect:
        DatasetPreview.of(data(['0,1,A,1', '1,1,A,1']), part, 10).rows*.first() == ['0', '1']

        where:
        part << ['head', 'tail', 'random']
    }

    def "shows the id, the label and the first attributes of a wide dataset"() {
        given:
        def row = (['7'] + (0..<784).collect { "$it".toString() } + ['A']).join(',')

        when:
        def preview = DatasetPreview.of(data([row], 0, 785, 784), 'head', 1)

        then:
        preview.columns.size() == 22
        preview.columns.last().role == 'label'
        preview.rows[0].first() == '7'
        preview.rows[0].last() == 'A'
        preview.rows[0][20] == '19'
        preview.attributesAmount == 784
    }

    def "does not count more than 100 labels"() {
        expect:
        DatasetPreview.of(data((0..100).collect { "$it,1,L$it,1".toString() }), 'head', 1).labelCounts == null
    }

    def "splits by separators that mean something in a regular expression"() {
        given:
        def file = dir.resolve('data.csv')
        file.text = '0|1|A|1'

        expect:
        DatasetPreview.of(desc(file, 1, '\\|', 0, 2, 2), 'head', 1).rows == [['0', '1', 'A', '1']]
    }

    def "rejects #part with #rows rows"() {
        when:
        DatasetPreview.of(data(['0,1,A,1']), part, rows)

        then:
        thrown(IllegalArgumentException)

        where:
        part     | rows
        'middle' | 10
        'head'   | 0
        'head'   | 101
    }

    private data(List<String> lines, int idIndex = 0, int labelIndex = 2, int attributes = 2) {
        def file = dir.resolve('data.csv')
        file.text = lines.join('\n')
        desc(file, lines.size(), ',', idIndex, labelIndex, attributes)
    }

    private desc(Path file, long samples, String separator, int idIndex, int labelIndex, int attributes) {
        new DataLoader.DataDesc('1', 'data.csv', 'csv', file.size(), samples, separator, idIndex, labelIndex, attributes,
                new String[0], new DataLoader.DataDesc.DataLocation([file.toString()], [file.size()], [samples]))
    }

}
