package dev.ayman.repopilot.repository.dto;

import dev.ayman.repopilot.repository.RepositoryStatus;

import java.time.Instant;
import java.util.UUID;

public record RepositoryResponse(
        UUID id,
        String owner,
        String fullName,
        String defaultBranch,
        String indexedCommitSha,
        RepositoryStatus status,
        String errorMessage,
        int javaFiles,
        int chunkCount,
        Instant createdAt,
        Instant updatedAt
) {
}
