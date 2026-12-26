package com.venus.infra.ratelimit;

import com.venus.core.fingerprint.ClientFingerprint;
import com.venus.core.fingerprint.FingerprintType;
import com.venus.core.ratelimit.RateLimitPolicy;
import com.venus.core.ratelimit.RateLimitResult;
import io.lettuce.core.RedisClient;
import io.lettuce.core.api.StatefulRedisConnection;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.Instant;
import java.util.concurrent.CompletionStage;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

public class RedisRateLimiterTest {

    private static RedisClient redisClient;
    private static StatefulRedisConnection<String, String> connection;
    private static RedisRateLimiter rateLimiter;

    ClientFingerprint clientFingerprint1 = new ClientFingerprint("test-client-1", FingerprintType.AUTHENTICATED);
    ClientFingerprint clientFingerprint2 = new ClientFingerprint("test-client-2", FingerprintType.AUTHENTICATED);

    @BeforeAll
    public static void setUp() {
        redisClient = RedisClient.create("redis://127.0.0.1:6379");
        connection = redisClient.connect();
        rateLimiter = new RedisRateLimiter(connection.async());
    }

    @BeforeEach
    public void flush() {
        connection.sync().flushdb();
    }

    @AfterAll
    public static void terminate() {
        if (connection != null) connection.close();
        if (redisClient != null) redisClient.shutdown();
    }

    @Test
    public void testForInvalidInputsAndSmoothPasses() {

        RateLimitPolicy policy = new RateLimitPolicy("test", FingerprintType.AUTHENTICATED, 3, Duration.ofSeconds(10));
        RateLimitPolicy faultWindowPolicy = new RateLimitPolicy("test", FingerprintType.AUTHENTICATED, 3, Duration.ofNanos(500));

        assertThrows(IllegalArgumentException.class, () -> new RedisRateLimiter(null));

        assertThrows(IllegalArgumentException.class, () -> rateLimiter.evaluate(null, policy, Instant.now()));
        assertThrows(IllegalArgumentException.class, () -> rateLimiter.evaluate(clientFingerprint1, null, Instant.now()));
        assertThrows(IllegalArgumentException.class, () -> rateLimiter.evaluate(clientFingerprint1, policy, null));
        assertThrows(IllegalArgumentException.class, () -> rateLimiter.evaluate(clientFingerprint1, faultWindowPolicy, Instant.now()));

        CompletionStage<RateLimitResult> result1 = rateLimiter.evaluate(clientFingerprint1, policy, Instant.ofEpochMilli(100_000L));
        assertEquals(RateLimitResult.Allowed.class, result1.toCompletableFuture().join().getClass());
        assertEquals(2, ((RateLimitResult.Allowed) result1.toCompletableFuture().join()).remaining());
        assertEquals(Instant.ofEpochMilli(110_000L), ((RateLimitResult.Allowed) result1.toCompletableFuture().join()).resetAt());

        CompletionStage<RateLimitResult> result2 = rateLimiter.evaluate(clientFingerprint1, policy, Instant.ofEpochMilli(100_000L));
        assertEquals(RateLimitResult.Allowed.class, result2.toCompletableFuture().join().getClass());
        assertEquals(1, ((RateLimitResult.Allowed) result2.toCompletableFuture().join()).remaining());
        assertEquals(Instant.ofEpochMilli(110_000L), ((RateLimitResult.Allowed) result2.toCompletableFuture().join()).resetAt());

        CompletionStage<RateLimitResult> result3 = rateLimiter.evaluate(clientFingerprint1, policy, Instant.ofEpochMilli(100_000L));
        assertEquals(RateLimitResult.Allowed.class, result3.toCompletableFuture().join().getClass());
        assertEquals(0, ((RateLimitResult.Allowed) result3.toCompletableFuture().join()).remaining());
        assertEquals(Instant.ofEpochMilli(110_000L), ((RateLimitResult.Allowed) result3.toCompletableFuture().join()).resetAt());

        CompletionStage<RateLimitResult> result4 = rateLimiter.evaluate(clientFingerprint1, policy, Instant.ofEpochMilli(100_000L));
        assertEquals(RateLimitResult.Rejected.class, result4.toCompletableFuture().join().getClass());
        assertEquals(Duration.ofMillis(10_000L), ((RateLimitResult.Rejected) result4.toCompletableFuture().join()).retryAfter());

        CompletionStage<RateLimitResult> result1Client2 = rateLimiter.evaluate(clientFingerprint2, policy, Instant.ofEpochMilli(100_000L));
        assertEquals(RateLimitResult.Allowed.class, result1Client2.toCompletableFuture().join().getClass());
        assertEquals(2, ((RateLimitResult.Allowed) result1Client2.toCompletableFuture().join()).remaining());
        assertEquals(Instant.ofEpochMilli(110_000L), ((RateLimitResult.Allowed) result1Client2.toCompletableFuture().join()).resetAt());

        CompletionStage<RateLimitResult> result5 = rateLimiter.evaluate(clientFingerprint1, policy, Instant.ofEpochMilli(100_000L));
        assertEquals(RateLimitResult.Rejected.class, result5.toCompletableFuture().join().getClass());
        assertEquals(Duration.ofMillis(10_000L), ((RateLimitResult.Rejected) result5.toCompletableFuture().join()).retryAfter());

    }

    @Test
    public void testForSlidingWindowRollover() {

        RateLimitPolicy policy = new RateLimitPolicy("test", FingerprintType.AUTHENTICATED, 4, Duration.ofSeconds(10));

        RateLimitResult result = null;
        for (int i = 1; i <= 4; i++) {
            result = rateLimiter.evaluate(clientFingerprint1, policy, Instant.ofEpochMilli(100_000L)).toCompletableFuture().join();
        }

        assertEquals(0, ((RateLimitResult.Allowed) result).remaining());

        result = rateLimiter.evaluate(clientFingerprint1, policy, Instant.ofEpochMilli(112_500L)).toCompletableFuture().join();
        assertEquals(RateLimitResult.Allowed.class, result.getClass());
        assertEquals(0, ((RateLimitResult.Allowed) result).remaining());

        result = rateLimiter.evaluate(clientFingerprint1, policy, Instant.ofEpochMilli(112_500L)).toCompletableFuture().join();
        assertEquals(RateLimitResult.Rejected.class, result.getClass());
        assertEquals(Duration.ofMillis(2_500L), ((RateLimitResult.Rejected) result).retryAfter());

        result = rateLimiter.evaluate(clientFingerprint1, policy, Instant.ofEpochMilli(115_000L)).toCompletableFuture().join();
        assertEquals(RateLimitResult.Allowed.class, result.getClass());
        assertEquals(0, ((RateLimitResult.Allowed) result).remaining());

        result = rateLimiter.evaluate(clientFingerprint1, policy, Instant.ofEpochMilli(115_000L)).toCompletableFuture().join();
        assertEquals(RateLimitResult.Rejected.class, result.getClass());
        assertEquals(Duration.ofMillis(2_500L), ((RateLimitResult.Rejected) result).retryAfter());

        result = rateLimiter.evaluate(clientFingerprint1, policy, Instant.ofEpochMilli(120_000L)).toCompletableFuture().join();
        assertEquals(RateLimitResult.Allowed.class, result.getClass());
        assertEquals(1, ((RateLimitResult.Allowed) result).remaining());

        result = rateLimiter.evaluate(clientFingerprint1, policy, Instant.ofEpochMilli(120_000L)).toCompletableFuture().join();
        assertEquals(RateLimitResult.Allowed.class, result.getClass());
        assertEquals(0, ((RateLimitResult.Allowed) result).remaining());

        result = rateLimiter.evaluate(clientFingerprint1, policy, Instant.ofEpochMilli(120_000L)).toCompletableFuture().join();
        assertEquals(RateLimitResult.Rejected.class, result.getClass());
        assertEquals(Duration.ofMillis(5_000L), ((RateLimitResult.Rejected) result).retryAfter());

    }

    @Test
    public void testForClientAndRouteIsolations() {

        RateLimitPolicy policy1 = new RateLimitPolicy("route-1", FingerprintType.AUTHENTICATED, 1, Duration.ofSeconds(10));
        RateLimitPolicy policy2 = new RateLimitPolicy("route-2", FingerprintType.AUTHENTICATED, 1, Duration.ofSeconds(10));

        RateLimitResult client1 = rateLimiter.evaluate(clientFingerprint1, policy1, Instant.ofEpochMilli(100_000L)).toCompletableFuture().join();
        assertEquals(RateLimitResult.Allowed.class, client1.getClass());
        assertEquals(0, ((RateLimitResult.Allowed) client1).remaining());

        client1 = rateLimiter.evaluate(clientFingerprint1, policy1, Instant.ofEpochMilli(100_000L)).toCompletableFuture().join();
        assertEquals(RateLimitResult.Rejected.class, client1.getClass());
        assertEquals(Duration.ofMillis(10_000L), ((RateLimitResult.Rejected) client1).retryAfter());

        RateLimitResult client2 = rateLimiter.evaluate(clientFingerprint2, policy1, Instant.ofEpochMilli(100_000L)).toCompletableFuture().join();
        assertEquals(RateLimitResult.Allowed.class, client2.getClass());
        assertEquals(0, ((RateLimitResult.Allowed) client2).remaining());

        client1 = rateLimiter.evaluate(clientFingerprint1, policy2, Instant.ofEpochMilli(100_000L)).toCompletableFuture().join();
        assertEquals(RateLimitResult.Allowed.class, client1.getClass());
        assertEquals(0, ((RateLimitResult.Allowed) client1).remaining());

    }

    @Test
    public void testForScriptSelfHeal() {

        connection.sync().scriptFlush();
        RateLimitPolicy policy = new RateLimitPolicy("test", FingerprintType.AUTHENTICATED, 2, Duration.ofSeconds(10));

        RateLimitResult result = rateLimiter.evaluate(clientFingerprint1, policy, Instant.ofEpochMilli(100_000L)).toCompletableFuture().join();
        assertEquals(RateLimitResult.Allowed.class, result.getClass());
        assertEquals(1, ((RateLimitResult.Allowed) result).remaining());

        result = rateLimiter.evaluate(clientFingerprint1, policy, Instant.ofEpochMilli(100_000L)).toCompletableFuture().join();
        assertEquals(RateLimitResult.Allowed.class, result.getClass());
        assertEquals(0, ((RateLimitResult.Allowed) result).remaining());

    }
}
