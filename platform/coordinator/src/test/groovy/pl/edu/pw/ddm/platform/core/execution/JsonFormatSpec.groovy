package pl.edu.pw.ddm.platform.core.execution

import pl.edu.pw.ddm.platform.core.util.Json
import spock.lang.Specification

import java.time.LocalDateTime

class JsonFormatSpec extends Specification {

    def desc = ExecutionStarter.ExecutionDesc.builder()
            .id("e1")
            .started(LocalDateTime.of(2020, 1, 2, 3, 4, 5))
            .build()

    def "api keeps ISO dates"() {
        expect:
        Json.API.writeValueAsString(desc).contains('"started":"2020-01-02T03:04:05"')
    }

    def "saved files keep array dates"() {
        expect:
        Json.FILE.writeValueAsString(desc).contains('"started":[2020,1,2,3,4,5]')
    }

    def "both date forms are read back"() {
        expect:
        Json.API.readValue(Json.FILE.writeValueAsString(desc), Map).started == [2020, 1, 2, 3, 4, 5]
        Json.FILE.readValue('"2020-01-02T03:04:05"', LocalDateTime) == desc.started
        Json.API.readValue('[2020,1,2,3,4,5]', LocalDateTime) == desc.started
    }

}
