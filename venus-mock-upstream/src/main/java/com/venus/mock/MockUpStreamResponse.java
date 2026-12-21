package com.venus.mock;

public record MockUpStreamResponse(String endpoint, String status) {
    public MockUpStreamResponse {
        if (endpoint == null || endpoint.isBlank()) {
            throw new IllegalArgumentException("endpoint cannot be null or blank");
        }
        if (status == null || status.isBlank()) {
            throw new IllegalArgumentException("status cannot be null or blank");
        }
    }
}
