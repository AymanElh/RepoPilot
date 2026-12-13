package dev.ayman.repopilot.common;

import com.google.genai.errors.ClientException;
import com.google.genai.errors.ServerException;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.converter.HttpMessageNotReadableException;

import static org.junit.jupiter.api.Assertions.*;

class ApiExceptionHandlerTest {

    private final ApiExceptionHandler handler = new ApiExceptionHandler();

    @Test
    void mapsGeminiServerExceptionTo503WithTimestamp() {
        var response = handler.handleGeminiServerError(new ServerException(503, "UNAVAILABLE", "overloaded"));

        assertEquals(HttpStatus.SERVICE_UNAVAILABLE, response.getStatusCode());
        assertNotNull(response.getBody());
        assertEquals("AI_SERVICE_UNAVAILABLE", response.getBody().error());
        assertNotNull(response.getBody().timestamp());
    }

    @Test
    void mapsGeminiRateLimitTo429() {
        var response = handler.handleGeminiClientError(new ClientException(429, "RESOURCE_EXHAUSTED", "quota"));

        assertEquals(HttpStatus.TOO_MANY_REQUESTS, response.getStatusCode());
        assertNotNull(response.getBody());
        assertEquals("AI_RATE_LIMITED", response.getBody().error());
    }

    @Test
    void tailorsMalformedJsonMessageForGenericVsProviderErrors() {
        var generic = handler.handleHttpMessageNotReadable(
                new HttpMessageNotReadableException("Unexpected character", new RuntimeException("bad json"), null),
                HttpHeaders.EMPTY, HttpStatus.BAD_REQUEST, null);
        var genericBody = (ErrorResponse) generic.getBody();
        assertNotNull(genericBody);
        assertEquals("Request body is missing or invalid JSON.", genericBody.message());

        var provider = handler.handleHttpMessageNotReadable(
                new HttpMessageNotReadableException("Cannot deserialize ChatProvider",
                        new RuntimeException("Cannot deserialize value of type ChatProvider"), null),
                HttpHeaders.EMPTY, HttpStatus.BAD_REQUEST, null);
        var providerBody = (ErrorResponse) provider.getBody();
        assertNotNull(providerBody);
        assertTrue(providerBody.message().contains("GEMINI"));
        assertTrue(providerBody.message().contains("OLLAMA"));
    }
}
