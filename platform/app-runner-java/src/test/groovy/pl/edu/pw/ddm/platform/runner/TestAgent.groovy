package pl.edu.pw.ddm.platform.runner

import com.sun.net.httpserver.HttpExchange
import com.sun.net.httpserver.HttpServer

import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.nio.charset.StandardCharsets
import java.nio.file.Files
import java.nio.file.Path
import java.util.concurrent.atomic.AtomicInteger

class TestAgent implements AutoCloseable {

    private final Path dir
    private final HttpClient client = HttpClient.newHttpClient()
    private final HttpServer server = HttpServer.create(new InetSocketAddress('127.0.0.1', 0), 0)
    final AtomicInteger polls = new AtomicInteger()
    Process worker
    private int workerPort

    TestAgent(Path dir) {
        this.dir = Files.createDirectories(dir)
        server.createContext('/agent/worker/') { exchange -> handle(exchange) }
        server.start()
    }

    URI uri() {
        URI.create("http://127.0.0.1:${server.address.port}")
    }

    private void handle(HttpExchange exchange) {
        def path = exchange.requestURI.path - '/agent/worker/'
        def parts = path.split('/', 2)
        try {
            if (exchange.requestMethod == 'DELETE') {
                worker?.destroy()
                reply(exchange, 200, new byte[0])
            } else if (parts.length == 1) {
                startWorker(parts[0], exchange)
                reply(exchange, 200, new byte[0])
            } else {
                if (exchange.requestMethod == 'GET') {
                    polls.incrementAndGet()
                }
                forward(exchange, '/' + parts[1])
            }
        } catch (Exception e) {
            reply(exchange, 502, e.toString().bytes)
        }
    }

    private void startWorker(String executionId, HttpExchange exchange) {
        def boundary = '--' + (exchange.requestHeaders.getFirst('Content-Type') =~ /boundary=(\S+)/)[0][1]
        def body = new String(exchange.requestBody.readAllBytes(), StandardCharsets.ISO_8859_1)
        def jars = []
        body.split(boundary).findAll { it.contains('name="jars"') }.eachWithIndex { String part, int i ->
            def content = part.substring(part.indexOf('\r\n\r\n') + 4, part.length() - 2)
            def jar = dir.resolve("${i}.jar")
            Files.write(jar, content.getBytes(StandardCharsets.ISO_8859_1))
            jars << jar.toString()
        }
        def classpath = ([System.getProperty('worker.classpath')] + jars).join(File.pathSeparator)
        def java = System.getProperty('java.home') + '/bin/java'
        worker = new ProcessBuilder(java, '-cp', classpath,
                'pl.edu.pw.ddm.platform.runner.worker.WorkerMain', executionId)
                .redirectError(ProcessBuilder.Redirect.INHERIT)
                .start()
        def output = worker.inputReader()
        workerPort = (output.readLine() - 'PORT=') as int
        Thread.startDaemon { output.eachLine { println it } }
    }

    private void forward(HttpExchange exchange, String path) {
        def request = HttpRequest.newBuilder(URI.create("http://127.0.0.1:$workerPort$path"))
                .method(exchange.requestMethod, HttpRequest.BodyPublishers.ofByteArray(exchange.requestBody.readAllBytes()))
                .build()
        def response = client.send(request, HttpResponse.BodyHandlers.ofByteArray())
        reply(exchange, response.statusCode(), response.body())
    }

    private static void reply(HttpExchange exchange, int status, byte[] body) {
        exchange.sendResponseHeaders(status, body.length == 0 ? -1 : body.length)
        if (body.length > 0) {
            exchange.responseBody.write(body)
        }
        exchange.close()
    }

    @Override
    void close() {
        worker?.destroyForcibly()
        server.stop(0)
        client.close()
    }

}
