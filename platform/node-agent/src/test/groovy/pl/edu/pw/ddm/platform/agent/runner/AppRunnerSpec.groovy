package pl.edu.pw.ddm.platform.agent.runner

import org.springframework.beans.factory.annotation.Autowired
import pl.edu.pw.ddm.platform.agent.AgentSpec
import pl.edu.pw.ddm.platform.agent.algorithm.AlgorithmLoader
import pl.edu.pw.ddm.platform.agent.algorithm.dto.AlgorithmDesc
import pl.edu.pw.ddm.platform.interfaces.algorithm.central.CentralDdmPipeline
import pl.edu.pw.ddm.platform.runner.fixture.CountLocal
import pl.edu.pw.ddm.platform.runner.fixture.CountUpdate
import pl.edu.pw.ddm.platform.runner.fixture.SumGlobal
import pl.edu.pw.ddm.platform.runner.utils.Json
import spock.lang.Timeout
import spock.util.concurrent.PollingConditions

@Timeout(120)
class AppRunnerSpec extends AgentSpec {

    @Autowired
    AppRunner appRunner
    @Autowired
    AlgorithmLoader algorithmLoader

    PollingConditions eventually = new PollingConditions(timeout: 40)

    def setup() {
        addresses = """[{"type":"master","address":"unreachable","agentPort":"1",
                         "internalAddress":"127.0.0.1","internalAgentPort":"$port"},
                        {"type":"worker","address":"unreachable","agentPort":"1",
                         "internalAddress":"127.0.0.1","internalAgentPort":"$port"}]"""
        dataset('two-rows', 2)
        def pipeline = CentralDdmPipeline.builder().local(CountLocal).global(SumGlobal).lastLocal(CountUpdate)
        def description = AlgorithmDesc.builder()
                .id('fixture')
                .packageName(CountLocal.packageName)
                .pipeline(Json.MAPPER.writeValueAsString(pipeline))
                .build()
        FIXTURE.withInputStream { algorithmLoader.save(it, description) }
    }

    def cleanup() {
        processes('CentralRunner').each { it.destroyForcibly() }
        eventually.eventually { assert !appRunner.programRunning }
    }

    def "runs an execution to FINISHED"() {
        when:
        def id = run([:])

        then:
        eventually.eventually { assert status(id).stage == 'FINISHED' }
        status(id).appId == id
        log(id, 'central.log').contains('Time Summary')
    }

    def "next run is accepted as soon as the previous one reports FINISHED"() {
        given:
        def first = run([:])
        new PollingConditions(timeout: 40, initialDelay: 0, delay: 0.01).eventually {
            assert status(first)?.stage == 'FINISHED'
        }

        when:
        def second = run([:])

        then:
        eventually.eventually { assert status(second)?.stage == 'FINISHED' }
    }

    def "second run while running is rejected"() {
        given:
        def id = run([fail: 'sleep'])
        eventually.eventually { assert status(id)?.stage == 'PROCESSING_LOCAL' }

        when:
        run([:])

        then:
        thrown(IllegalStateException)
    }

    def "stop leaves status STOPPED and ends driver and workers"() {
        given:
        def id = run([fail: 'sleep'])
        eventually.eventually { assert status(id)?.stage == 'PROCESSING_LOCAL' }

        when:
        def stopped = appRunner.stopProgram(id, id)

        then:
        stopped
        eventually.eventually {
            assert processes('CentralRunner').empty
            assert processes('WorkerMain').empty
        }
        sleep(1000)
        status(id).stage == 'STOPPED'
        status(id).message == 'Stop on demand.'
    }

    def "stop with an unreadable status file still ends workers and reports STOPPED"() {
        given:
        def id = run([fail: 'sleep'])
        eventually.eventually { assert status(id)?.stage == 'PROCESSING_LOCAL' }
        ROOT.resolve("execution/$id/status.json").text = ''

        when:
        appRunner.stopProgram(id, id)

        then:
        eventually.eventually { assert processes('WorkerMain').empty }
        status(id).stage == 'STOPPED'
    }

    def "driver heap uses the master memory and worker heap the worker memory"() {
        when:
        def id = run([fail: 'sleep'], 2)
        eventually.eventually { assert status(id)?.stage == 'PROCESSING_LOCAL' }

        then:
        heap('CentralRunner') == ['-Xmx2g']
        heap('WorkerMain') == ['-Xmx1g']

        cleanup:
        appRunner.stopProgram(id, id)
    }

    def "worker killed during a global stage ends the execution"() {
        given:
        def id = run([fail: 'global-sleep'])
        eventually.eventually { assert status(id)?.stage == 'PROCESSING_GLOBAL' }

        when:
        processes('WorkerMain').each { it.destroyForcibly() }

        then:
        eventually.eventually {
            assert status(id).stage == 'ERROR'
            assert processes('CentralRunner').empty
        }
        status(id).message.contains('worker process exited with code')
    }

    def "driver killed externally leaves status ERROR"() {
        given:
        def id = run([fail: 'sleep'])
        eventually.eventually { assert status(id)?.stage == 'PROCESSING_LOCAL' }

        when:
        processes('CentralRunner').each { it.destroyForcibly() }

        then:
        eventually.eventually {
            assert status(id).stage == 'ERROR'
            assert processes('WorkerMain').empty
        }
        status(id).message.contains('Driver process exited')
    }

    private static List<String> heap(String mainClass) {
        processes(mainClass).collectMany { it.info().arguments().get().findAll { a -> a.startsWith('-Xmx') } }
    }

    private String run(Map<String, String> params, Integer driverMemoryInGb = null) {
        appRunner.run(AppRunner.AppRunnerParamsDto.builder()
                .instanceId('instance')
                .algorithmId('fixture')
                .trainDataId('two-rows')
                .distanceFunctionName('none')
                .executionParams(params)
                .cpuCount(1)
                .memoryInGb(1)
                .driverMemoryInGb(driverMemoryInGb)
                .build())
    }

    private Map status(String id) {
        def file = ROOT.resolve("execution/$id/status.json").toFile()
        file.exists() && file.length() > 0 ? Json.MAPPER.readValue(file, Map) : null
    }

    private String log(String id, String name) {
        ROOT.resolve("execution/$id/$name").text
    }

}
