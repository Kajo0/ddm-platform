package pl.edu.pw.ddm.platform.agent.worker;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.File;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;

import jakarta.annotation.PreDestroy;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;
import org.springframework.util.FileSystemUtils;
import org.springframework.web.multipart.MultipartFile;
import pl.edu.pw.ddm.platform.agent.util.ProfileConstants;

@Slf4j
@Service
@Profile(ProfileConstants.WORKER)
class WorkerProcessManager {

    private static final String WORKER_CLASS = "pl.edu.pw.ddm.platform.runner.worker.WorkerMain";
    private static final String PORT_PREFIX = "PORT=";

    @Value("${apps.runner.path}")
    private String runnerJarPath;

    @Value("${paths.execution.path}")
    private String executionPath;

    @Value("${paths.execution.logs.worker-filename}")
    private String workerLogFilename;

    private Worker worker;

    record Worker(String executionId, Process process, int port, Path jars) {
    }

    synchronized void start(String executionId, List<MultipartFile> jars, int cpu, int memoryInGb) throws IOException {
        stop();
        var directory = Files.createDirectories(Path.of(executionPath, executionId));
        var classpath = new ArrayList<String>();
        classpath.add(runnerJarPath);
        var jarsDirectory = Files.createDirectories(directory.resolve("jars"));
        for (int i = 0; i < jars.size(); ++i) {
            var jar = jarsDirectory.resolve(i + ".jar").toAbsolutePath();
            jars.get(i).transferTo(jar);
            classpath.add(jar.toString());
        }

        var process = new ProcessBuilder(
                Path.of(System.getProperty("java.home"), "bin", "java").toString(),
                "-Xmx" + memoryInGb + "g",
                "-XX:ActiveProcessorCount=" + cpu,
                "-cp", String.join(File.pathSeparator, classpath),
                WORKER_CLASS,
                executionId)
                .redirectErrorStream(true)
                .start();
        worker = new Worker(executionId, process, awaitPort(process, directory.resolve(workerLogFilename)),
                jarsDirectory);
        log.info("Worker for execution '{}' listens on port {}.", executionId, worker.port());
    }

    synchronized Worker find(String executionId) {
        return worker != null && worker.executionId().equals(executionId) ? worker : null;
    }

    synchronized void stop(String executionId) {
        if (find(executionId) != null) {
            stop();
        }
    }

    @PreDestroy
    synchronized void stop() {
        if (worker == null) {
            return;
        }
        var process = worker.process();
        process.destroy();
        try {
            if (!process.waitFor(5, TimeUnit.SECONDS)) {
                process.destroyForcibly().waitFor();
            }
        } catch (InterruptedException e) {
            process.destroyForcibly();
            Thread.currentThread().interrupt();
        }
        deleteJars(worker.jars());
        worker = null;
    }

    private static void deleteJars(Path directory) {
        try {
            FileSystemUtils.deleteRecursively(directory);
        } catch (IOException e) {
            log.warn("Could not delete '{}': {}", directory, e.getMessage());
        }
    }

    private int awaitPort(Process process, Path logFile) throws IOException {
        var output = new BufferedReader(new InputStreamReader(process.getInputStream(), StandardCharsets.UTF_8));
        var writer = Files.newBufferedWriter(logFile);
        String line;
        while ((line = output.readLine()) != null && !line.startsWith(PORT_PREFIX)) {
            writer.write(line);
            writer.newLine();
        }
        if (line == null) {
            writer.close();
            throw new IOException("Worker process did not start, see " + logFile);
        }
        var port = Integer.parseInt(line.substring(PORT_PREFIX.length()));
        Thread.ofPlatform()
                .daemon()
                .start(() -> copy(output, writer));
        return port;
    }

    private static void copy(BufferedReader output, BufferedWriter writer) {
        try (output; writer) {
            String line;
            while ((line = output.readLine()) != null) {
                writer.write(line);
                writer.newLine();
                writer.flush();
            }
        } catch (IOException e) {
            log.debug("Worker output closed: {}", e.getMessage());
        }
    }

}
