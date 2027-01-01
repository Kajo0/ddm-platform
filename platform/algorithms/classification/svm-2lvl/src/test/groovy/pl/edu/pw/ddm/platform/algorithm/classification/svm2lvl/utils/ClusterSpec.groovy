package pl.edu.pw.ddm.platform.algorithm.classification.svm2lvl.utils

import pl.edu.pw.ddm.platform.interfaces.data.DistanceFunction
import spock.lang.Specification

class ClusterSpec extends Specification {

    def distance = Stub(DistanceFunction) {
        distance(_ as double[], _ as double[]) >> { double[] a, double[] b -> Math.abs(a[0] - b[0]) }
    }

    def "calculates the share of random samples without a given centroid"() {
        given:
        def cluster = new Cluster(distance, false)
        cluster.elements = (0..<100).collect { new LabeledObservation(it, [it] as double[], it % 2) }

        when:
        def samples = cluster.random(-0.1d, 1L)

        then:
        samples.size() > 1
        samples.size() < 100
    }

}
