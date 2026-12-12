package dev.ayman.repopilot.search.dto;

public record CodeSearchResult(
        String filePath,
        int startLine,
        int endLine,
        String content,
        Double score,
        String githubUrl
) {
}
