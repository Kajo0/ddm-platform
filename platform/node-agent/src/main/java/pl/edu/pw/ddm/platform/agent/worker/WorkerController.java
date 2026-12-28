package pl.edu.pw.ddm.platform.agent.worker;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.ObjectOutputStream;
import java.io.UncheckedIOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpRequest.BodyPublishers;
import java.net.http.HttpResponse;
import java.net.http.HttpResponse.BodyHandlers;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;
import java.util.concurrent.TimeUnit;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Profile;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;
import pl.edu.pw.ddm.platform.agent.util.ProfileConstants;
import pl.edu.pw.ddm.platform.runner.transport.StageResult;

@RestController
@RequestMapping("agent/worker/{executionId}")
@Profile(ProfileConstants.WORKER)
@RequiredArgsConstructor
class WorkerController {

    private final WorkerProcessManager manager;
    private final HttpClient client = HttpClient.newBuilder()
            .version(HttpClient.Version.HTTP_1_1)
            .build();

    @Value("${worker.response-timeout}")
    private Duration responseTimeout;

    @PostMapping
    void start(@PathVariable String executionId,
               @RequestPart("jars") List<MultipartFile> jars,
               @RequestParam("cpu") int cpu,
               @RequestParam("memory") int memory) throws IOException {
        manager.start(executionId, jars, cpu, memory);
    }

    @PostMapping("tasks")
    void submit(@PathVariable String executionId,
                HttpServletRequest request,
                HttpServletResponse response) throws IOException {
        var body = BodyPublishers.ofInputStream(() -> body(request));
        forward(executionId, "/tasks", "POST", body, response);
    }

    @GetMapping("tasks/{taskId}")
    void poll(@PathVariable String executionId,
              @PathVariable String taskId,
              HttpServletResponse response) throws IOException {
        forward(executionId, "/tasks/" + taskId, "GET", BodyPublishers.noBody(), response);
    }

    @PostMapping("ping")
    void ping(@PathVariable String executionId, HttpServletResponse response) throws IOException {
        forward(executionId, "/ping", "POST", BodyPublishers.noBody(), response);
    }

    @DeleteMapping
    void stop(@PathVariable String executionId) {
        manager.stop(executionId);
    }

    private void forward(String executionId,
                         String path,
                         String method,
                         HttpRequest.BodyPublisher body,
                         HttpServletResponse response) throws IOException {
        var worker = manager.find(executionId);
        if (worker == null) {
            fail(response, 404, "no worker for execution " + executionId);
            return;
        }
        var request = HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + worker.port() + path))
                .method(method, body);
        if (!path.equals("/tasks")) {
            request.timeout(responseTimeout);
        }
        HttpResponse<InputStream> answer;
        try {
            answer = client.send(request.build(), BodyHandlers.ofInputStream());
        } catch (IOException e) {
            workerGone(worker.process(), method.equals("GET"), e, response);
            return;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            fail(response, 500, "interrupted");
            return;
        }
        response.setStatus(answer.statusCode());
        try (var stream = answer.body()) {
            stream.transferTo(response.getOutputStream());
        }
    }

    private static void workerGone(Process process, boolean asResult, IOException cause, HttpServletResponse response)
            throws IOException {
        var reason = "worker not responding: " + cause;
        try {
            if (process.waitFor(2, TimeUnit.SECONDS)) {
                reason = "worker process exited with code " + process.exitValue();
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
        if (asResult) {
            var bytes = new ByteArrayOutputStream();
            try (var stream = new ObjectOutputStream(bytes)) {
                stream.writeObject(new StageResult(null, reason));
            }
            response.setStatus(200);
            response.getOutputStream().write(bytes.toByteArray());
        } else {
            fail(response, 502, reason);
        }
    }

    private static void fail(HttpServletResponse response, int status, String message) throws IOException {
        response.setStatus(status);
        response.getOutputStream().write(message.getBytes(StandardCharsets.UTF_8));
    }

    private static InputStream body(HttpServletRequest request) {
        try {
            return request.getInputStream();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

}
