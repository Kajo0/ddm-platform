package pl.edu.pw.ddm.platform.core.experiment;

import java.util.List;

import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("coordinator/command/experiment")
@AllArgsConstructor(access = AccessLevel.PACKAGE)
class ExperimentCommandController {

    private final ExperimentRunner runner;

    @PostMapping("start")
    String start(@RequestBody ExperimentRequest request) {
        return runner.start(request);
    }

    @GetMapping("info")
    List<Experiment> info() {
        return runner.all();
    }

    @GetMapping("{id}")
    Experiment get(@PathVariable String id) {
        return runner.get(id);
    }

    @GetMapping("stop/{id}")
    String stop(@PathVariable String id) {
        runner.stop(id);
        return "ok";
    }

    @PostMapping("{id}/recreate")
    String recreate(@PathVariable String id) {
        runner.recreate(id);
        return "ok";
    }

    @GetMapping("remove/{id}")
    String remove(@PathVariable String id) {
        runner.remove(id);
        return "ok";
    }

    @GetMapping(value = "{id}/csv", produces = "text/csv;charset=UTF-8")
    ResponseEntity<String> csv(@PathVariable String id) {
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"experiment-%s.csv\"".formatted(id))
                .body(ExperimentCsv.write(runner.get(id)));
    }

}
