package dev.ayman.repopilot.github;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

import static org.junit.jupiter.api.Assertions.*;

class RepositorySourceExtractorTest {

    @TempDir
    Path temp;

    private final RepositorySourceExtractor extractor = new RepositorySourceExtractor();

    @Test
    void rejectsZipSlipPathTraversal() throws Exception {
        Path archive = temp.resolve("malicious.zip");
        try (var zip = new ZipOutputStream(Files.newOutputStream(archive))) {
            zip.putNextEntry(new ZipEntry("../evil.java"));
            zip.write("class Evil {}".getBytes(StandardCharsets.UTF_8));
            zip.closeEntry();
        }

        IOException ex = assertThrows(IOException.class, () -> extractor.extract(archive));
        assertTrue(ex.getMessage().contains("Unsafe zip entry"));
    }

    @Test
    void excludesTargetBuildAndGitDirectories() throws Exception {
        Path root = temp.resolve("repo-root");
        Path mainJava = root.resolve("repo/src/main/java/App.java");
        Path targetJava = root.resolve("repo/target/generated/Gen.java");
        Path buildJava = root.resolve("repo/build/classes/Build.java");
        Path gitJava = root.resolve("repo/.git/hooks/Hook.java");

        for (Path file : List.of(mainJava, targetJava, buildJava, gitJava)) {
            Files.createDirectories(file.getParent());
            Files.writeString(file, "class X {}");
        }

        List<Path> found = extractor.findJavaFiles(root);
        assertEquals(List.of(mainJava), found);
    }
}
