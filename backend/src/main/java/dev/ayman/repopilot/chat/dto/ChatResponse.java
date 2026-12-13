package dev.ayman.repopilot.chat.dto;

import java.util.List;

public record ChatResponse(
        String answer,
        List<SourceReference> sources
) {
}
