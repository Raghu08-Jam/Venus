package com.venus.gateway.proxy;

public record GatewayErrorResponse(int status, String message, String reason, String requestId) {

    public GatewayErrorResponse {
        if (status < 100 || status > 599) {
            throw new IllegalArgumentException("Status code must be between 100 and 599");
        }
        if (message == null || message.isBlank()) {
            throw new IllegalArgumentException("Message cannot be null or blank");
        }
        if (reason == null || reason.isBlank()) {
            throw new IllegalArgumentException("Reason cannot be null or blank");
        }
        if (requestId == null || requestId.isBlank()) {
            throw new IllegalArgumentException("Request ID cannot be null or blank");
        }
    }
}
