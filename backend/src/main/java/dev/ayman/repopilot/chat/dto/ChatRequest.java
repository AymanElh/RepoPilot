package dev.ayman.repopilot.chat.dto;

import dev.ayman.repopilot.ai.ChatProvider;
import jakarta.validation.constraints.NotBlank;

public record ChatRequest (
        @NotBlank String question,
        ChatProvider provider
) {
}
