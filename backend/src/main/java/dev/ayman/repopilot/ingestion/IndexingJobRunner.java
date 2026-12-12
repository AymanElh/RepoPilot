package dev.ayman.repopilot.ingestion;

import dev.ayman.repopilot.config.AsyncIndexingConfig;
import dev.ayman.repopilot.github.GithubRepositoryInfo;
import dev.ayman.repopilot.repository.IndexedRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;

import java.util.UUID;

@Slf4j
@Component
@RequiredArgsConstructor
public class IndexingJobRunner {

    private final RepositoryIngestionService ingestionService;

    @Async(AsyncIndexingConfig.INDEXING_EXECUTOR)
    public void run(UUID repositoryId, GithubRepositoryInfo info) {
        String fullName = info.owner() + "/" + info.name();
        log.info("Background indexing started for {} at {}", fullName, info.commitSha());

        IndexedRepository result = ingestionService.execute(repositoryId, info);

        log.info("Background indexing of {} finished {}", result.fullName(), result.getStatus());
    }
}
