package ddm.samples

import pl.edu.pw.ddm.platform.distfunc.EuclideanDistance
import spock.lang.Specification

import static pl.edu.pw.ddm.platform.interfaces.data.DataProvider.AttributeType.NUMERIC

class DenseExtractorSpec extends Specification {

    def "should split by percent of the maximum distance from the center"() {
        given:
        def data = values.withIndex().collect { value, id ->
            new NodeData(id as String, 'A', [value as String] as String[], [NUMERIC] as String[])
        }

        when:
        def result = new DenseExtractor(data, new EuclideanDistance(), percent).extract()

        then:
        result.dense*.id == dense
        result.outliers*.id == outliers

        where:
        values     | percent || dense      | outliers
        [0, 1, 5]  | 0.5     || ['1']      | ['0', '2']
        [2, 2, 8]  | 0.5     || ['0', '1'] | ['2']
        [7, 5, 17] | 0.5     || ['0']      | ['1', '2']
        [0, 1, 5]  | 0.9     || ['1', '0'] | ['2']
        [7, 5, 17] | 0.9     || ['0', '1'] | ['2']
    }

}
