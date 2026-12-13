package dev.ayman.repopilot.common.exception;

public class RepositoryNotFoundException extends RuntimeException {
    public RepositoryNotFoundException(String fullName) {
        super("Repository not indexed: " + fullName);
    }
}
