package dev.ayman.repopilot.ai.dto;

import dev.ayman.repopilot.ai.ChatProvider;

import java.util.List;

public record ProvidersResponse (
        ChatProvider defaultProvider,
        List<ChatProvider> providers
) {
}
