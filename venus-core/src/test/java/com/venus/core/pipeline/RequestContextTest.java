package com.venus.core.pipeline;

import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class RequestContextTest {

    @Test
    void shouldGenerateDefaultsWhenIdAndArrivalTimeAreNull() {
        RequestContext request = new RequestContext(
                null,
                "/test",
                HttpMethod.GET,
                null,
                "127.0.0.1",
                Map.of("User-Agent", "Chrome"),
                "auth-token"
        );
        assertNotNull(request.requestId());
        assertNotNull(request.arrivalTime());
    }

    @Test
    void normalizeHeadersToLowercaseAndStayImmutable() {
        Map<String, String> originalHeaders = new HashMap<>();
        originalHeaders.put("User-Agent", "Chrome");
        RequestContext request = new RequestContext(
                UUID.randomUUID(),
                "/test",
                HttpMethod.GET,
                Instant.now(),
                "127.0.0.1",
                originalHeaders,
                "auth-token"
        );
        originalHeaders.put("X-Hack", "true");
        assertNotNull(request.headers());
        assertTrue(request.headers().containsKey("user-agent"));
        assertEquals("Chrome", request.headers().get("user-agent"));
        assertFalse(request.headers().containsKey("x-hack"));
        assertThrows(UnsupportedOperationException.class, () -> request.headers().put("X-Hack", "true"));
    }

    @Test
    void shouldThrowExceptionWhenRequestPathIsBlank() {
        assertThrows(IllegalArgumentException.class, () -> new RequestContext(
                UUID.randomUUID(),
                "   ",
                HttpMethod.GET,
                Instant.now(),
                "127.0.0.1",
                Map.of("User-Agent", "Chrome"),
                "auth-token"
        ));
    }
}
