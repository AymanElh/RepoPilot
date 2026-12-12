package dev.ayman.repopilot.repository;

import dev.ayman.repopilot.common.exception.RepositoryNotFoundException;
import dev.ayman.repopilot.common.exception.RepositoryNotReadyException;
import dev.ayman.repopilot.github.GithubRepositoryInfo;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class RepositoryServiceTest {

    @Mock
    private IndexedRepositoryRepository repositories;

    @InjectMocks
    private RepositoryService service;

    @Test
    void startIndexingThrowsConflictWhenAlreadyIndexing() {
        IndexedRepository repo = repo("owner", "repo", RepositoryStatus.INDEXING, "sha1");
        when(repositories.findByOwnerAndName("owner", "repo")).thenReturn(Optional.of(repo));

        GithubRepositoryInfo info = new GithubRepositoryInfo("owner", "repo", "main", "sha2");
        assertThrows(IllegalStateException.class, () -> service.startIndexing(info));
        verify(repositories, never()).save(any());
    }

    @Test
    void startIndexingSkipsWhenReadyAtSameCommit() {
        IndexedRepository repo = repo("owner", "repo", RepositoryStatus.READY, "sha1");
        when(repositories.findByOwnerAndName("owner", "repo")).thenReturn(Optional.of(repo));

        GithubRepositoryInfo info = new GithubRepositoryInfo("owner", "repo", "main", "sha1");
        var result = service.startIndexing(info);

        assertFalse(result.needsIndexing());
        verify(repositories, never()).save(any());
    }

    @Test
    void requireReadyThrowsNotFoundWhenMissing() {
        when(repositories.findByOwnerAndName("owner", "missing")).thenReturn(Optional.empty());
        assertThrows(RepositoryNotFoundException.class, () -> service.requireReady("owner", "missing"));
    }

    @Test
    void requireReadyThrowsNotReadyWhenIndexing() {
        IndexedRepository repo = repo("owner", "repo", RepositoryStatus.INDEXING, null);
        when(repositories.findByOwnerAndName("owner", "repo")).thenReturn(Optional.of(repo));
        assertThrows(RepositoryNotReadyException.class, () -> service.requireReady("owner", "repo"));
    }

    private static IndexedRepository repo(String owner, String name, RepositoryStatus status, String sha) {
        IndexedRepository repo = new IndexedRepository();
        repo.setOwner(owner);
        repo.setName(name);
        repo.setStatus(status);
        repo.setIndexedCommitSha(sha);
        return repo;
    }
}
