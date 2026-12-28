package pl.edu.pw.ddm.platform.core

import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.test.web.server.LocalServerPort
import org.springframework.test.context.ActiveProfiles
import spock.lang.Specification

import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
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

}
