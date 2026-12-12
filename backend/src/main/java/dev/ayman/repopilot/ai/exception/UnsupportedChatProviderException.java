package dev.ayman.repopilot.ai.exception;

import dev.ayman.repopilot.ai.ChatProvider;

public class UnsupportedChatProviderException extends RuntimeException {
    public UnsupportedChatProviderException(ChatProvider provider) {
        super("Unsupported chat Provider: " + provider);
    }
}
