package dev.ayman.repopilot.repository;

import dev.ayman.repopilot.common.exception.RepositoryNotFoundException;
import dev.ayman.repopilot.common.exception.RepositoryNotReadyException;
import dev.ayman.repopilot.github.GithubRepositoryInfo;
import dev.ayman.repopilot.repository.dto.RepositoryResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
public class RepositoryService {

    private static final int MAX_ERROR_MESSAGE_LENGTH = 1000;

    private final IndexedRepositoryRepository repositories;

    public record IndexingStartResult(IndexedRepository repository, boolean needsIndexing) {
    }

    @Transactional(readOnly = true)
    public List<RepositoryResponse> list() {
        return repositories.findAllByOrderByUpdatedAtDesc()
                .stream()
                .map(RepositoryService::toResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public RepositoryResponse get(String owner, String name) {
        return repositories.findByOwnerAndName(owner, name)
                .map(RepositoryService::toResponse)
                .orElseThrow(() -> new RepositoryNotFoundException(owner + "/" + name));
    }

    @Transactional(readOnly = true)
    public IndexedRepository requireReady(String repositoryId) {
        if (repositoryId == null) {
            throw new IllegalArgumentException("repositoryId must look like owner/name");
        }
        String[] parts = repositoryId.split("/");
        if (parts.length != 2 || parts[0].isBlank() || parts[1].isBlank()) {
            throw new IllegalArgumentException("repositoryId must look like owner/name");
        }
        return requireReady(parts[0], parts[1]);
    }

    @Transactional(readOnly = true)
    public IndexedRepository requireReady(String owner, String name) {
        String fullName = owner + "/" + name;
        IndexedRepository repository = repositories.findByOwnerAndName(owner, name)
                .orElseThrow(() -> new RepositoryNotFoundException(fullName));
        if (repository.getStatus() != RepositoryStatus.READY) {
            throw new RepositoryNotReadyException(fullName, repository.getStatus());
        }
        return repository;
    }

    @Transactional
    public IndexingStartResult startIndexing(GithubRepositoryInfo info) {
        IndexedRepository repo = repositories.findByOwnerAndName(info.owner(), info.name())
                .orElseGet(() -> newRepository(info));

        if (repo.getStatus() == RepositoryStatus.INDEXING) {
            throw new IllegalStateException("Repository is already being indexed");
        }

        if (repo.getStatus() == RepositoryStatus.READY && info.commitSha().equals(repo.getIndexedCommitSha())) {
            log.info("{} already indexed at {}, skipping", repo.fullName(), info.commitSha());
            return new IndexingStartResult(repo, false);
        }

        repo.setDefaultBranch(info.defaultBranch());
        repo.setStatus(RepositoryStatus.INDEXING);
        repo.setErrorMessage(null);
        repo = repositories.save(repo);

        return new IndexingStartResult(repo, true);
    }

    @Transactional
    public IndexedRepository markReady(UUID repositoryId, String commitSha, int javaFiles, int chunkCount) {
        IndexedRepository repo = findByIdOrThrow(repositoryId);
        repo.setIndexedCommitSha(commitSha);
        repo.setJavaFiles(javaFiles);
        repo.setChunkCount(chunkCount);
        repo.setStatus(RepositoryStatus.READY);
        repo.setErrorMessage(null);
        return repositories.save(repo);
    }

    @Transactional
    public IndexedRepository markFailed(UUID repositoryId, String message) {
        IndexedRepository repo = findByIdOrThrow(repositoryId);
        repo.setStatus(RepositoryStatus.FAILED);
        repo.setErrorMessage(truncate(message));
        return repositories.save(repo);
    }

    @Transactional(readOnly = true)
    public IndexedRepository findByIdOrThrow(UUID repositoryId) {
        return repositories.findById(repositoryId)
                .orElseThrow(() -> new RepositoryNotFoundException(repositoryId.toString()));
    }

    private IndexedRepository newRepository(GithubRepositoryInfo info) {
        IndexedRepository repo = new IndexedRepository();
        repo.setOwner(info.owner());
        repo.setName(info.name());
        repo.setDefaultBranch(info.defaultBranch());
        repo.setStatus(RepositoryStatus.PENDING);
        return repo;
    }

    private String truncate(String message) {
        if (message == null || message.isBlank()) {
            return "Unknown error";
        }
        return message.length() > MAX_ERROR_MESSAGE_LENGTH
                ? message.substring(0, MAX_ERROR_MESSAGE_LENGTH)
                : message;
    }

    public static RepositoryResponse toResponse(IndexedRepository repo) {
        return new RepositoryResponse(
                repo.getId(),
                repo.getOwner(),
                repo.fullName(),
                repo.getDefaultBranch(),
                repo.getIndexedCommitSha(),
                repo.getStatus(),
                repo.getErrorMessage(),
                repo.getJavaFiles(),
                repo.getChunkCount(),
                repo.getCreatedAt(),
                repo.getUpdatedAt()
        );
    }
}
