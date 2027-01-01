package pl.edu.pw.ddm.platform.core.experiment

import pl.edu.pw.ddm.platform.core.algorithm.AlgorithmFacade
import pl.edu.pw.ddm.platform.core.algorithm.dto.AlgorithmDescDto
import pl.edu.pw.ddm.platform.core.data.DataFacade
import pl.edu.pw.ddm.platform.core.data.DistanceFunctionFacade
import pl.edu.pw.ddm.platform.core.data.dto.DataDescDto
import pl.edu.pw.ddm.platform.core.execution.ExecutionFacade
import pl.edu.pw.ddm.platform.core.execution.ExecutionResultsFacade
import pl.edu.pw.ddm.platform.core.execution.dto.ExecutionDescDto
import pl.edu.pw.ddm.platform.core.execution.dto.ExecutionStatsDto
import pl.edu.pw.ddm.platform.core.instance.InstanceFacade
import pl.edu.pw.ddm.platform.core.instance.dto.InstanceAddrDto
import pl.edu.pw.ddm.platform.core.results.ValidationResultsFacade
import pl.edu.pw.ddm.platform.core.results.dto.ValidationMetricsDto
import spock.lang.Specification
import spock.lang.TempDir
import spock.lang.Timeout

import java.nio.file.Path
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.CountDownLatch

@Timeout(20)
class ExperimentRunnerSpec extends Specification {

    @TempDir
    Path dir

    def calls = new CopyOnWriteArrayList<String>()
    def seeds = new CopyOnWriteArrayList<String>()
    def type = 'clustering'
    def alive = true
    volatile boolean otherRun = false
    def onStatus = { String id -> 'FINISHED' }
    def onScatter = { String strategy -> }
    int started = 0

    def algorithms = Stub(AlgorithmFacade) {
        description(_) >> { new AlgorithmDescDto(id: 'a', algorithmName: 'DK-means', algorithmType: type) }
        broadcast(_) >> { calls << 'send'; 'ok' }
    }
    def data = Stub(DataFacade) {
        description(_) >> { args -> new DataDescDto(id: args[0].dataId, originalName: args[0].dataId + '.csv') }
        scatter(_) >> { args ->
            calls << "scatter ${args[0].typeCode} ${args[0].strategy}".toString()
            onScatter(args[0].strategy)
            'ok'
        }
    }
    def executions = Stub(ExecutionFacade) {
        isRunningOn(_) >> { otherRun }
        start(_) >> { args ->
            calls << 'run'
            seeds << args[0].executionParams.seed
            'e' + (++started)
        }
        status(_) >> { args -> new ExecutionDescDto(id: args[0].executionId, status: onStatus(args[0].executionId), message: 'why') }
        stop(_) >> { args -> calls << 'stop ' + args[0].executionId; 'ok' }
    }
    def results = Stub(ExecutionResultsFacade) {
        collectResults(_) >> 'ok'
        stats(_) >> new ExecutionStatsDto(
                time: new ExecutionStatsDto.TimeStatsDto(ddmTotalProcessing: 12, ddmTotalTrainingProcessing: 10),
                transfer: new ExecutionStatsDto.TransferStatsDto(localBytes: 3, globalBytes: 4),
                data: new ExecutionStatsDto.DataStatsDto(trainingBytes: 100))
    }
    def validation = Stub(ValidationResultsFacade) {
        validate(_) >> new ValidationMetricsDto(metrics: [ARI: 0.5d])
    }
    def instances = Stub(InstanceFacade) {
        addresses(_) >> {
            if (!alive) {
                throw new NullPointerException()
            }
            [new InstanceAddrDto(type: 'master'), new InstanceAddrDto(type: 'worker'), new InstanceAddrDto(type: 'worker')]
        }
        status(_) >> { alive }
        dataScatter(_) >> '{"strategyName":"x","labelCounts":{"n1":{"A":2}}}'
    }

    def distances = Stub(DistanceFunctionFacade) {
        broadcast(_) >> { calls << 'send distance'; 'ok' }
    }
    def setups = Stub(ExperimentSetups) {
        record(_) >> new ExperimentSetup(platformVersion: 'abc')
    }

    ExperimentRunner runner() {
        new ExperimentRunner(algorithms, data, executions, results, validation, instances, distances, setups, new ExperimentStorage(dir.toString()), 1)
    }

    def request(Map changes = [:]) {
        new ExperimentRequest([instanceId  : 'i', algorithmId: 'a', trainDataId: 'train', params: [groups: '3', seed: '7'], runs: 2, seed: 1L,
                               partitionings: [partitioning('iid-u', 'uniform'), partitioning('pps-s', 'most')]] + changes)
    }

    def partitioning(String code, String strategy) {
        new ExperimentRequest.Partitioning(code: code, name: code, strategy: strategy)
    }

    def finished(ExperimentRunner runner, String id) {
        while (runner.get(id).status in [Experiment.Status.QUEUED, Experiment.Status.RUNNING]) {
            sleep(5)
        }
        runner.get(id)
    }

    def "creates every partitioning once and runs the algorithm on it n times"() {
        given:
        def runner = runner()

        when:
        def experiment = finished(runner, runner.start(request()))

        then:
        calls == ['send', 'scatter train uniform', 'run', 'run', 'scatter train most', 'run', 'run']
        seeds == ['7', '8', '7', '8']
        experiment.status == Experiment.Status.FINISHED
        experiment.algorithmName == 'DK-means'
        experiment.trainDataName == 'train.csv'
        experiment.workers == 2
        experiment.setup.platformVersion == 'abc'
        experiment.partitionings*.labelCounts == [[n1: [A: 2]], [n1: [A: 2]]]
        experiment.partitionings[1].runs*.executionId == ['e3', 'e4']
        with(experiment.partitionings[0].runs[1]) {
            status == 'FINISHED'
            seed == '8'
            metrics == [ARI: 0.5d]
            processingTime == 12
            trainingTime == 10
            localBytes == 3
            globalBytes == 4
            trainingBytes == 100
        }
    }

    def "scatters test data once"() {
        given:
        type = 'classification'
        def runner = runner()

        when:
        finished(runner, runner.start(request(testDataId: 'test', runs: 1)))

        then:
        calls.count { it.startsWith('scatter test') } == 1
        calls[1] == 'scatter test uniform'
    }

    def "sends an own distance function to the nodes"() {
        given:
        def runner = runner()

        when:
        finished(runner, runner.start(request(params: [distanceFunctionId: 'd'], runs: 1)))

        then:
        calls.take(2) == ['send', 'send distance']
    }

    def "a failed run is recorded and the next one starts"() {
        given:
        onStatus = { it == 'e1' ? 'FAILED' : 'FINISHED' }
        def runner = runner()

        when:
        def experiment = finished(runner, runner.start(request()))

        then:
        experiment.status == Experiment.Status.FINISHED
        experiment.partitionings[0].runs*.status == ['FAILED', 'FINISHED']
        experiment.partitionings[0].runs[0].message == 'why'
    }

    def "a partitioning that cannot be created is recorded and the next one starts"() {
        given:
        onScatter = { if (it == 'uniform') throw new IllegalArgumentException('too few labels') }
        def runner = runner()

        when:
        def experiment = finished(runner, runner.start(request()))

        then:
        experiment.status == Experiment.Status.FINISHED
        experiment.partitionings[0].message == 'too few labels'
        experiment.partitionings[0].runs.empty
        experiment.partitionings[1].runs.size() == 2
    }

    def "an answer that is missing for a moment does not fail the run"() {
        given:
        int asked = 0
        onStatus = { if (asked++ < 3) throw new IllegalStateException('404'); 'FINISHED' }
        def runner = runner()

        when:
        def experiment = finished(runner, runner.start(request(runs: 1)))

        then:
        experiment.partitionings*.runs*.status == [['FINISHED'], ['FINISHED']]
    }

    def "stops the current run and keeps what was measured"() {
        given:
        def second = new CountDownLatch(1)
        onStatus = { if (it == 'e1') return 'FINISHED'; second.countDown(); calls.contains('stop e2') ? 'STOPPED' : 'STARTED' }
        def runner = runner()
        def id = runner.start(request())
        second.await()

        when:
        runner.stop(id)
        def experiment = finished(runner, id)

        then:
        experiment.status == Experiment.Status.STOPPED
        calls.contains('stop e2')
        calls.count('run') == 2
        experiment.partitionings[0].runs*.status == ['FINISHED', 'STOPPED']
    }

    def "ends when the instance is gone"() {
        given:
        onStatus = { alive = false; throw new IllegalStateException('refused') }
        def runner = runner()

        when:
        def experiment = finished(runner, runner.start(request()))

        then:
        experiment.status == Experiment.Status.FAILED
        experiment.message.contains('instance')
        calls.count('run') == 1
    }

    def "an instance is busy only while its experiment runs"() {
        given:
        boolean finish = false
        onStatus = { finish ? 'FINISHED' : 'STARTED' }
        def runner = runner()
        def id = runner.start(request())

        expect:
        runner.isBusy('i')
        !runner.isBusy('other')

        when:
        finish = true
        finished(runner, id)

        then:
        !runner.isBusy('i')
    }

    def "experiments on one instance run one after another in the order they were added"() {
        given:
        boolean finish = false
        onStatus = { finish ? 'FINISHED' : 'STARTED' }
        def runner = runner()

        when:
        def first = runner.start(request(runs: 1))
        def second = runner.start(request(runs: 1, params: [seed: '20']))
        def third = runner.start(request(runs: 1, params: [seed: '30']))
        def elsewhere = runner.start(request(runs: 1, instanceId: 'other', params: [seed: '40']))

        then:
        [first, second, third, elsewhere].collect { runner.get(it).status } == [Experiment.Status.RUNNING, Experiment.Status.QUEUED,
                                                                                Experiment.Status.QUEUED, Experiment.Status.RUNNING]
        runner.get(second).partitionings*.runs == [[], []]

        when:
        finish = true
        def all = [first, second, third, elsewhere].collect { finished(runner, it) }

        then:
        all*.status.unique() == [Experiment.Status.FINISHED]
        seeds.findAll { it != '40' } == ['7', '7', '20', '20', '30', '30']
        !all[1].started.isBefore(all[0].stopped)
        !all[2].started.isBefore(all[1].stopped)
    }

    def "waits for an algorithm that runs on the instance"() {
        given:
        otherRun = true
        def runner = runner()

        when:
        def id = runner.start(request())
        sleep(50)

        then:
        runner.get(id).status == Experiment.Status.QUEUED
        calls.empty

        when:
        otherRun = false

        then:
        finished(runner, id).status == Experiment.Status.FINISHED
    }

    def "a waiting experiment can be stopped and the next one is not held up"() {
        given:
        boolean finish = false
        onStatus = { finish ? 'FINISHED' : 'STARTED' }
        def runner = runner()
        def first = runner.start(request(runs: 1))
        def second = runner.start(request(params: [seed: '20']))
        def third = runner.start(request(runs: 1))

        when:
        runner.remove(second)

        then:
        thrown(IllegalStateException)

        when:
        runner.stop(second)
        def stopped = finished(runner, second)

        then:
        stopped.status == Experiment.Status.STOPPED
        runner.get(first).status == Experiment.Status.RUNNING

        when:
        finish = true

        then:
        finished(runner, third).status == Experiment.Status.FINISHED
        !seeds.contains('20')
    }

    def "a waiting experiment fails when its instance is removed"() {
        given:
        otherRun = true
        def runner = runner()
        def id = runner.start(request())

        when:
        alive = false
        def experiment = finished(runner, id)

        then:
        experiment.status == Experiment.Status.FAILED
        experiment.message.contains('instance')
        calls.empty
    }

    def "refuses #reason"() {
        given:
        type = algorithmType

        when:
        runner().start(request(changes))

        then:
        def e = thrown(IllegalArgumentException)
        e.message.contains(text)

        where:
        reason                            | algorithmType    | changes              || text
        'no partitionings'                | 'clustering'     | [partitionings: []]  || 'partitioning'
        'no runs'                         | 'clustering'     | [runs: 0]            || 'runs'
        'classification without test data' | 'classification' | [:]                  || 'test data'
        'a seed that is not a number'     | 'clustering'     | [params: [seed: 'x']] || 'seed'
    }

    def "after a restart finished experiments are kept and an interrupted one is shown as stopped"() {
        given:
        def first = runner()
        def done = first.start(request())
        finished(first, done)
        def storage = new ExperimentStorage(dir.toString())
        def interrupted = first.get(done)
        interrupted.id = 'cut'
        interrupted.status = Experiment.Status.RUNNING
        storage.save(interrupted)
        interrupted.id = 'waiting'
        interrupted.status = Experiment.Status.QUEUED
        storage.save(interrupted)

        when:
        def second = runner()

        then:
        second.get(done).status == Experiment.Status.FINISHED
        second.get(done).partitionings[0].runs[0].metrics == [ARI: 0.5d]
        second.get('cut').status == Experiment.Status.STOPPED
        second.get('waiting').status == Experiment.Status.STOPPED
        second.all()*.id as Set == [done, 'cut', 'waiting'] as Set

        when:
        second.remove('cut')
        second.remove('waiting')

        then:
        runner().all()*.id == [done]
    }

}
