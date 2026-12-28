package pl.edu.pw.ddm.platform.runner.transport;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpRequest.BodyPublisher;
import java.net.http.HttpRequest.BodyPublishers;
import java.net.http.HttpResponse;
import java.net.http.HttpResponse.BodyHandlers;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

import pl.edu.pw.ddm.platform.runner.models.ModelWrapper;

public final class HttpWorkerTransport implements WorkerTransport {

    private static final Duration TRANSFER_TIMEOUT = Duration.ofMinutes(10);
    private static final Duration PING_TIMEOUT = Duration.ofSeconds(10);
    private static final long PING_SECONDS = 5;
    private static final long POLL_MILLIS = 200;

    private final List<URI> agents;
    private final String executionId;
    private final int cpu;
    private final int memoryInGb;
    private final HttpClient client = HttpClient.newBuilder()
            .version(HttpClient.Version.HTTP_1_1)
            .connectTimeout(PING_TIMEOUT)
            .build();
    private final ScheduledExecutorService pinger = Executors.newSingleThreadScheduledExecutor(
            Thread.ofPlatform().daemon().factory());
    private boolean closed;

    public HttpWorkerTransport(List<URI> agents, String executionId, int cpu, int memoryInGb) {
        this.agents = List.copyOf(agents);
        this.executionId = executionId;
        this.cpu = cpu;
        this.memoryInGb = memoryInGb;
    }

    @Override
    public int size() {
        return agents.size();
    }

    @Override
    public void start(List<Path> jars) {
        var boundary = UUID.randomUUID().toString();
        for (int node = 0; node < size(); ++node) {
            var request = HttpRequest.newBuilder(uri(node, ""))
                    .timeout(TRANSFER_TIMEOUT)
                    .header("Content-Type", "multipart/form-data; boundary=" + boundary)
                    .POST(multipart(boundary, jars));
            expect(node, 200, send(node, request.build()));
        }
        pinger.scheduleWithFixedDelay(this::ping, PING_SECONDS, PING_SECONDS, TimeUnit.SECONDS);
    }

    @Override
    public List<ModelWrapper> runAll(List<StageTask> tasks) {
        var ids = new ArrayList<String>();
        for (int node = 0; node < tasks.size(); ++node) {
            var request = HttpRequest.newBuilder(uri(node, "/tasks"))
                    .timeout(TRANSFER_TIMEOUT)
                    .POST(BodyPublishers.ofByteArray(serialize(node, tasks.get(node))));
            ids.add(new String(expect(node, 202, send(node, request.build())), StandardCharsets.UTF_8));
        }

        var results = new ModelWrapper[tasks.size()];
        int pending = tasks.size();
        while (pending > 0) {
            for (int node = 0; node < tasks.size(); ++node) {
                if (results[node] == null) {
                    results[node] = poll(node, ids.get(node));
                    if (results[node] != null) {
                        --pending;
                    }
                }
            }
            if (pending > 0) {
                pause();
            }
        }
        return List.of(results);
    }

    @Override
    public void close() {
        if (closed) {
            return;
        }
        closed = true;
        pinger.shutdownNow();
        for (int node = 0; node < size(); ++node) {
            try {
                send(node, HttpRequest.newBuilder(uri(node, "")).timeout(PING_TIMEOUT).DELETE().build());
            } catch (StageFailedException e) {
                System.err.println("Could not stop worker: " + e.getMessage());
            }
        }
        client.shutdownNow();
    }

    private ModelWrapper poll(int node, String taskId) {
        var request = HttpRequest.newBuilder(uri(node, "/tasks/" + taskId))
                .timeout(TRANSFER_TIMEOUT)
                .GET()
                .build();
        var response = send(node, request);
        if (response.statusCode() == 202) {
            return null;
        }
        var body = expect(node, 200, response);
        try (var stream = new ObjectInputStream(new ByteArrayInputStream(body))) {
            var result = (StageResult) stream.readObject();
            if (result.error() != null) {
                throw new StageFailedException(node, result.error());
            }
            return result.wrapper();
        } catch (IOException | ClassNotFoundException e) {
            throw new StageFailedException(node, "unreadable result: " + e);
        }
    }

    private void ping() {
        for (var node = 0; node < size(); ++node) {
            var request = HttpRequest.newBuilder(uri(node, "/ping"))
                    .timeout(PING_TIMEOUT)
                    .POST(BodyPublishers.noBody())
                    .build();
            client.sendAsync(request, BodyHandlers.discarding());
        }
    }

    private BodyPublisher multipart(String boundary, List<Path> jars) {
        var parts = new ArrayList<BodyPublisher>();
        try {
            for (var jar : jars) {
                parts.add(text("--" + boundary + "\r\nContent-Disposition: form-data; name=\"jars\"; filename=\""
                        + jar.getFileName() + "\"\r\nContent-Type: application/java-archive\r\n\r\n"));
                parts.add(BodyPublishers.ofFile(jar));
                parts.add(text("\r\n"));
            }
        } catch (IOException e) {
            throw new IllegalStateException("Cannot read jar", e);
        }
        parts.add(text(field(boundary, "cpu", cpu) + field(boundary, "memory", memoryInGb)
                + "--" + boundary + "--\r\n"));
        return BodyPublishers.concat(parts.toArray(BodyPublisher[]::new));
    }

    private static String field(String boundary, String name, int value) {
        return "--" + boundary + "\r\nContent-Disposition: form-data; name=\"" + name + "\"\r\n\r\n" + value + "\r\n";
    }

    private static BodyPublisher text(String value) {
        return BodyPublishers.ofString(value);
    }

    private URI uri(int node, String suffix) {
        return agents.get(node).resolve("/agent/worker/" + executionId + suffix);
    }

    private HttpResponse<byte[]> send(int node, HttpRequest request) {
        try {
            return client.send(request, BodyHandlers.ofByteArray());
        } catch (IOException e) {
            throw new StageFailedException(node, "worker unreachable: " + e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new StageFailedException(node, "interrupted");
        }
    }

    private static byte[] expect(int node, int status, HttpResponse<byte[]> response) {
        if (response.statusCode() != status) {
            throw new StageFailedException(node, "worker answered " + response.statusCode() + ": "
                    + new String(response.body(), StandardCharsets.UTF_8));
        }
        return response.body();
    }

    private static byte[] serialize(int node, StageTask task) {
        try (var bytes = new ByteArrayOutputStream(); var stream = new ObjectOutputStream(bytes)) {
            stream.writeObject(task);
            stream.flush();
            return bytes.toByteArray();
        } catch (IOException e) {
            throw new StageFailedException(node, "cannot serialize task: " + e);
        }
    }

    private static void pause() {
        try {
            Thread.sleep(POLL_MILLIS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("interrupted", e);
        }
    }

}
