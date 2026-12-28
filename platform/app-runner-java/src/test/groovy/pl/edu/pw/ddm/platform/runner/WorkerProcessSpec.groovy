package pl.edu.pw.ddm.platform.runner

import pl.edu.pw.ddm.platform.runner.fixture.Count
import pl.edu.pw.ddm.platform.runner.fixture.CountLocal
import pl.edu.pw.ddm.platform.runner.transport.HttpWorkerTransport
import pl.edu.pw.ddm.platform.runner.transport.StageFailedException
import pl.edu.pw.ddm.platform.runner.transport.StageKind
import pl.edu.pw.ddm.platform.runner.transport.StageTask
import spock.lang.Specification
import spock.lang.TempDir
import spock.lang.Timeout
import spock.util.concurrent.PollingConditions

import java.nio.file.Path
import java.util.concurrent.ExecutionException
import java.util.concurrent.TimeUnit

@Timeout(30)
class WorkerProcessSpec extends Specification {

    @TempDir
    Path dir

    List<TestAgent> agents
    HttpWorkerTransport transport

    def setup() {
        Fixtures.partitions(dir.resolve('data'), 2)
        agents = (0..<2).collect { new TestAgent(dir.resolve("agent-$it")) }
        transport = new HttpWorkerTransport(agents*.uri(), 'exec-1', 1, 1)
        transport.start([Fixtures.JAR.toPath()])
    }

    def cleanup() {
        transport?.close()
        agents*.close()
    }

    def "model class from algorithm jar round-trips"() {
        when:
        def models = transport.runAll(tasks([:]))

        then:
        models*.localModel*.getClass() == [Count, Count]
        models*.localModel*.value() == [1, 2]

        when:
        transport.close()

        then:
        new PollingConditions(timeout: 10).eventually {
            assert agents.every { !it.worker.alive }
        }
    }

    def "a short stage is answered by the first poll"() {
        when:
        def polls = (1..5).collect {
            int before = agents[1].polls.get()
            transport.runAll(tasks([fail: 'nap']))
            agents[1].polls.get() - before
        }

        then:
        polls.min() == 1
    }

    def "failure on a worker is reported with its node"() {
        when:
        transport.runAll(tasks([fail: fail]))

        then:
        def e = thrown(StageFailedException)
        e.nodeIndex() == 1
        e.message.contains(message)
        e.message.contains(agents[1].uri().authority)

        where:
        fail   || message
        'oom'  || 'OutOfMemoryError: fixture out of memory'
        'exit' || 'node 1'
    }

    def "worker death is noticed without a running task"() {
        when:
        agents[1].worker.destroyForcibly()
        transport.failure().get(15, TimeUnit.SECONDS)

        then:
        def e = thrown(ExecutionException)
        e.cause.message.contains('node 1')
    }

    private List<StageTask> tasks(Map<String, String> params) {
        (0..<2).collect { node ->
            new StageTask(StageKind.LOCAL, CountLocal.name, 0, node,
                    Fixtures.init(dir, dir.resolve("data/node-$node"), params), null)
        }
    }

}
