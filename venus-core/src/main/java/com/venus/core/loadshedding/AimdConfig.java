package com.venus.core.loadshedding;

import com.venus.core.routing.PriorityTier;

import java.time.Duration;
import java.util.Map;

public record AimdConfig(int initialLimit,
                         int minLimit,
                         int maxLimit,
                         double backoffFactor,
                         Duration latencyThreshold,
                         Duration retryAfter,
                         Map<PriorityTier, Double> waterMarks) {

    public AimdConfig {
        if (initialLimit > maxLimit || initialLimit < minLimit) {
            throw new IllegalArgumentException("Initial limit must be between min and max limits");
        }
        if (minLimit < 1) {
            throw new IllegalArgumentException("Min limit must be at least 1");
        }
        if (minLimit > maxLimit) {
            throw new IllegalArgumentException("Min limit must be lessthan than max limit");
        }
        if (maxLimit < 1) {
            throw new IllegalArgumentException("Max limit must be at least 1");
        }
        if (maxLimit < minLimit) {
            throw new IllegalArgumentException("Max limit must be greater than min limit");
        }
        if (!(backoffFactor > 0.0 && backoffFactor < 1.0)) {
            throw new IllegalArgumentException("Backoff factor must be strictly between 0 and 1");
        }
        if (latencyThreshold == null) {
            throw new IllegalArgumentException("Latency threshold must not be null");
        }
        if (latencyThreshold.isNegative() || latencyThreshold.isZero()) {
            throw new IllegalArgumentException("Latency threshold must be positive");
        }
        if (retryAfter == null) {
            throw new IllegalArgumentException("Retry after must not be null");
        }
        if (retryAfter.isNegative() || retryAfter.isZero()) {
            throw new IllegalArgumentException("Retry after must be positive");
        }
        if (waterMarks == null) {
            throw new IllegalArgumentException("Water marks must not be null");
        }
        //parking the critical > high > standard > low checks for later. those are way complex for my brain to handle right now
        for (PriorityTier tier : PriorityTier.values()) {
            if (!waterMarks.containsKey(tier)) {
                throw new IllegalArgumentException("Water marks must contain all priority tiers");
            }
            if (waterMarks.get(tier) == null) {
                throw new IllegalArgumentException("Water mark for " + tier + " must not be null");
            }
            double waterMark = waterMarks.get(tier);
            if (!(waterMark > 0.0 && waterMark <= 1.0)) {
                throw new IllegalArgumentException("Water mark for " + tier + " must be between 0 and 1");
            }
        }
        waterMarks = Map.copyOf(waterMarks);
    }
    public AimdConfig (int initialLimit,
                       int minLimit,
                       int maxLimit,
                       double backoffFactor,
                       Duration latencyThreshold,
                       Duration retryAfter) {
        this(
                initialLimit,
                minLimit,
                maxLimit,
                backoffFactor,
                latencyThreshold,
                retryAfter,
                Map.of(
                        PriorityTier.CRITICAL, 1.00,
                        PriorityTier.HIGH, 0.90,
                        PriorityTier.STANDARD, 0.80,
                        PriorityTier.LOW, 0.60
                )
        );
    }
}
