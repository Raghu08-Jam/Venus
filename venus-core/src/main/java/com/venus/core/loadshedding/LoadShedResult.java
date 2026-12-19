package com.venus.core.loadshedding;

import java.time.Duration;

public sealed interface LoadShedResult permits LoadShedResult.Admitted, LoadShedResult.Shed {

    record Admitted(int inFlight, int limit, LoadShedPermit permit) implements LoadShedResult {
        public Admitted {
            if (permit == null) {
                throw new IllegalArgumentException("Permit must not be null");
            }
            if (inFlight <= 0) {
                throw new IllegalArgumentException("In-flight requests must be positive");
            }
            if (limit < 1) {
                throw new IllegalArgumentException("Limit must be at least 1");
            }
            if (inFlight > limit) {
                throw new IllegalArgumentException("In-flight requests must not exceed the limit");
            }
        }
    }

    record Shed(int inFlight, int limit, Duration retryAfter) implements LoadShedResult {
        public Shed {
            if  (inFlight < 0) {
                throw new IllegalArgumentException("In-flight requests must not be negative");
            }
            if (limit < 1) {
                throw new IllegalArgumentException("Limit must be at least 1");
            }
            if (retryAfter == null) {
                throw new IllegalArgumentException("Retry after must not be null");
            }
            if (retryAfter.isNegative() || retryAfter.isZero()) {
                throw new IllegalArgumentException("Retry after must be positive");
            }
        }
    }
}
