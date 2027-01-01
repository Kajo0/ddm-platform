package pl.edu.pw.ddm.platform.core.experiment

import org.springframework.beans.factory.ObjectProvider
import org.springframework.boot.info.BuildProperties
import pl.edu.pw.ddm.platform.core.algorithm.AlgorithmFacade
import pl.edu.pw.ddm.platform.core.algorithm.dto.AlgorithmDescDto
import pl.edu.pw.ddm.platform.core.data.DataFacade
import pl.edu.pw.ddm.platform.core.data.DistanceFunctionFacade
import pl.edu.pw.ddm.platform.core.data.PartitioningStrategyFacade
import pl.edu.pw.ddm.platform.core.data.dto.DataDescDto
import pl.edu.pw.ddm.platform.core.data.dto.StoredJarDto
import pl.edu.pw.ddm.platform.core.instance.InstanceFacade
import pl.edu.pw.ddm.platform.core.instance.dto.InstanceSetupDto
import spock.lang.Specification
import spock.lang.TempDir

import java.nio.file.Path

class ExperimentSetupsSpec extends Specification {

    @TempDir
    Path dir

    Map<String, String> loaded = [:]
    boolean instanceExists = true
    List<String> created = []
    def setup = new InstanceSetupDto(type: 'LOCAL_DOCKER')

    def instances = Stub(InstanceFacade) {
        describeSetup('i') >> setup
        exists('i') >> { instanceExists }
        recreate(_, _) >> { String id, InstanceSetupDto s -> created << id }
    }
    def data = Stub(DataFacade) {
        description(_) >> { args -> new DataDescDto(id: args[0].dataId, originalName: args[0].dataId + '.csv', numberOfSamples: 3) }
        dataFile(_) >> { args -> file(args[0].dataId) }
        exists(_) >> { String id -> loaded.containsKey(id) }
        restore(_, _) >> { DataDescDto d, byte[] content -> loaded[d.id] = new String(content) }
    }
    def algorithms = Stub(AlgorithmFacade) {
        description(_) >> new AlgorithmDescDto(id: 'a', originalName: 'a.jar')
        file(_) >> { file('a') }
        exists(_) >> { String id -> loaded.containsKey(id) }
        load(_) >> { args -> loaded.a = new String(args[0].jar); 'a' }
    }
    def strategies = Stub(PartitioningStrategyFacade) {
        find(_) >> { String name -> name in ['own', 's'] && loaded.containsKey('s') ? Optional.of(jar('s')) : Optional.empty() }
        restore(_, _) >> { String name, byte[] content -> loaded.s = new String(content); 's' }
    }
    def distances = Stub(DistanceFunctionFacade) {
        find(_) >> { String name -> name in ['dist', 'd'] && loaded.containsKey('d') ? Optional.of(jar('d')) : Optional.empty() }
        restore(_, _) >> { String name, byte[] content -> loaded.d = new String(content); 'd' }
    }
    def setups = new ExperimentSetups(instances, data, algorithms, strategies, distances, new ExperimentFiles(dir.toString()),
            Stub(ObjectProvider) { getIfAvailable() >> new BuildProperties(new Properties([commit: 'abc'])) })

    def setup() {
        loaded.putAll([train: 'rows', test: 'rows', a: 'algorithm', s: 'strategy', d: 'distance'])
    }

    private File file(String id) {
        def file = dir.resolve('upload-' + id).toFile()
        file.text = loaded[id]
        file
    }

    private StoredJarDto jar(String id) {
        new StoredJarDto(id, id + '.jar', file(id))
    }

    private Experiment experiment() {
        def experiment = new Experiment(instanceId: 'i', algorithmId: 'a', trainDataId: 'train', testDataId: 'test',
                params: [distanceFunctionId: 'd'], partitionings: [
                new Experiment.Partitioning(strategy: 'uniform'), new Experiment.Partitioning(strategy: 'own', distanceFunction: 'dist')])
        experiment.setup = setups.record(experiment)
        experiment
    }

    private List<String> copies() {
        dir.resolve('files').toFile().list().sort()
    }

    def "records the instance, the versions and every file that was used"() {
        when:
        def recorded = experiment().setup

        then:
        recorded.instance.is(setup)
        recorded.platformVersion == 'abc'
        recorded.coordinatorJava
        recorded.files*.id == ['train', 'test', 'a', 's', 'd']
        recorded.files*.name == ['train.csv', 'test.csv', 'a.jar', 's.jar', 'd.jar']
        recorded.files[0].data.numberOfSamples == 3
        copies() == recorded.files*.sha256.unique().sort()
        copies().size() == 4
    }

    def "brings back the instance and files that are gone"() {
        given:
        def experiment = experiment()
        def before = new HashMap(loaded)
        loaded.clear()
        instanceExists = false

        when:
        setups.recreate(experiment)

        then:
        loaded == before
        created == ['i']
    }

    def "does nothing when nothing is missing"() {
        when:
        setups.recreate(experiment())

        then:
        created.empty
    }

    def "refuses when #problem"() {
        given:
        def experiment = experiment()
        change(this, experiment)

        when:
        setups.recreate(experiment)

        then:
        def e = thrown(IllegalStateException)
        e.message.contains(text)

        where:
        problem                                  | text              | change
        'another file with the same id is loaded' | 'other content'   | { spec, old -> spec.loaded.train = 'others' }
        'the copy was deleted'                   | 'train.csv'       | { spec, old -> spec.loaded.remove('train'); spec.dir.resolve('files').toFile().deleteDir() }
        'the experiment is an old one'           | 'not recorded'    | { spec, old -> old.setup = null }
    }

    def "removes copies that no other experiment needs"() {
        given:
        def first = experiment()
        loaded.a = 'newer algorithm'
        def second = experiment()

        when:
        setups.removeFiles(first.setup, [second, new Experiment()])

        then:
        copies() == second.setup.files*.sha256.unique().sort()
    }

}
