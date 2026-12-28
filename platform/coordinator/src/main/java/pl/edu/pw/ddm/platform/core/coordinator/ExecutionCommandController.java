package pl.edu.pw.ddm.platform.core.coordinator;

import java.util.Collections;
import java.util.Map;
import java.util.Optional;

import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.SneakyThrows;
import org.apache.commons.lang3.StringUtils;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import pl.edu.pw.ddm.platform.core.execution.ExecutionFacade;
import pl.edu.pw.ddm.platform.core.execution.ExecutionResultsFacade;
import pl.edu.pw.ddm.platform.core.execution.dto.ExecutionDescDto;
import pl.edu.pw.ddm.platform.core.util.Json;
import tools.jackson.core.type.TypeReference;

@RestController
@RequestMapping("coordinator/command/execution")
@AllArgsConstructor(access = AccessLevel.PACKAGE)
class ExecutionCommandController {

    private final ExecutionFacade executionFacade;
    private final ExecutionResultsFacade executionResultsFacade;

    @PostMapping("start/{instanceId}/{algorithmId}/{trainDataId}")
    String start(@PathVariable String instanceId,
                 @PathVariable String algorithmId,
                 @PathVariable String trainDataId,
                 @RequestParam(value = "testDataId", required = false) String testDataId,
                 @RequestParam("executionParams") String executionParamsJson) {
        ExecutionFacade.StartRequest req = ExecutionFacade.StartRequest.builder()
                .instanceId(instanceId)
                .algorithmId(algorithmId)
                .trainDataId(trainDataId)
                .testDataId(testDataId)
                .executionParams(mapFromJsonString(executionParamsJson))
                .build();
        return executionFacade.start(req);
    }

    @GetMapping("stop/{executionId}")
    String stop(@PathVariable String executionId) {
        return Optional.of(executionId)
                .map(ExecutionFacade.StopRequest::of)
                .map(executionFacade::stop)
                .get();
    }

    @GetMapping("status/{executionId}")
    ExecutionDescDto status(@PathVariable String executionId) {
        return Optional.of(executionId)
                .map(ExecutionFacade.StatusRequest::of)
                .map(executionFacade::status)
                .get();
    }

    @GetMapping("results/collect/{executionId}")
    String collectResults(@PathVariable String executionId) {
        return Optional.of(executionId)
                .map(ExecutionResultsFacade.CollectResultsRequest::of)
                .map(executionResultsFacade::collectResults)
                .get();
    }

    @GetMapping("logs/collect/{executionId}")
    String collectLogs(@PathVariable String executionId) {
        return Optional.of(executionId)
                .map(ExecutionResultsFacade.CollectLogsRequest::of)
                .map(executionResultsFacade::collectLogs)
                .get();
    }

    @GetMapping("logs/fetch/{executionId}/{nodeId}/{count}")
    String fetchLogs(@PathVariable String executionId, @PathVariable String nodeId, @PathVariable Integer count) {
        var builder = ExecutionResultsFacade.FetchLogsRequest.builder()
                .executionId(executionId)
                .nodeId(nodeId);

        if (count < 0) {
            builder.last(count * -1);
        } else {
            builder.start(count);
        }

        return executionResultsFacade.fetchLogs(builder.build());
    }

    @GetMapping(value = "info", produces = MediaType.APPLICATION_JSON_VALUE)
    String executedInfo() {
        return executionFacade.info();
    }

    @SneakyThrows
    private Map<String, String> mapFromJsonString(String executionParamsJson) {
        if (StringUtils.isBlank(executionParamsJson)) {
            return Collections.emptyMap();
        } else {
            return Json.FILE.readValue(executionParamsJson, new TypeReference<>() {
            });
        }
    }

}
