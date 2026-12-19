package com.venus.core.pipeline;

public enum RejectReason {

    RATE_LIMIT_EXCEEDED(429),
    LOAD_SHED(503),
    ROUTE_NOT_FOUND(404);

    private final int statusCode;

    RejectReason(int statusCode) {
        this.statusCode = statusCode;
    }

    public int statusCode() {
        return statusCode;
    }

}
