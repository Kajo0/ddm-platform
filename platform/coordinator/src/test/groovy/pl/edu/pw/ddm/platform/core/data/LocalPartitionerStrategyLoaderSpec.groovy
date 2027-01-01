package pl.edu.pw.ddm.platform.core.data

import java.nio.file.Files
import java.nio.file.Path

import pl.edu.pw.ddm.platform.core.FixtureJar
import pl.edu.pw.ddm.platform.core.fixture.FixtureDescribedStrategy
import pl.edu.pw.ddm.platform.core.fixture.FixtureUndescribedStrategy
import spock.lang.Specification
import spock.lang.TempDir

class LocalPartitionerStrategyLoaderSpec extends Specification {

    @TempDir
    Path dir

    def loader = new LocalPartitionerStrategyLoader()

    def setup() {
        loader.partitionerStrategiesPath = dir.toString()
    }

    def "a new upload replaces a strategy of the same name"() {
        given:
        def first = loader.save('old.jar', FixtureJar.of(FixtureUndescribedStrategy).bytes)
        def used = loader.getStrategyImpl('fixture-strategy')

        when:
        def second = loader.save('new.jar', FixtureJar.of(FixtureDescribedStrategy).bytes)

        then:
        used.class.simpleName == 'FixtureUndescribedStrategy'
        loader.allStrategiesInfo().keySet() == [second] as Set
        loader.getStrategyImpl('fixture-strategy').class.simpleName == 'FixtureDescribedStrategy'
        first != second
        Files.list(dir).count() == 1
    }

    def "uploading the same file name and size again uses the new jar"() {
        given:
        def id = loader.save('a.jar', FixtureJar.of(FixtureDescribedStrategy).bytes)
        def used = loader.getStrategyImpl('fixture-strategy')

        when:
        def again = loader.save('a.jar', FixtureJar.of(FixtureDescribedStrategy).bytes)

        then:
        again == id
        !loader.getStrategyImpl('fixture-strategy').is(used)
        Files.list(dir).count() == 1
    }

}
