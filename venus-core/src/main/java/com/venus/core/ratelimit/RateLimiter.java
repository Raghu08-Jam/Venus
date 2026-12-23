package com.venus.core.ratelimit;

import com.venus.core.fingerprint.ClientFingerprint;

import java.time.Instant;
import java.util.concurrent.CompletionStage;

public interface RateLimiter {
    CompletionStage<RateLimitResult> evaluate(ClientFingerprint clientFingerprint, RateLimitPolicy policy, Instant now);
}
