package com.venus.gateway.config;

import com.venus.core.fingerprint.ClientFingerprint;
import com.venus.core.ratelimit.RateLimitPolicy;
import com.venus.core.ratelimit.RateLimitResult;
import com.venus.core.ratelimit.RateLimiter;

import java.time.Instant;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionStage;

public class NoOpRateLimiter implements RateLimiter {
    @Override
    public CompletionStage<RateLimitResult> evaluate(ClientFingerprint clientFingerprint, RateLimitPolicy policy, Instant now) {
        return CompletableFuture.completedFuture(new RateLimitResult.Allowed(
                now.plus(policy.window()),
                policy.maxRequests(),
                policy.maxRequests()
        ));
    }
}
