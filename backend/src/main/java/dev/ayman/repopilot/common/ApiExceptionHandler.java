package dev.ayman.repopilot.common;

import com.google.genai.errors.ClientException;
import com.google.genai.errors.ServerException;
import dev.ayman.repopilot.ai.ChatProvider;
import dev.ayman.repopilot.ai.exception.ChatProviderUnavailableException;
import dev.ayman.repopilot.ai.exception.UnsupportedChatProviderException;
import dev.ayman.repopilot.common.exception.RepositoryNotFoundException;
import dev.ayman.repopilot.common.exception.RepositoryNotReadyException;
import jakarta.validation.ConstraintViolationException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.task.TaskRejectedException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClientResponseException;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.stream.Collectors;

@Slf4j
@RestControllerAdvice
public class ApiExceptionHandler extends ResponseEntityExceptionHandler {

    @Override
    protected ResponseEntity<Object> handleMethodArgumentNotValid(
            MethodArgumentNotValidException ex, HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        Map<String, String> fields = new LinkedHashMap<>();
        ex.getBindingResult().getFieldErrors()
                .forEach(error -> fields.putIfAbsent(error.getField(), String.valueOf(error.getDefaultMessage())));
        return ResponseEntity.badRequest()
                .body(ErrorResponse.withFields("VALIDATION_FAILED", "Request validation failed", fields));
    }

    @ExceptionHandler(ConstraintViolationException.class)
    public ResponseEntity<ErrorResponse> handleConstraintViolation(ConstraintViolationException ex) {
        Map<String, String> fields = new LinkedHashMap<>();
        ex.getConstraintViolations().forEach(violation -> {
            String path = violation.getPropertyPath().toString();
            String field = path.contains(".") ? path.substring(path.lastIndexOf('.') + 1) : path;
            fields.putIfAbsent(field, violation.getMessage());
        });
        return ResponseEntity.badRequest()
                .body(ErrorResponse.withFields("VALIDATION_FAILED", "Request validation failed", fields));
    }

    @Override
    protected ResponseEntity<Object> handleHttpMessageNotReadable(
            HttpMessageNotReadableException ex, HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        String message = isInvalidProviderError(ex)
                ? "Invalid chat provider. Must be one of: " + allowedProviders() + "."
                : "Request body is missing or invalid JSON.";
        return ResponseEntity.badRequest().body(ErrorResponse.of("MALFORMED_REQUEST", message));
    }

    @ExceptionHandler(UnsupportedChatProviderException.class)
    public ResponseEntity<ErrorResponse> handleUnsupportedProvider(UnsupportedChatProviderException ex) {
        return respond(HttpStatus.BAD_REQUEST, "UNSUPPORTED_PROVIDER", ex.getMessage());
    }

    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<ErrorResponse> handleBadRequest(IllegalArgumentException ex) {
        return respond(HttpStatus.BAD_REQUEST, "BAD_REQUEST", ex.getMessage());
    }

    @ExceptionHandler(IllegalStateException.class)
    public ResponseEntity<ErrorResponse> handleConflict(IllegalStateException ex) {
        return respond(HttpStatus.CONFLICT, "CONFLICT", ex.getMessage());
    }

    @ExceptionHandler(DataIntegrityViolationException.class)
    public ResponseEntity<ErrorResponse> handleDataIntegrityViolation(DataIntegrityViolationException ex) {
        log.warn("Data integrity conflict", ex);
        return respond(HttpStatus.CONFLICT, "CONFLICT",
                "A concurrent update conflicted with this request. Please retry.");
    }

    @ExceptionHandler(RestClientResponseException.class)
    public ResponseEntity<ErrorResponse> handleGithub(RestClientResponseException ex) {
        int status = ex.getStatusCode().value();
        if (status == 404) {
            return respond(HttpStatus.NOT_FOUND, "GITHUB_NOT_FOUND",
                    "Repository not found on GitHub (or it is private).");
        }
        if (status == 403 || status == 429) {
            return respond(HttpStatus.TOO_MANY_REQUESTS, "GITHUB_RATE_LIMITED",
                    "GitHub rate limit reached. Please retry later.");
        }
        return respond(HttpStatus.BAD_GATEWAY, "GITHUB_ERROR", "GitHub returned an error (" + status + ").");
    }

    @ExceptionHandler(RepositoryNotFoundException.class)
    public ResponseEntity<ErrorResponse> handleRepositoryNotFound(RepositoryNotFoundException ex) {
        return respond(HttpStatus.NOT_FOUND, "REPOSITORY_NOT_FOUND", ex.getMessage());
    }

    @ExceptionHandler(TaskRejectedException.class)
    public ResponseEntity<ErrorResponse> handleQueueFull(TaskRejectedException ex) {
        return respond(HttpStatus.SERVICE_UNAVAILABLE, "INDEXING_QUEUE_FULL",
                "Too many repositories are being indexed. Please retry later.");
    }

    @ExceptionHandler(RepositoryNotReadyException.class)
    public ResponseEntity<ErrorResponse> handleNotReady(RepositoryNotReadyException ex) {
        return respond(HttpStatus.CONFLICT, "REPOSITORY_NOT_READY", ex.getMessage());
    }

    @ExceptionHandler(ChatProviderUnavailableException.class)
    public ResponseEntity<ErrorResponse> handleProviderUnavailable(ChatProviderUnavailableException ex) {
        log.warn("Chat provider unavailable: {}", ex.getMessage());
        return respond(HttpStatus.SERVICE_UNAVAILABLE, "PROVIDER_UNAVAILABLE", ex.getMessage());
    }

    @ExceptionHandler(ServerException.class)
    public ResponseEntity<ErrorResponse> handleGeminiServerError(ServerException ex) {
        log.warn("Gemini server error ({}): {}", ex.code(), ex.getMessage());
        return respond(HttpStatus.SERVICE_UNAVAILABLE, "AI_SERVICE_UNAVAILABLE",
                "Gemini is temporarily unavailable. Please retry later.");
    }

    @ExceptionHandler(ClientException.class)
    public ResponseEntity<ErrorResponse> handleGeminiClientError(ClientException ex) {
        log.warn("Gemini client error ({}): {}", ex.code(), ex.getMessage());
        if (ex.code() == 429) {
            return respond(HttpStatus.TOO_MANY_REQUESTS, "AI_RATE_LIMITED",
                    "Gemini rate limit or quota exceeded. Please retry later.");
        }
        return respond(HttpStatus.BAD_GATEWAY, "AI_SERVICE_ERROR",
                "Gemini rejected the request. Check the configured API key and model.");
    }

    @ExceptionHandler(ResourceAccessException.class)
    public ResponseEntity<ErrorResponse> handleUnreachable(ResourceAccessException ex) {
        log.warn("Remote service unreachable", ex);
        return respond(HttpStatus.SERVICE_UNAVAILABLE, "SERVICE_UNREACHABLE",
                "A remote service could not be reached. Please retry later.");
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ErrorResponse> handleUnexpected(Exception ex) {
        log.error("Unexpected error", ex);
        return respond(HttpStatus.INTERNAL_SERVER_ERROR, "INTERNAL_ERROR", "Something went wrong on our side.");
    }

    private ResponseEntity<ErrorResponse> respond(HttpStatus status, String code, String message) {
        return ResponseEntity.status(status).body(ErrorResponse.of(code, message));
    }

    private boolean isInvalidProviderError(HttpMessageNotReadableException ex) {
        for (Throwable cause = ex.getCause(); cause != null; cause = cause.getCause()) {
            if (cause.getMessage() != null && cause.getMessage().contains(ChatProvider.class.getSimpleName())) {
                return true;
            }
        }
        return false;
    }

    private String allowedProviders() {
        return Arrays.stream(ChatProvider.values())
                .map(Enum::name)
                .collect(Collectors.joining(", "));
    }
}
