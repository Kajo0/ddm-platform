package pl.edu.pw.ddm.platform.core.data

import java.nio.file.Files
import java.nio.file.Path

import org.springframework.mock.web.MockMultipartFile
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
        def first = loader.save(jar('old.jar', FixtureUndescribedStrategy))
        def used = loader.getStrategyImpl('fixture-strategy')

        when:
        def second = loader.save(jar('new.jar', FixtureDescribedStrategy))

        then:
        used.class.simpleName == 'FixtureUndescribedStrategy'
        loader.allStrategiesInfo().keySet() == [second] as Set
        loader.getStrategyImpl('fixture-strategy').class.simpleName == 'FixtureDescribedStrategy'
        first != second
        Files.list(dir).count() == 1
    }

    def "uploading the same file name and size again uses the new jar"() {
        given:
        def id = loader.save(jar('a.jar', FixtureDescribedStrategy))
        def used = loader.getStrategyImpl('fixture-strategy')

        when:
        def again = loader.save(jar('a.jar', FixtureDescribedStrategy))

        then:
        again == id
        !loader.getStrategyImpl('fixture-strategy').is(used)
        Files.list(dir).count() == 1
    }

    private static jar(String name, Class<?> type) {
        new MockMultipartFile('file', name, null, FixtureJar.of(type).bytes)
    }

}
