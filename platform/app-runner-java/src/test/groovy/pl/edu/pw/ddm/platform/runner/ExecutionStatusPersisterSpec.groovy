package pl.edu.pw.ddm.platform.runner

import pl.edu.pw.ddm.platform.runner.utils.ExecutionStatusPersister
import spock.lang.Specification
import spock.lang.TempDir

import java.nio.file.Files
import java.nio.file.Path

class ExecutionStatusPersisterSpec extends Specification {

    @TempDir
    Path dir

    def "status is replaced as a whole, never rewritten in place"() {
        given:
        def persister = ExecutionStatusPersister.of(dir.toString(), 'exec')
        persister.init('exec')
        def file = dir.resolve('exec/status.json')
        def before = file.text
        def sameFile = Files.createLink(dir.resolve('link'), file)

        when:
        persister.started()

        then:
        sameFile.text == before
        persister.load('exec').stage == 'STARTED'
        Files.list(dir.resolve('exec')).withCloseable { it.toList() } == [file]
    }

}
