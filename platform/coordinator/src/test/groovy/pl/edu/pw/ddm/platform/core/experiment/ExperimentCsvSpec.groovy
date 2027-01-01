package pl.edu.pw.ddm.platform.core.experiment

import spock.lang.Specification

class ExperimentCsvSpec extends Specification {

    def "writes one row per run"() {
        given:
        def experiment = new Experiment(trainDataName: 'iris.data', workers: 3, algorithmName: 'DK-means', params: [groups: '3'],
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
                'executionId,message'
        lines[1] == 'iris.data,3,pps-s,most,a=1;b=2,DK-means,"{""groups"":""3""}",1,7,FINISHED,0.5,,,,,12,10,30,20,100,0.5,e1,'
        lines[2].endsWith(',FAILED,,,,,,,,,,,,e2,"a, ""b"""')
        lines.size() == 3
    }

}
