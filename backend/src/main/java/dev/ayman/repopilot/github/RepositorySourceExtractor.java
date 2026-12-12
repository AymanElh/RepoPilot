package dev.ayman.repopilot.github;

import org.springframework.stereotype.Component;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.List;
import java.util.Set;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

@Component
public class RepositorySourceExtractor {

    private static final int MAX_FILES = 10_000;
    private static final long MAX_EXTRACTED_BYTES = 100L * 1024 * 1024;
    private static final Set<String> EXCLUDED_DIRECTORIES = Set.of("target", "build", ".git");

    public Path extract(Path zipFile) throws IOException {
        Path destination = Files.createTempDirectory("repopilot-src-");

        int fileCount = 0;
        long totalBytes = 0;

        try (ZipInputStream zip = new ZipInputStream(Files.newInputStream(zipFile))) {
            ZipEntry entry;

            while ((entry = zip.getNextEntry()) != null) {
                Path target = destination
                        .resolve(entry.getName())
                        .normalize();

                if (!target.startsWith(destination)) {
                    throw new IOException("Unsafe zip entry: " + entry.getName());
                }

                if (entry.isDirectory()) {
                    Files.createDirectories(target);
                } else {
                    if (++fileCount > MAX_FILES) {
                        throw new IOException("Too many files in archive (limit " + MAX_FILES + ")");
                    }

                    Files.createDirectories(target.getParent());

                    try (var output = Files.newOutputStream(target)) {
                        byte[] buffer = new byte[8192];

                        int n;
                        while ((n = zip.read(buffer)) != -1) {
                            totalBytes += n;

                            if (totalBytes > MAX_EXTRACTED_BYTES) {
                                throw new IOException("Extracted archive exceeds 100 MB limit");
                            }

                            output.write(buffer, 0, n);
                        }
                    }
                }
                zip.closeEntry();
            }
            return destination;
        } catch (IOException e) {
            deleteDirectory(destination);
            throw e;
        }
    }

    public List<Path> findJavaFiles(Path directory) throws IOException {
        try (var paths = Files.walk(directory)) {
            return paths
                    .filter(Files::isRegularFile)
                    .filter(path -> path.getFileName().toString().endsWith(".java"))
                    .filter(path -> !isInExcludedDirectory(directory, path))
                    .sorted()
                    .toList();
        }
    }

    private boolean isInExcludedDirectory(Path root, Path file) {
        Path relative = root.relativize(file);
        Path parent = relative.getParent();
        if (parent == null) {
            return false;
        }
        for (Path segment : parent) {
            if (EXCLUDED_DIRECTORIES.contains(segment.toString())) {
                return true;
            }
        }
        return false;
    }

    public void deleteDirectory(Path directory) throws IOException {
        if (!Files.exists(directory)) {
            return;
        }

        try (var paths = Files.walk(directory)) {
            for (Path path : paths
                    .sorted(Comparator.reverseOrder())
                    .toList()) {
                Files.deleteIfExists(path);
            }
        }
    }
}
