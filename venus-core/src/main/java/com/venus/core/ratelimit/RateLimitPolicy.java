package com.venus.core.ratelimit;

import com.venus.core.fingerprint.FingerprintType;

import java.time.Duration;

public record RateLimitPolicy(String routeId, FingerprintType fingerprintType, long maxRequests, Duration window) {
    public RateLimitPolicy {
        if (routeId == null || routeId.isBlank()) {
            throw new IllegalArgumentException("Route ID cannot be null or blank");
        }
        if (fingerprintType == null) {
            throw new IllegalArgumentException("Fingerprint type cannot be null");
        }
        if (maxRequests <= 0) {
            throw new IllegalArgumentException("Maximum requests must be positive (>0)");
        }
        if (window == null) {
            throw new IllegalArgumentException("Window cannot be null");
        }
        if (window.isNegative() || window.isZero()) {
            throw new IllegalArgumentException("Window must be positive (>0)");
        }
    }
}
