package dev.ayman.repopilot.chat.dto;

public record SourceReference(
        String filePath,
        int startLine,
        int endLine,
        String githubUrl
) {
}
