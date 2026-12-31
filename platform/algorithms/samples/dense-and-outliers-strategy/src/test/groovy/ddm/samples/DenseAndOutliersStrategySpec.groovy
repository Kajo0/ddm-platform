package ddm.samples

import pl.edu.pw.ddm.platform.distfunc.EuclideanDistance
import pl.edu.pw.ddm.platform.interfaces.data.strategy.PartitionerStrategy
import pl.edu.pw.ddm.platform.testing.interfaces.impl.data.strategy.TempFileCreator
import spock.lang.Shared
import spock.lang.Specification

import java.nio.file.Path

import static pl.edu.pw.ddm.platform.interfaces.data.DataProvider.AttributeType.NOMINAL
import static pl.edu.pw.ddm.platform.interfaces.data.DataProvider.AttributeType.NUMERIC

class DenseAndOutliersStrategySpec extends Specification {

    @Shared
    def tempFileCreator = new TempFileCreator()

    @Shared
    Path sourceFile

    def setupSpec() {
        sourceFile = tempFileCreator.create('setup.txt')
        sourceFile.append("1,0,A\n")
        sourceFile.append("2,9,A\n")
        sourceFile.append("3,10,A\n")
        sourceFile.append("4,11,A\n")
        sourceFile.append("5,20,A\n")
        sourceFile.append("6,100,B\n")
        sourceFile.append("7,109,B\n")
        sourceFile.append("8,110,B\n")
        sourceFile.append("9,111,B\n")
        sourceFile.append("10,120,B\n")
    }

    def cleanupSpec() {
        tempFileCreator.cleanup()
    }

    def "should put dense samples of every label on the first node and outliers on the second"() {
        when:
        def partitions = partition('0.5')

        then:
        partitions*.readLines() == [
                ['3,10,A', '2,9,A', '4,11,A', '8,110,B', '7,109,B', '9,111,B'],
                ['1,0,A', '5,20,A', '6,100,B', '10,120,B']
        ]
    }

    def "should keep only samples nearest to the center as dense for a small percent"() {
        when:
        def partitions = partition('0.2')

        then:
        partitions*.readLines() == [
                ['3,10,A', '8,110,B'],
                ['2,9,A', '4,11,A', '1,0,A', '5,20,A', '7,109,B', '9,111,B', '6,100,B', '10,120,B']
        ]
    }

    def "should accept the percent with its name"() {
        expect:
        partition('densePercent=0.2')*.readLines() == partition('0.2')*.readLines()
    }

    def "should describe itself and its parameter"() {
        given:
        def strategy = new DenseAndOutliersStrategy()

        expect:
        strategy.description()
        strategy.usesDistanceFunction()
        strategy.availableParameters()*.key == ['densePercent']
    }

    private List<Path> partition(String percent) {
        def dataDesc = new PartitionerStrategy.DataDesc(
                numberOfSamples: 10,
                separator: ',',
                idIndex: 0,
                labelIndex: 2,
                attributesAmount: 1,
                colTypes: [NUMERIC, NUMERIC, NOMINAL],
                filesLocations: [sourceFile.toString()]
        )
        def params = PartitionerStrategy.StrategyParameters.builder()
                .partitions(2)
                .customParams(percent)
                .distanceFunction(new EuclideanDistance())
                .build()
        new DenseAndOutliersStrategy().partition(dataDesc, params, tempFileCreator)
    }

}
