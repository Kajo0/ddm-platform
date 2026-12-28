package pl.edu.pw.ddm.platform.runner.worker;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import pl.edu.pw.ddm.platform.runner.transport.StageResult;
import pl.edu.pw.ddm.platform.runner.transport.StageTask;

public final class WorkerMain {

    private static final long POLL_HOLD_MILLIS = 500;
    private static final long IDLE_LIMIT = Duration.ofMinutes(10).toNanos();

    private final Map<String, Future<byte[]>> tasks = new ConcurrentHashMap<>();
    private final ExecutorService stages = Executors.newSingleThreadExecutor();
    private final StageExecutor executor;
    private volatile long lastRequest = System.nanoTime();

    private WorkerMain(String address) {
        this.executor = new StageExecutor(address);
    }

    public static void main(String[] args) throws IOException, InterruptedException {
        var worker = new WorkerMain(InetAddress.getLocalHost().toString());
        var server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/", worker::handle);
        server.setExecutor(Executors.newVirtualThreadPerTaskExecutor());
        server.start();
        System.out.println("PORT=" + server.getAddress().getPort());
        System.out.flush();

        while (System.nanoTime() - worker.lastRequest < IDLE_LIMIT) {
            Thread.sleep(Duration.ofSeconds(10));
        }
        System.exit(0);
    }

    private void handle(HttpExchange exchange) throws IOException {
        lastRequest = System.nanoTime();
        var path = exchange.getRequestURI().getPath();
        try (exchange) {
            if (path.equals("/ping")) {
                reply(exchange, 200, new byte[0]);
            } else if (path.equals("/tasks")) {
                submit(exchange);
            } else if (path.startsWith("/tasks/")) {
                poll(exchange, path.substring("/tasks/".length()));
            } else {
                reply(exchange, 404, new byte[0]);
            }
        }
    }

    private void submit(HttpExchange exchange) throws IOException {
        try (var stream = new ObjectInputStream(new ByteArrayInputStream(exchange.getRequestBody().readAllBytes()))) {
            var task = (StageTask) stream.readObject();
            var id = UUID.randomUUID().toString();
            tasks.put(id, stages.submit(() -> run(task)));
            reply(exchange, 202, id.getBytes(StandardCharsets.UTF_8));
        } catch (Exception | Error e) {
            e.printStackTrace();
            reply(exchange, 500, e.toString().getBytes(StandardCharsets.UTF_8));
        }
    }

    private void poll(HttpExchange exchange, String id) throws IOException {
        var task = tasks.get(id);
        if (task == null) {
            reply(exchange, 404, "unknown task".getBytes(StandardCharsets.UTF_8));
        } else {
            try {
                reply(exchange, 200, task.get(POLL_HOLD_MILLIS, TimeUnit.MILLISECONDS));
                tasks.remove(id);
            } catch (TimeoutException e) {
                reply(exchange, 202, new byte[0]);
            } catch (Exception e) {
                reply(exchange, 500, e.toString().getBytes(StandardCharsets.UTF_8));
            }
        }
    }

    private byte[] run(StageTask task) throws IOException {
        try {
            return serialize(new StageResult(executor.execute(task), null));
        } catch (Throwable e) {
            e.printStackTrace();
            return serialize(new StageResult(null, e.toString()));
        }
    }

    private static byte[] serialize(StageResult result) throws IOException {
        try (var bytes = new ByteArrayOutputStream(); var stream = new ObjectOutputStream(bytes)) {
            stream.writeObject(result);
            stream.flush();
            return bytes.toByteArray();
        }
    }

    private static void reply(HttpExchange exchange, int status, byte[] body) throws IOException {
        exchange.sendResponseHeaders(status, body.length == 0 ? -1 : body.length);
        if (body.length > 0) {
            exchange.getResponseBody().write(body);
        }
    }

}
