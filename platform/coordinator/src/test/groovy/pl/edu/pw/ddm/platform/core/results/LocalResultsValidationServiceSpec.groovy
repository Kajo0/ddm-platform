package pl.edu.pw.ddm.platform.core.results

import pl.edu.pw.ddm.platform.core.data.DataFacade
import pl.edu.pw.ddm.platform.core.execution.ExecutionResultsFacade
import spock.lang.Specification
import spock.lang.TempDir

import java.nio.file.Files
import java.nio.file.Path

class LocalResultsValidationServiceSpec extends Specification {

    @TempDir
    Path dir

    def service = new LocalResultsValidationService(Stub(DataFacade), Stub(ExecutionResultsFacade))

    def setup() {
        service.resultsPath = dir.toString()
        service.validationFilename = 'validation.json'
    }

    def "returns saved metrics"() {
        given:
        Files.createDirectory(dir.resolve('e'))
        dir.resolve('e/validation.json').text = '{"metrics": {"ARI": 0.5}}'

        expect:
        service.savedMetrics('e') == [ARI: 0.5d]
    }

    def "returns no metrics before validation"() {
        expect:
        service.savedMetrics('e') == [:]
    }

}
