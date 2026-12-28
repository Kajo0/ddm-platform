package pl.edu.pw.ddm.platform.runner

import pl.edu.pw.ddm.platform.interfaces.algorithm.central.CentralDdmPipeline
import pl.edu.pw.ddm.platform.runner.fixture.*
import spock.lang.Specification
import spock.lang.TempDir
import spock.lang.Timeout
import tools.jackson.databind.json.JsonMapper

import java.nio.file.Files
import java.nio.file.Path

class CentralRunnerSpec extends Specification {

    @TempDir
    Path dir

    InProcessTransport transport

    def setup() {
        Fixtures.partitions(dir.resolve('data'), 3)
        transport = new InProcessTransport(dir.resolve('data'))
    }

    def "runs local then global and executes on every node"() {
        given:
        def pipeline = CentralDdmPipeline.builder().local(CountLocal).global(SumGlobal).lastLocal(CountUpdate)

        when:
        new CentralRunner(Fixtures.args(dir, pipeline), transport).run()

        then:
        status().stage == 'FINISHED'
        status().appId == 'exec-1'
        status().history*.stage == ['INITIALIZING', 'STARTED', 'PROCESSING_LOCAL', 'PROCESSING_GLOBAL',
                                    'UPDATING_LOCAL', 'VALIDATION', 'SUMMARIZING']
        status().startTime instanceof List
        file('results.txt').text == '4,6\n5,6\n6,6'
        stats().transfer.localsBytes[0].keySet() == ['node-0', 'node-1', 'node-2'] as Set
        transport.closed
        stats().time.keySet() == ['ddmTotalProcessing', 'ddmTotalTrainingProcessing', 'ddmTotalValidationProcessing',
                                  'ddmTotalWithoutMaxLoadings', 'executionLoading', 'globalProcessing',
                                  'globalProcessings', 'localLoading', 'localProcessing', 'localsExecutions',
                                  'localsProcessings', 'maxExecution', 'maxExecutionLoading', 'maxGlobalProcessing',
                                  'maxLocalLoading', 'maxLocalProcessing', 'total', 'totalExecution',
                                  'totalExecutionWithoutLoading', 'totalMaxProcessing', 'totalWithoutLoading'] as Set
        stats().transfer.keySet() == ['globalBytes', 'globalMethodBytes', 'globalsBytes', 'localBytes', 'localsBytes'] as Set
        stats().data.keySet() == ['trainingBytes', 'trainingsBytes'] as Set
        stats().custom.keySet() == ['globals', 'locals'] as Set
    }

    def "runs repeat and update stages"() {
        given:
        def pipeline = CentralDdmPipeline.builder()
                .local(CountLocal)
                .global(SumGlobal)
                .repeatLocal(CountRepeat)
                .lastGlobal(CountGlobalUpdate)

        when:
        new CentralRunner(Fixtures.args(dir, pipeline), transport).run()

        then:
        status().stage == 'FINISHED'
        status().history*.stage.containsAll(['REPEATING_LOCAL', 'UPDATING_GLOBAL'])
        file('results.txt').text == '4,24\n5,24\n6,24'
    }

    def "stage failure sets ERROR with node index"() {
        given:
        def pipeline = CentralDdmPipeline.builder().local(CountLocal).global(SumGlobal).lastLocal(CountUpdate)

        when:
        new CentralRunner(Fixtures.args(dir, pipeline, [fail: fail]), transport).run()

        then:
        status().stage == 'ERROR'
        status().message.contains(message)
        transport.closed

        where:
        fail         || message
        'throw'      || 'node 1'
        'global-oom' || 'fixture out of memory'
    }

    @Timeout(20)
    def "worker lost during a global stage ends the execution"() {
        given:
        def pipeline = CentralDdmPipeline.builder().local(CountLocal).global(SumGlobal).lastLocal(CountUpdate)
        Thread.startDaemon {
            sleep(1000)
            transport.failure.completeExceptionally(new IllegalStateException('worker lost'))
        }

        when:
        new CentralRunner(Fixtures.args(dir, pipeline, [fail: 'global-sleep']), transport).run()

        then:
        status().stage == 'ERROR'
        status().message.contains('worker lost')
        transport.closed
    }

    private File file(String name) {
        dir.resolve("executions/exec-1/$name").toFile()
    }

    private Map status() {
        JsonMapper.builder().build().readValue(file('status.json'), Map)
    }

    private Map stats() {
        JsonMapper.builder().build().readValue(file('stats.json'), Map)
    }

}
