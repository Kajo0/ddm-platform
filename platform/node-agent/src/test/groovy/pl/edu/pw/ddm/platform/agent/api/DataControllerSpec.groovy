package pl.edu.pw.ddm.platform.agent.api

import pl.edu.pw.ddm.platform.agent.AgentSpec
import spock.lang.Tag
import spock.lang.Timeout

import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpRequest.BodyPublishers
import java.net.http.HttpResponse
import java.nio.file.Files

@Timeout(120)
class DataControllerSpec extends AgentSpec {

    def "a new upload replaces the previous data"() {
        when:
        def first = load('small', 2000)
        def second = load('small', 1000)

        then:
        [first, second]*.statusCode() == [200, 200]
        ROOT.resolve('datasets/small/train').text == 'a' * 1000
        ROOT.resolve('datasets/small/desc').text.contains('labelIndex=2')
    }

    @Tag('large')
    def "accepts a 900 MB partition with -Xmx256m"() {
        when:
        def response = load('big', 900_000_000)

        then:
        Runtime.runtime.maxMemory() <= 256L * 1024 * 1024
        response.statusCode() == 200
        Files.size(ROOT.resolve('datasets/big/train')) == 900_000_000

        cleanup:
        Files.deleteIfExists(ROOT.resolve('datasets/big/train'))
    }

    private HttpResponse<String> load(String id, long size) {
        def fields = [dataId: id, separator: ',', idIndex: '0', labelIndex: '2', attributesAmount: '1',
                      colTypes: 'numeric,numeric,nominal', typeCode: 'train'].collect { name, value ->
            "--limit\r\nContent-Disposition: form-data; name=\"$name\"\r\n\r\n$value\r\n"
        }.join('')
        def file = '--limit\r\nContent-Disposition: form-data; name="dataFile"; filename="data"\r\n\r\n'
        def request = HttpRequest.newBuilder(agent().resolve('/agent/data/load'))
                .header('Content-Type', 'multipart/form-data; boundary=limit')
                .POST(BodyPublishers.concat(
                        BodyPublishers.ofString(fields + file),
                        BodyPublishers.ofInputStream { content(size) },
                        BodyPublishers.ofString('\r\n--limit--\r\n')))
                .build()
        HttpClient.newHttpClient().withCloseable { it.send(request, HttpResponse.BodyHandlers.ofString()) }
    }

    private static InputStream content(long size) {
        def chunk = ('a' * 1_000).bytes
        new SequenceInputStream(new Enumeration<InputStream>() {
            long left = size

            boolean hasMoreElements() {
                left > 0
            }

            InputStream nextElement() {
                left -= chunk.length
                new ByteArrayInputStream(chunk)
            }
        })
    }

}
