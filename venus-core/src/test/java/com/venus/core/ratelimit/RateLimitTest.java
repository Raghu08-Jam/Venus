package com.venus.core.ratelimit;

import com.venus.core.fingerprint.FingerprintType;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

public class RateLimitTest {

    @Test
    void testForInvalidInputsForAllowedRateLimitResult() {
        assertThrows(IllegalArgumentException.class, () -> new RateLimitResult.Allowed(
                null,
                100,
                50
        ));
        assertThrows(IllegalArgumentException.class, () -> new RateLimitResult.Allowed(
                Instant.now().plusSeconds(60),
                -1,
                50
        ));
        assertThrows(IllegalArgumentException.class, () -> new RateLimitResult.Allowed(
                Instant.now().plusSeconds(60),
                0,
                50
        ));
        assertThrows(IllegalArgumentException.class, () -> new RateLimitResult.Allowed(
                Instant.now().plusSeconds(60),
                100,
                -1
        ));
        assertThrows(IllegalArgumentException.class, () -> new RateLimitResult.Allowed(
                Instant.now().plusSeconds(60),
                100,
                150
        ));
    }

    @Test
    void testForInvalidInputsForRejectedRateLimitResult() {
        assertThrows(IllegalArgumentException.class, () -> new RateLimitResult.Rejected(
                -1,
                Instant.now().plusSeconds(60),
                Duration.ofSeconds(30)
        ));
        assertThrows(IllegalArgumentException.class, () -> new RateLimitResult.Rejected(
                0,
                Instant.now().plusSeconds(60),
                Duration.ofSeconds(30)
        ));
        assertThrows(IllegalArgumentException.class, () -> new RateLimitResult.Rejected(
                100,
                null,
                Duration.ofSeconds(30)
        ));
        assertThrows(IllegalArgumentException.class, () -> new RateLimitResult.Rejected(
                100,
                Instant.now().plusSeconds(60),
                null
        ));
        assertThrows(IllegalArgumentException.class, () -> new RateLimitResult.Rejected(
                100,
                Instant.now().plusSeconds(60),
                Duration.ofSeconds(-1)
        ));
        assertThrows(IllegalArgumentException.class, () -> new RateLimitResult.Rejected(
                100,
                Instant.now().plusSeconds(60),
                Duration.ofSeconds(0)
        ));
    }

    @Test
    void testForInvalidInputsForRateLimitPolicyResolver() {
        List<RateLimitPolicy> policies = List.of(
                new RateLimitPolicy("payments", FingerprintType.AUTHENTICATED, 100, Duration.ofSeconds(60)),
                new RateLimitPolicy("products", FingerprintType.ANONYMOUS_COMPOSITE, 10, Duration.ofSeconds(60))
        );
        Map<FingerprintType, RateLimitPolicy> defaultPolicies = Map.of(
                FingerprintType.AUTHENTICATED, new RateLimitPolicy("default", FingerprintType.AUTHENTICATED, 50, Duration.ofSeconds(60)),
                FingerprintType.ANONYMOUS_COMPOSITE, new RateLimitPolicy("default", FingerprintType.ANONYMOUS_COMPOSITE, 5, Duration.ofSeconds(60))
        );
        assertThrows(IllegalArgumentException.class, () -> new RateLimitPolicyResolver(null, defaultPolicies));
        assertThrows(IllegalArgumentException.class, () -> new RateLimitPolicyResolver(policies, null));
        assertThrows(IllegalArgumentException.class, () -> new RateLimitPolicyResolver(
                policies,
                Map.of(
                        FingerprintType.AUTHENTICATED, new RateLimitPolicy("default", FingerprintType.AUTHENTICATED, 50, Duration.ofSeconds(60))
                )
        ));
        assertThrows(IllegalArgumentException.class, () -> new RateLimitPolicyResolver(
                policies,
                Map.of(
                        FingerprintType.ANONYMOUS_COMPOSITE, new RateLimitPolicy("default", FingerprintType.ANONYMOUS_COMPOSITE, 50, Duration.ofSeconds(60))
                )
        ));
        assertThrows(IllegalArgumentException.class, () -> new RateLimitPolicyResolver(
                policies,
                Map.of(
                        FingerprintType.AUTHENTICATED, new RateLimitPolicy("default", FingerprintType.ANONYMOUS_COMPOSITE, 50, Duration.ofSeconds(60)),
                        FingerprintType.ANONYMOUS_COMPOSITE, new RateLimitPolicy("default", FingerprintType.AUTHENTICATED, 50, Duration.ofSeconds(60))
                )
        ));
        Map<FingerprintType, RateLimitPolicy> defaultPoliciesWithNull = new HashMap<>();
        defaultPoliciesWithNull.put(FingerprintType.AUTHENTICATED, new RateLimitPolicy("defaultRoute1", FingerprintType.AUTHENTICATED, 50, Duration.ofSeconds(60)));
        defaultPoliciesWithNull.put(FingerprintType.ANONYMOUS_COMPOSITE, null);
        assertThrows(IllegalArgumentException.class, () -> new RateLimitPolicyResolver(
                policies,
                defaultPoliciesWithNull
        ));
        assertThrows(IllegalArgumentException.class, () -> new RateLimitPolicyResolver(
                List.of(
                        new RateLimitPolicy("payments", FingerprintType.AUTHENTICATED, 100, Duration.ofSeconds(60)),
                        new RateLimitPolicy("payments", FingerprintType.AUTHENTICATED, 200, Duration.ofSeconds(120))
                ),
                defaultPolicies
        ));
    }

    @Test
    void testForExactPolicyMatchesAndDefaultPolicyMatchesForPolicyResolver() {
        List<RateLimitPolicy> policies = List.of(
                new RateLimitPolicy("payments", FingerprintType.AUTHENTICATED, 100, Duration.ofSeconds(60)),
                new RateLimitPolicy("products", FingerprintType.ANONYMOUS_COMPOSITE, 10, Duration.ofSeconds(60))
        );
        Map<FingerprintType, RateLimitPolicy> defaultPolicies = Map.of(
                FingerprintType.AUTHENTICATED, new RateLimitPolicy("default", FingerprintType.AUTHENTICATED, 50, Duration.ofSeconds(60)),
                FingerprintType.ANONYMOUS_COMPOSITE, new RateLimitPolicy("default", FingerprintType.ANONYMOUS_COMPOSITE, 5, Duration.ofSeconds(60))
        );
        RateLimitPolicyResolver resolver = new RateLimitPolicyResolver(policies, defaultPolicies);
        RateLimitPolicy policy = resolver.resolve("payments", FingerprintType.AUTHENTICATED);
        assertEquals("payments", policy.routeId());
        assertEquals(FingerprintType.AUTHENTICATED, policy.fingerprintType());
        assertEquals(100, policy.maxRequests());
        assertEquals(Duration.ofSeconds(60), policy.window());

        policy = resolver.resolve("unknownRoute", FingerprintType.AUTHENTICATED);
        assertEquals("unknownRoute", policy.routeId());
        assertEquals(FingerprintType.AUTHENTICATED, policy.fingerprintType());
        assertEquals(50, policy.maxRequests());
        assertEquals(Duration.ofSeconds(60), policy.window());

        policy = resolver.resolve("unknownRoute", FingerprintType.ANONYMOUS_COMPOSITE);
        assertEquals("unknownRoute", policy.routeId());
        assertEquals(FingerprintType.ANONYMOUS_COMPOSITE, policy.fingerprintType());
        assertEquals(5, policy.maxRequests());
        assertEquals(Duration.ofSeconds(60), policy.window());
    }
}
