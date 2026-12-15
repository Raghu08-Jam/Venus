package com.venus.core.ratelimit;

import java.time.Duration;
import java.time.Instant;

public sealed interface RateLimitResult permits RateLimitResult.Allowed, RateLimitResult.Rejected {

    record Allowed(Instant resetAt, long limit, long remaining) implements RateLimitResult {
        public Allowed {
            if (resetAt == null) {
                throw new IllegalArgumentException("resetAt cannot be null");
            }
            if (limit <= 0) {
                throw new IllegalArgumentException("limit cannot be negative or zero, Limit must be positive");
            }
            if (remaining < 0) {
                throw new IllegalArgumentException("remaining cannot be negative");
            }
            if (limit < remaining) {
                throw new IllegalArgumentException("Limit cannot be less than remaining requests");
            }
        }
    }

    record Rejected(long limit, Instant resetAt, Duration retryAfter) implements RateLimitResult {
        public Rejected {
            if (limit <= 0) {
                throw new IllegalArgumentException("limit cannot be negative or zero, Limit must be positive");
            }
            if (resetAt == null) {
                throw new IllegalArgumentException("resetAt cannot be null");
            }
            if (retryAfter == null) {
                throw new IllegalArgumentException("retryAfter cannot be null");
            }
            if (retryAfter.isNegative() || retryAfter.isZero()) {
                throw new IllegalArgumentException("retryAfter must be positive (>0)");
            }
        }
    }



}
