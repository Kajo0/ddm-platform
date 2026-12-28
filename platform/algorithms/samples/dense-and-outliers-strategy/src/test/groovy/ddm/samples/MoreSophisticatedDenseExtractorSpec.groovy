package ddm.samples

import pl.edu.pw.ddm.platform.distfunc.EuclideanDistance
import spock.lang.Specification

import static pl.edu.pw.ddm.platform.interfaces.data.DataProvider.AttributeType.NUMERIC

class MoreSophisticatedDenseExtractorSpec extends Specification {

    def "should split line by more sophisticated dense and outliers"() {
        given:
        def i = 0;
        def data = [
                new NodeData(i++ as String, 'A', ['10'] as String[], [NUMERIC] as String[]),
                new NodeData(i++ as String, 'A', ['20'] as String[], [NUMERIC] as String[]),
                new NodeData(i++ as String, 'A', ['30'] as String[], [NUMERIC] as String[]),
                new NodeData(i++ as String, 'A', ['49'] as String[], [NUMERIC] as String[]),
                new NodeData(i++ as String, 'A', ['50'] as String[], [NUMERIC] as String[]),
                new NodeData(i++ as String, 'A', ['50'] as String[], [NUMERIC] as String[]),
                new NodeData(i++ as String, 'A', ['50'] as String[], [NUMERIC] as String[]),
                new NodeData(i++ as String, 'A', ['51'] as String[], [NUMERIC] as String[]),
                new NodeData(i++ as String, 'A', ['70'] as String[], [NUMERIC] as String[]),
                new NodeData(i++ as String, 'A', ['80'] as String[], [NUMERIC] as String[]),
                new NodeData(i++ as String, 'A', ['90'] as String[], [NUMERIC] as String[]),
                new NodeData(i++ as String, 'A', ['190'] as String[], [NUMERIC] as String[]),
                new NodeData(i++ as String, 'A', ['191'] as String[], [NUMERIC] as String[])
        ]

        and:
        def extractor = new MoreSophisticatedDenseExtractor(data, new EuclideanDistance(), percent, 0.9)

        when:
        def result = extractor.extract()

        then:
        result.dense*.id as Set == dense as Set
        result.outliers*.id as Set == (0..12)*.toString() - dense as Set

        where:
        percent || dense
        0.2     || ['8', '9']
        0.5     || ['3', '4', '5', '6', '7', '8', '9', '10']
    }

}
