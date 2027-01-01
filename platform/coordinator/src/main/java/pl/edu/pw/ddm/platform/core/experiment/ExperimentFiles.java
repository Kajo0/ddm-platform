package pl.edu.pw.ddm.platform.core.experiment;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;

import com.google.common.hash.Hashing;
import com.google.common.io.MoreFiles;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

/**
 * Copies of uploaded files, one for every content, that stay when the coordinator stops
 */
@Service
class ExperimentFiles {

    private final Path directory;

    ExperimentFiles(@Value("${paths.experiments}") String directory) {
        this.directory = Path.of(directory, "files");
    }

    String keep(File file) throws IOException {
        String sha256 = sha256(file);
        Path target = directory.resolve(sha256);
        if (!Files.exists(target)) {
            Files.createDirectories(directory);
            Path temporary = directory.resolve(sha256 + ".tmp");
            Files.copy(file.toPath(), temporary, StandardCopyOption.REPLACE_EXISTING);
            Files.move(temporary, target, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
        }
        return sha256;
    }

    File get(String sha256) {
        return directory.resolve(sha256)
                .toFile();
    }

    void remove(String sha256) throws IOException {
        Files.deleteIfExists(directory.resolve(sha256));
    }

    static String sha256(File file) throws IOException {
        return MoreFiles.asByteSource(file.toPath())
                .hash(Hashing.sha256())
                .toString();
    }

}
