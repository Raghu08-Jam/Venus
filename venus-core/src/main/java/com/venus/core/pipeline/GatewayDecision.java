package com.venus.core.pipeline;

import java.time.Duration;
import java.time.Instant;

public sealed interface GatewayDecision permits GatewayDecision.AllowDecision, GatewayDecision.RejectDecision {
    record AllowDecision(Instant resetAt, long limit, long remaining) implements GatewayDecision {
        public AllowDecision {
            if (resetAt == null) {
                throw new IllegalArgumentException("resetAt cannot be null");
            }
            if (limit < 0) {
                throw new IllegalArgumentException("limit cannot be negative");
            }
            if (remaining < 0) {
                throw new IllegalArgumentException("remaining cannot be negative");
            }
        }
    }

    record RejectDecision(RejectReason reason, String message, Duration retryAfter) implements GatewayDecision {
        public RejectDecision {
            if (reason == null) {
                throw new IllegalArgumentException("reason cannot be null");
            }
            if (message == null || message.isBlank()) {
                throw new IllegalArgumentException("message cannot be null or blank");
            }
            if (retryAfter == null) {
                throw new IllegalArgumentException("retryAfter cannot be null");
            }
            if  (retryAfter.isNegative()) {
                throw new IllegalArgumentException("retryAfter cannot be negative");
            }
        }
    }
}
