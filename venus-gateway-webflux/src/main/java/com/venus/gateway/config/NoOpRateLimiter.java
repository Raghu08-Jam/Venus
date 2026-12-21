package com.venus.gateway.config;

import com.venus.core.fingerprint.ClientFingerprint;
import com.venus.core.ratelimit.RateLimitPolicy;
import com.venus.core.ratelimit.RateLimitResult;
import com.venus.core.ratelimit.RateLimiter;

import java.time.Instant;

public class NoOpRateLimiter implements RateLimiter {
    @Override
    public RateLimitResult evaluate(ClientFingerprint clientFingerprint, RateLimitPolicy policy, Instant now) {
        return new RateLimitResult.Allowed(
                now.plus(policy.window()),
                policy.maxRequests(),
                policy.maxRequests()
        );
    }
}
