package com.venus.infra.ratelimit;

import com.venus.core.fingerprint.ClientFingerprint;
import com.venus.core.ratelimit.RateLimitPolicy;
import com.venus.core.ratelimit.RateLimitResult;
import com.venus.core.ratelimit.RateLimiter;
import io.lettuce.core.RedisNoScriptException;
import io.lettuce.core.ScriptOutputType;
import io.lettuce.core.api.async.RedisScriptingAsyncCommands;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Duration;
import java.time.Instant;
import java.util.HexFormat;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.CompletionStage;

public class RedisRateLimiter implements RateLimiter {

    private final RedisScriptingAsyncCommands<String, String> commands;

    private final String script;
    private final String scriptSha;

    private static final HexFormat HEX = HexFormat.of();

    public RedisRateLimiter(RedisScriptingAsyncCommands<String, String> commands) {
        if (commands == null) {
            throw new IllegalArgumentException("RedisScriptingAsyncCommands cannot be null");
        }
        this.commands = commands;

        try (InputStream inputStream = RedisRateLimiter.class.getClassLoader().getResourceAsStream("scripts/sliding_window.lua")) {
            if (inputStream == null) {
                throw new IllegalStateException("Could not find sliding_window.lua script in resources");
            }
            this.script = new String(inputStream.readAllBytes(), StandardCharsets.UTF_8);
            byte[] hash = MessageDigest.getInstance("SHA-1").digest(script.getBytes(StandardCharsets.UTF_8));
            this.scriptSha = HEX.formatHex(hash);
        }
        catch (IOException e) {
            throw new IllegalStateException("Could not read sliding_window.lua script in resources", e);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-1 algorithm not available", e);
        }

    }

    @Override
    public CompletionStage<RateLimitResult> evaluate(ClientFingerprint clientFingerprint, RateLimitPolicy policy, Instant now) {
        if (clientFingerprint == null) {
            throw new IllegalArgumentException("ClientFingerprint cannot be null");
        }
        if (policy == null) {
            throw new IllegalArgumentException("RateLimitPolicy cannot be null");
        }
        if (now == null) {
            throw new IllegalArgumentException("Instant now cannot be null");
        }

        long windowMs = policy.window().toMillis();
        if (windowMs < 1) {
            throw new IllegalArgumentException("RateLimitPolicy window must be greater than 0");
        }

        long nowMs = now.toEpochMilli();
        long currentWindow = Math.floorDiv(nowMs, windowMs);
        long previousWindow = currentWindow - 1;
        long elapsedMs = nowMs - (currentWindow * windowMs);
        Instant resetAt = Instant.ofEpochMilli((currentWindow + 1) * windowMs);

        String prefix = "venus:rl:{" + policy.routeId() + ":" + clientFingerprint.hash() + "}:";

        String[] keys = {prefix + currentWindow, prefix + previousWindow};
        String[] args = {String.valueOf(policy.maxRequests()), String.valueOf(windowMs), String.valueOf(elapsedMs)};

        return commands
                .<List<Object>>evalsha(scriptSha, ScriptOutputType.MULTI, keys, args)
                .exceptionallyCompose(throwable -> {
                    Throwable cause = (throwable instanceof CompletionException && throwable.getCause() != null) ? throwable.getCause() : throwable;
                    if (cause instanceof RedisNoScriptException) {
                        return commands.<List<Object>>eval(script, ScriptOutputType.MULTI, keys, args);
                    }
                    return CompletableFuture.failedStage(throwable);
                })
                .thenApply(result -> {
                    if (result == null || result.size() != 2) {
                        throw new IllegalStateException("Unexpected result from Redis script: " + result);
                    }
                    if (!(result.get(0) instanceof Long) || !(result.get(1) instanceof Long)) {
                        throw new IllegalStateException("Unexpected result types from Redis script: " + result);
                    }
                    long allowed = (long) result.get(0);
                    if (allowed == 1L) {
                        long remaining = (long) result.get(1);
                        return new RateLimitResult.Allowed(resetAt, policy.maxRequests(), remaining);
                    }
                    else if (allowed == 0L) {
                        Duration retryAfter = Duration.ofMillis((long) result.get(1));
                        return new RateLimitResult.Rejected(policy.maxRequests(), resetAt, retryAfter);
                    }
                    else {
                        throw new IllegalStateException("Unexpected result types from Redis script: " + result);
                    }
                });
    }
}
