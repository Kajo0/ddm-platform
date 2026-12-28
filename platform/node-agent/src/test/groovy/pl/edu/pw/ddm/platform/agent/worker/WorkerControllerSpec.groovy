package pl.edu.pw.ddm.platform.agent.worker

import pl.edu.pw.ddm.platform.agent.AgentSpec
import pl.edu.pw.ddm.platform.runner.InitParamsDto
import pl.edu.pw.ddm.platform.runner.fixture.BigInput
import pl.edu.pw.ddm.platform.runner.fixture.BigLocal
import pl.edu.pw.ddm.platform.runner.fixture.CountLocal
import pl.edu.pw.ddm.platform.runner.transport.HttpWorkerTransport
import pl.edu.pw.ddm.platform.runner.transport.StageFailedException
import pl.edu.pw.ddm.platform.runner.transport.StageKind
import pl.edu.pw.ddm.platform.runner.transport.StageResult
import pl.edu.pw.ddm.platform.runner.transport.StageTask
import spock.lang.Tag
import spock.lang.Timeout
import spock.util.concurrent.PollingConditions

import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.nio.file.Files

@Timeout(120)
class WorkerControllerSpec extends AgentSpec {

    static final String WORKER = 'runner.worker.WorkerMain'

    HttpWorkerTransport transport

    def cleanup() {
        transport?.close()
    }

    def "starts a worker and runs a task"() {
        given:
        start('exec-run', 1)

        when:
        def models = transport.runAll([task(CountLocal, 'exec-run', [:])])

        then:
        models[0].localModel.value() == 2
        processes(WORKER).size() == 1
    }

    def "delete ends the process"() {
        given:
        start('exec-delete', 1)

        when:
        transport.close()

        then:
        new PollingConditions(timeout: 10).eventually {
            assert processes(WORKER).empty
        }
        Files.exists(ROOT.resolve('execution/exec-delete'))
        Files.notExists(ROOT.resolve('execution/exec-delete/jars'))
    }

    def "dead process yields 200 with error"() {
        given:
        start('exec-exit', 1)

        when:
        transport.runAll([task(CountLocal, 'exec-exit', [fail: 'exit'])])

        then:
        def e = thrown(StageFailedException)
        e.message.contains('worker process exited with code 137')
    }

    @Timeout(40)
    def "worker that stops responding fails the task"() {
        given:
        start('exec-hung', 1)
        Thread.startDaemon {
            sleep(1000)
            processes(WORKER).each { ['kill', '-STOP', it.pid() as String].execute().waitFor() }
        }

        when:
        transport.runAll([task(CountLocal, 'exec-hung', [fail: 'sleep'])])

        then:
        def e = thrown(StageFailedException)
        e.message.contains('not responding')
    }

    @Tag('large')
    def "forwards a 600 MB task with -Xmx256m"() {
        given:
        start('exec-big-task', 3)
        def small = task(CountLocal, 'exec-big-task', [:])
        def big = new StageTask(small.kind(), small.processorClassName(), 0, 0, small.init(), new BigInput(600))
        def client = HttpClient.newHttpClient()
        def tasks = "http://127.0.0.1:$port/agent/worker/exec-big-task/tasks"
        def input = new PipedInputStream(1 << 20)
        def output = new PipedOutputStream(input)
        Thread.startDaemon { new ObjectOutputStream(output).withCloseable { it.writeObject(big) } }

        when:
        def submitted = client.send(HttpRequest.newBuilder(URI.create(tasks))
                .POST(HttpRequest.BodyPublishers.ofInputStream { input })
                .build(), HttpResponse.BodyHandlers.ofString())

        then:
        Runtime.runtime.maxMemory() <= 256L * 1024 * 1024
        submitted.statusCode() == 202

        when:
        def get = HttpRequest.newBuilder(URI.create("$tasks/${submitted.body()}")).build()
        def response = client.send(get, HttpResponse.BodyHandlers.ofByteArray())
        while (response.statusCode() == 202) {
            response = client.send(get, HttpResponse.BodyHandlers.ofByteArray())
        }
        def result = new ObjectInputStream(new ByteArrayInputStream(response.body())).readObject() as StageResult

        then:
        result.error() == null
        result.wrapper().localModel.value() == 2

        cleanup:
        client?.close()
    }

    @Tag('large')
    def "forwards a 600 MB result with -Xmx256m"() {
        given:
        start('exec-big', 3)
        def bytes = new ByteArrayOutputStream()
        new ObjectOutputStream(bytes).withCloseable {
            it.writeObject(task(BigLocal, 'exec-big', [bytes: '600000000']))
        }
        def client = HttpClient.newHttpClient()
        def base = "$port"
        def post = HttpRequest.newBuilder(URI.create("http://127.0.0.1:$base/agent/worker/exec-big/tasks"))
                .POST(HttpRequest.BodyPublishers.ofByteArray(bytes.toByteArray()))
                .build()
        def submitted = client.send(post, HttpResponse.BodyHandlers.ofString())
        assert submitted.statusCode() == 202
        def get = HttpRequest.newBuilder(URI.create("http://127.0.0.1:$base/agent/worker/exec-big/tasks/${submitted.body()}"))
                .build()

        when:
        def response = client.send(get, HttpResponse.BodyHandlers.ofInputStream())
        while (response.statusCode() == 202) {
            response.body().close()
            sleep(500)
            response = client.send(get, HttpResponse.BodyHandlers.ofInputStream())
        }
        long received = response.body().transferTo(OutputStream.nullOutputStream())

        then:
        Runtime.runtime.maxMemory() <= 256L * 1024 * 1024
        response.statusCode() == 200
        received > 600_000_000L

        cleanup:
        client?.close()
    }

    private void start(String executionId, int memoryInGb) {
        transport = new HttpWorkerTransport([agent()], executionId, 1, memoryInGb)
        transport.start([FIXTURE.toPath()])
    }

    private static StageTask task(Class<?> processor, String executionId, Map<String, String> params) {
        def init = InitParamsDto.builder()
                .executionPath(ROOT.resolve('execution').toString())
                .datasetsPath(dataset('two-rows', 2).toString())
                .trainDataId('two-rows')
                .executionId(executionId)
                .algorithmPackageName(CountLocal.packageName)
                .distanceFunctionName('none')
                .executionParams(params)
                .build()
        new StageTask(StageKind.LOCAL, processor.name, 0, 0, init, null)
    }

}
