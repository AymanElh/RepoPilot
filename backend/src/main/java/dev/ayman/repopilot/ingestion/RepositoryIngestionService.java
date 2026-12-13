package dev.ayman.repopilot.ingestion;

import dev.ayman.repopilot.github.GithubArchiveClient;
import dev.ayman.repopilot.github.GithubRepositoryClient;
import dev.ayman.repopilot.github.GithubRepositoryInfo;
import dev.ayman.repopilot.github.GithubUrlValidator;
import dev.ayman.repopilot.github.RepositorySourceExtractor;
import dev.ayman.repopilot.repository.IndexedRepository;
import dev.ayman.repopilot.repository.RepositoryService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.ai.vectorstore.filter.FilterExpressionBuilder;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
public class RepositoryIngestionService {

    private final GithubUrlValidator urlValidator;
    private final GithubRepositoryClient repositoryClient;
    private final GithubArchiveClient githubArchiveClient;
    private final RepositorySourceExtractor extractor;
    private final JavaCodeChunker javaCodeChunker;
    private final RepositoryIndexingService indexingService;
    private final RepositoryService repositoryService;
    private final VectorStore vectorStore;

    public record PrepareIndexing(
            IndexedRepository repository,
            GithubRepositoryInfo info,
            boolean needsIndexing
    ) {
    }

    public IndexedRepository ingest(String url) {
        PrepareIndexing prepared = prepare(url);
        return prepared.needsIndexing()
                ? execute(prepared.repository().getId(), prepared.info())
                : prepared.repository();
    }

    public PrepareIndexing prepare(String url) {
        if (!urlValidator.isValid(url)) {
            throw new IllegalArgumentException("Invalid GitHub URL");
        }

        GithubRepositoryInfo info = repositoryClient.fetchRepo(url);
        RepositoryService.IndexingStartResult startResult = repositoryService.startIndexing(info);
        return new PrepareIndexing(startResult.repository(), info, startResult.needsIndexing());
    }

    public IndexedRepository execute(UUID repositoryId, GithubRepositoryInfo info) {
        String fullName = info.owner() + "/" + info.name();
        try {
            return runIndexing(repositoryId, fullName, info);
        } catch (Exception e) {
            log.error("Indexing {} failed", fullName, e);
            return markFailed(repositoryId, e.getMessage());
        }
    }

    public IndexedRepository markFailed(UUID repositoryId, String message) {
        return repositoryService.markFailed(repositoryId, message);
    }

    private IndexedRepository runIndexing(
            UUID repositoryId,
            String fullName,
            GithubRepositoryInfo info
    ) throws IOException {
        Path zipFile = githubArchiveClient.download(info.owner(), info.name(), info.commitSha());
        Path directory = null;

        try {
            directory = extractor.extract(zipFile);

            List<Path> javaFiles = extractor.findJavaFiles(directory);
            if (javaFiles.isEmpty()) {
                throw new IllegalStateException("No Java source files found in repository");
            }

            List<CodeChunk> chunks = new ArrayList<>();
            for (Path file : javaFiles) {
                chunks.addAll(javaCodeChunker.chunk(directory, file));
            }

            // Add the new chunks first...
            int indexed = indexingService.index(fullName, info.commitSha(), chunks);

            // ...and only now that they exist, remove the chunks of older commits
            deleteOutdatedChunks(fullName, info.commitSha());

            return repositoryService.markReady(repositoryId, info.commitSha(), javaFiles.size(), indexed);
        } finally {
            cleanup(zipFile, directory);
        }
    }

    private void deleteOutdatedChunks(String repositoryId, String currentSha) {
        var b = new FilterExpressionBuilder();
        vectorStore.delete(
                b.and(
                        b.eq("repositoryId", repositoryId),
                        b.ne("commitSha", currentSha)
                ).build()
        );
    }

    private void cleanup(Path zipFile, Path directory) {
        try {
            if (directory != null) {
                extractor.deleteDirectory(directory);
            }
        } catch (IOException e) {
            log.warn("Could not delete {}", directory, e);
        } finally {
            try {
                Files.deleteIfExists(zipFile);
            } catch (IOException e) {
                log.warn("Could not delete {}", zipFile, e);
            }
        }
    }
}
