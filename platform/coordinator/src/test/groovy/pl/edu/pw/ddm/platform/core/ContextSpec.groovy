package pl.edu.pw.ddm.platform.core

import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.test.web.server.LocalServerPort
import org.springframework.test.context.ActiveProfiles
import pl.edu.pw.ddm.platform.core.util.Json
import spock.lang.Specification

import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = [
        "paths.root=build/test-coordinator", "paths.experiments=build/test-experiments"])
@ActiveProfiles("instance-manual-setup")
class ContextSpec extends Specification {

    @LocalServerPort
    int port

    def get(String path) {
        def request = HttpRequest.newBuilder(URI.create("http://localhost:$port$path")).build()
        HttpClient.newHttpClient().send(request, HttpResponse.BodyHandlers.ofString())
    }

    def "context starts"() {
        expect:
        get("/coordinator/command/instance/info").statusCode() == 200
    }

    def "api docs are served"() {
        when:
        def response = get("/v3/api-docs")

        then:
        response.statusCode() == 200
        response.body().contains("/coordinator/command/instance/info")
    }

    def "built-in strategies describe themselves"() {
        when:
        def response = get("/coordinator/command/data/info/partitioning-strategies/built-in")
        def strategies = Json.API.readValue(response.body(), List)

        then:
        response.statusCode() == 200
        strategies*.strategyName == ['uniform', 'separate-labels', 'most-of-one-plus-some', 'unbalancedness',
                                     'covariate-shift', 'concept-drift', 'concept-shift']
        strategies.every { it.description }
        strategies.find { it.strategyName == 'concept-drift' }.parameters*.name == ['drifts', 'discreteRanges', 'label']
        strategies.findAll { it.changesFeatures }*.strategyName == ['covariate-shift', 'concept-drift', 'concept-shift']
    }

    def "the web ui may use #method"() {
        given:
        def request = HttpRequest.newBuilder(URI.create("http://localhost:$port/coordinator/command/data/load/uri"))
                .method("OPTIONS", HttpRequest.BodyPublishers.noBody())
                .header("Origin", "http://localhost:4200")
                .header("Access-Control-Request-Method", method)
                .build()

        expect:
        HttpClient.newHttpClient().send(request, HttpResponse.BodyHandlers.ofString()).statusCode() == 200

        where:
        method << ["GET", "POST", "PUT"]
    }

    def "experiments can be listed"() {
        when:
        def response = get("/coordinator/command/experiment/info")

        then:
        response.statusCode() == 200
        Json.API.readValue(response.body(), List) == []
    }

}
