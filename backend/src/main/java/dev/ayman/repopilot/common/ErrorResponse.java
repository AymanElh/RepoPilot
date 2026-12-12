package dev.ayman.repopilot.common;

import com.fasterxml.jackson.annotation.JsonInclude;

import java.time.Instant;
import java.util.Map;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record ErrorResponse(
        String error,
        String message,
        String timestamp,
        Map<String, String> fields
) {
    public static ErrorResponse of(String error, String message) {
        return new ErrorResponse(error, message, Instant.now().toString(), null);
    }

    public static ErrorResponse withFields(String error, String message, Map<String, String> fields) {
        return new ErrorResponse(error, message, Instant.now().toString(), fields);
    }
}
