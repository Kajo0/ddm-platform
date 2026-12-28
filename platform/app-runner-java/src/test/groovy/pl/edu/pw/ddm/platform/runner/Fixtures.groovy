package pl.edu.pw.ddm.platform.runner

import pl.edu.pw.ddm.platform.interfaces.algorithm.central.CentralDdmPipeline
import tools.jackson.databind.json.JsonMapper

import java.nio.file.Files
import java.nio.file.Path

class Fixtures {

    static final String PACKAGE = 'pl.edu.pw.ddm.platform.runner.fixture'
    static final File JAR = new File(System.getProperty('fixture.jar'))

    static void partitions(Path root, int nodes) {
        int id = 1
        (0..<nodes).each { node ->
            def data = Files.createDirectories(root.resolve("node-$node/train1"))
            data.resolve('desc').text =
                    'separator=,\nidIndex=0\nlabelIndex=2\nattributesAmount=1\ncolTypes=numeric,numeric,nominal\n'
            data.resolve('train').text = (0..node).collect { "${id++},1.0,a" }.join('\n')
        }
    }

    static JsonArgsDto args(Path dir, CentralDdmPipeline pipeline, Map<String, String> params = [:]) {
        def args = new JsonArgsDto()
        args.masterNode = 'master'
        args.workerNodes = 'node-0:1,node-1:1,node-2:1'
        args.algorithmPackageName = PACKAGE
        args.pipeline = JsonMapper.builder().build().writeValueAsString(pipeline)
        args.executionPath = dir.resolve('executions').toString()
        args.datasetsPath = dir.resolve('data').toString()
        args.trainDataId = 'train1'
        args.distanceFunctionName = 'none'
        args.executionId = 'exec-1'
        args.executionParams = params
        args.workerJars = [JAR.path]
        args
    }

    static InitParamsDto init(Path dir, Path datasets, Map<String, String> params = [:]) {
        InitParamsDto.builder()
                .executionPath(dir.resolve('executions').toString())
                .datasetsPath(datasets.toString())
                .trainDataId('train1')
                .executionId('exec-1')
                .algorithmPackageName(PACKAGE)
                .distanceFunctionName('none')
                .executionParams(params)
                .build()
    }

}
