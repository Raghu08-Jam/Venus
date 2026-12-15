package com.venus.core.ratelimit;

import com.venus.core.fingerprint.ClientFingerprint;

import java.time.Instant;

public interface RateLimiter {
    RateLimitResult evaluate(ClientFingerprint clientFingerprint, RateLimitPolicy policy, Instant now);
}
