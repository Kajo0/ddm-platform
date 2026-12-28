package pl.edu.pw.ddm.platform.agent

import com.sun.net.httpserver.HttpServer
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.test.web.server.LocalServerPort
import org.springframework.test.context.ActiveProfiles
import org.springframework.test.context.DynamicPropertyRegistry
import org.springframework.test.context.DynamicPropertySource
import spock.lang.Specification

import java.nio.file.Files
import java.nio.file.Path

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles('worker')
abstract class AgentSpec extends Specification {

    static final Path ROOT = Files.createTempDirectory('agent-spec')
    static final File FIXTURE = new File(System.getProperty('fixture.jar'))
    static final HttpServer COORDINATOR = HttpServer.create(new InetSocketAddress('127.0.0.1', 0), 0)
    static volatile String addresses = '[]'

    static {
        addShutdownHook { ROOT.toFile().deleteDir() }
        COORDINATOR.createContext('/') { exchange ->
            def body = addresses.bytes
            exchange.responseHeaders.add('Content-Type', 'application/json')
            exchange.sendResponseHeaders(200, body.length)
            exchange.responseBody.write(body)
            exchange.close()
        }
        COORDINATOR.start()
    }

    @LocalServerPort
    int port

    @DynamicPropertySource
    static void properties(DynamicPropertyRegistry registry) {
        registry.add('paths.root') { ROOT.toString() }
        registry.add('apps.runner.path') { System.getProperty('runner.jar') }
        registry.add('worker.response-timeout') { '5s' }
        registry.add('coordinator.api.host') { 'http://127.0.0.1' }
        registry.add('coordinator.api.port') { COORDINATOR.address.port }
    }

    URI agent() {
        URI.create("http://127.0.0.1:$port")
    }

    static List<ProcessHandle> processes(String mainClass) {
        ProcessHandle.current().children()
                .filter { it.info().arguments().map { args -> args.any { a -> a.endsWith(mainClass) } }.orElse(false) }
                .toList()
    }

    static Path dataset(String id, int rows) {
        def dir = Files.createDirectories(ROOT.resolve("datasets/$id"))
        dir.resolve('desc').text =
                'separator=,\nidIndex=0\nlabelIndex=2\nattributesAmount=1\ncolTypes=numeric,numeric,nominal\n'
        dir.resolve('train').text = (1..rows).collect { "$it,1.0,a" }.join('\n')
        ROOT.resolve('datasets')
    }

}
