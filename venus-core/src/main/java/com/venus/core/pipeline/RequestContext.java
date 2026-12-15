package com.venus.core.pipeline;

import java.time.Instant;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

public record RequestContext(UUID requestId,
                             String requestPath,
                             HttpMethod requestMethod,
                             Instant arrivalTime,
                             String clientIpAddress,
                             Map<String, String> headers,
                             String authToken
                             ) {
    public RequestContext {
        if (clientIpAddress == null || clientIpAddress.isBlank()) {
            throw new IllegalArgumentException("clientIpAddress cannot be null or blank");
        }
        if (requestId == null) {
            requestId = UUID.randomUUID();
        }
        if (arrivalTime == null) {
            arrivalTime = Instant.now();
        }
        if (requestPath == null || requestPath.isBlank()) {
            throw new IllegalArgumentException("requestPath cannot be null or blank");
        }
        if (!requestPath.startsWith("/")) {
            throw new IllegalArgumentException("requestPath must start with '/'");
        }
        if  (requestMethod == null) {
            throw new IllegalArgumentException("requestMethod cannot be null");
        }
        if  (headers == null) {
            throw new IllegalArgumentException("headers cannot be null");
        }
        Map<String, String> normalizeMap = new HashMap<>();
        for (Map.Entry<String, String> entry : headers.entrySet()) {
            if (entry.getKey() == null || entry.getKey().isBlank()) {
                throw new IllegalArgumentException("header key cannot be null or blank");
            }
            if (entry.getValue() == null) {
                throw new IllegalArgumentException("header value cannot be null");
            }
            normalizeMap.put(entry.getKey().toLowerCase(Locale.ROOT), entry.getValue());
        }
        headers = Map.copyOf(normalizeMap);
    }
}
