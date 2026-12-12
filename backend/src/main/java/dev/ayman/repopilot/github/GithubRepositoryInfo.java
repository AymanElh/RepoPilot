package dev.ayman.repopilot.github;

public record GithubRepositoryInfo(
        String owner,
        String name,
        String defaultBranch,
        String commitSha
) {
}
