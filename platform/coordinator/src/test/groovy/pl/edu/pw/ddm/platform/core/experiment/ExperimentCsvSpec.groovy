package pl.edu.pw.ddm.platform.core.experiment

import pl.edu.pw.ddm.platform.core.instance.dto.InstanceSetupDto
import spock.lang.Specification

class ExperimentCsvSpec extends Specification {

    def "writes one row per run"() {
        given:
        def experiment = new Experiment(trainDataName: 'iris.data', workers: 3, algorithmName: 'DK-means', params: [groups: '3'],
                setup: new ExperimentSetup(platformVersion: 'abc', instance: new InstanceSetupDto(
                        nodes: [new InstanceSetupDto.Node(type: 'master', cpu: 2, memoryInGb: 4),
                                new InstanceSetupDto.Node(type: 'worker', cpu: 2, memoryInGb: 3)],
                        host: new InstanceSetupDto.Host(cores: 8, memoryInBytes: 16, processor: 'i5'))),
                partitionings: [
                        new Experiment.Partitioning(code: 'pps-s', strategy: 'most', strategyParams: 'a=1;b=2', runs: [
                                new Experiment.Run(executionId: 'e1', seed: '7', status: 'FINISHED', metrics: [ARI: 0.5d], processingTime: 12,
                                        trainingTime: 10, localBytes: 30, globalBytes: 20, trainingBytes: 100),
                                new Experiment.Run(executionId: 'e2', seed: '8', status: 'FAILED', message: 'a, "b"')])])

        when:
        def lines = ExperimentCsv.write(experiment).readLines()

        then:
        lines[0] == 'data,nodes,partitioning,strategy,strategyParams,algorithm,algorithmParams,run,seed,status,ARI,accuracy,f-measure,' +
                'recall,precision,ddmTotalProcessing,ddmTotalTrainingProcessing,localBytes,globalBytes,trainingBytes,bytes ratio,' +
                'executionId,message,cpu,workerMemoryInGb,masterMemoryInGb,hostCores,hostMemoryInBytes,processor,platformVersion'
        lines[1] == 'iris.data,3,pps-s,most,a=1;b=2,DK-means,"{""groups"":""3""}",1,7,FINISHED,0.5,,,,,12,10,30,20,100,0.5,e1,,2,3,4,8,16,i5,abc'
        lines[2].endsWith(',FAILED,,,,,,,,,,,,e2,"a, ""b""",2,3,4,8,16,i5,abc')
        lines.size() == 3

        when: 'the setup was not recorded'
        experiment.setup = null

        then:
        ExperimentCsv.write(experiment).readLines()[1].endsWith('e1,,,,,,,,')
    }

}
