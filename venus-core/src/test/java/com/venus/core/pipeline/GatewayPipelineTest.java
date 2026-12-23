package com.venus.core.pipeline;

import com.venus.core.fingerprint.ClientFingerprint;
import com.venus.core.fingerprint.ClientFingerprintGenerator;
import com.venus.core.fingerprint.FingerprintType;
import com.venus.core.loadshedding.AdaptiveLoadShedder;
import com.venus.core.loadshedding.AimdConfig;
import com.venus.core.loadshedding.RequestOutcome;
import com.venus.core.ratelimit.RateLimitPolicy;
import com.venus.core.ratelimit.RateLimitPolicyResolver;
import com.venus.core.ratelimit.RateLimitResult;
import com.venus.core.ratelimit.RateLimiter;
import com.venus.core.routing.PriorityTier;
import com.venus.core.routing.Route;
import com.venus.core.routing.RouteMatcher;
import org.junit.jupiter.api.Test;

import java.net.URI;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionStage;

import static org.junit.jupiter.api.Assertions.*;


public class GatewayPipelineTest {
    private class TestingRateLimiterAllow implements RateLimiter {
        @Override
        public CompletionStage<RateLimitResult> evaluate(ClientFingerprint clientFingerprint, RateLimitPolicy policy, Instant now) {
            return CompletableFuture.completedFuture(new RateLimitResult.Allowed(now.plus(policy.window()), policy.maxRequests(), policy.maxRequests() - 1));
        }
    }

    List<Route> routes = List.of(
            new Route("fetch-resource", "/api/v1/resource", HttpMethod.GET, URI.create("http://localhost:8080"), PriorityTier.STANDARD),
            new Route("create-resource", "/api/v1/resource", HttpMethod.POST, URI.create("http://localhost:8080"), PriorityTier.HIGH),
            new Route("fetch-dashboard", "/api/v1", HttpMethod.GET, URI.create("http://localhost:8080"), PriorityTier.STANDARD),
            new Route("fetch-recommendations", "/api/v1/recommendations", HttpMethod.GET, URI.create("http://localhost:8080"), PriorityTier.LOW),
            new Route("make-payment", "/api/v1/payment", HttpMethod.POST, URI.create("http://localhost:8080"), PriorityTier.CRITICAL)
    );
    List<RateLimitPolicy> policies = List.of(
            new RateLimitPolicy("make-payment", FingerprintType.AUTHENTICATED, 100, Duration.ofSeconds(60)),
            new RateLimitPolicy("fetch-resource", FingerprintType.AUTHENTICATED, 50, Duration.ofSeconds(60)),
            new RateLimitPolicy("fetch-resource", FingerprintType.ANONYMOUS_COMPOSITE, 10, Duration.ofSeconds(60)),
            new RateLimitPolicy("fetch-dashboard", FingerprintType.AUTHENTICATED, 20, Duration.ofSeconds(60)),
            new RateLimitPolicy("create-resource", FingerprintType.AUTHENTICATED, 20, Duration.ofSeconds(60))
    );
    Map<FingerprintType, RateLimitPolicy> defaultPolicies = Map.of(
            FingerprintType.AUTHENTICATED, new RateLimitPolicy("default", FingerprintType.AUTHENTICATED, 50, Duration.ofSeconds(60)),
            FingerprintType.ANONYMOUS_COMPOSITE, new RateLimitPolicy("default", FingerprintType.ANONYMOUS_COMPOSITE, 5, Duration.ofSeconds(60))
    );
    AimdConfig config = new AimdConfig(
            10,
            5,
            15,
            0.5,
            Duration.ofMillis(50),
            Duration.ofSeconds(30),
            Map.of(
                    PriorityTier.CRITICAL, 1.0,
                    PriorityTier.HIGH, 0.9,
                    PriorityTier.STANDARD, 0.8,
                    PriorityTier.LOW, 0.6
            )
    );

    @Test
    void testForPipelineProcessingInputsAndRouteNotFoundError() {

        assertThrows(IllegalArgumentException.class, () -> new GatewayPipeline(
                null,
                new ClientFingerprintGenerator(),
                new RateLimitPolicyResolver(policies, defaultPolicies),
                new TestingRateLimiterAllow(),
                new AdaptiveLoadShedder(config)
        ));

        assertThrows(IllegalArgumentException.class, () -> new GatewayPipeline(
                new RouteMatcher(routes),
                null,
                new RateLimitPolicyResolver(policies, defaultPolicies),
                new TestingRateLimiterAllow(),
                new AdaptiveLoadShedder(config)
        ));

        assertThrows(IllegalArgumentException.class, () -> new GatewayPipeline(
                new RouteMatcher(routes),
                new ClientFingerprintGenerator(),
                null,
                new TestingRateLimiterAllow(),
                new AdaptiveLoadShedder(config)
        ));

        assertThrows(IllegalArgumentException.class, () -> new GatewayPipeline(
                new RouteMatcher(routes),
                new ClientFingerprintGenerator(),
                new RateLimitPolicyResolver(policies, defaultPolicies),
                null,
                new AdaptiveLoadShedder(config)
        ));

        assertThrows(IllegalArgumentException.class, () -> new GatewayPipeline(
                new RouteMatcher(routes),
                new ClientFingerprintGenerator(),
                new RateLimitPolicyResolver(policies, defaultPolicies),
                new TestingRateLimiterAllow(),
                null
        ));

        GatewayPipeline pipeline = new GatewayPipeline(
                new RouteMatcher(routes),
                new ClientFingerprintGenerator(),
                new RateLimitPolicyResolver(policies, defaultPolicies),
                new TestingRateLimiterAllow(),
                new AdaptiveLoadShedder(config)
        );

        assertThrows(IllegalArgumentException.class, () -> pipeline.processRequest(null));

        RequestContext requestReject = new RequestContext(
                UUID.randomUUID(),
                "/api/v1/resource/123",
                HttpMethod.GET,
                Instant.now(),
                "127.0.0.1",
                Map.of("User-Agent", "Chrome"),
                "auth-token"
        );

        GatewayDecision rejectedDecision = pipeline.processRequest(requestReject).toCompletableFuture().join();
        assertEquals(GatewayDecision.RejectDecision.class, rejectedDecision.getClass());
        assertEquals(RejectReason.ROUTE_NOT_FOUND, ((GatewayDecision.RejectDecision) rejectedDecision).reason());
        assertEquals("No matching route found", ((GatewayDecision.RejectDecision) rejectedDecision).message());
        assertNull(((GatewayDecision.RejectDecision) rejectedDecision).retryAfter());

    }

    @Test
    void testForPipelineEndToEnd() {
        GatewayPipeline pipeline = new GatewayPipeline(
                new RouteMatcher(routes),
                new ClientFingerprintGenerator(),
                new RateLimitPolicyResolver(policies, defaultPolicies),
                new TestingRateLimiterAllow(),
                new AdaptiveLoadShedder(config)
        );
        RequestContext request = new RequestContext(
                UUID.randomUUID(),
                "/api/v1/resource",
                HttpMethod.GET,
                Instant.now(),
                "127.0.0.1",
                Map.of("User-Agent", "Chrome"),
                "auth-token"
        );
        GatewayDecision decision = pipeline.processRequest(request).toCompletableFuture().join();
        assertEquals(GatewayDecision.AllowDecision.class, decision.getClass());
    }
    @Test
    void testForPipelineEndToEndPartTwo() {
        AdaptiveLoadShedder shedder = new AdaptiveLoadShedder(config);
        GatewayPipeline pipeline = new GatewayPipeline(
                new RouteMatcher(routes),
                new ClientFingerprintGenerator(),
                new RateLimitPolicyResolver(policies, defaultPolicies),
                new TestingRateLimiterAllow(),
                shedder
        );
        RequestContext request = new RequestContext(
                UUID.randomUUID(),
                "/api/v1/resource",
                HttpMethod.GET,
                Instant.now(),
                "127.0.0.1",
                Map.of("User-Agent", "Chrome"),
                "auth-token"
        );

        GatewayDecision decision = pipeline.processRequest(request).toCompletableFuture().join();

        var allowed = assertInstanceOf(GatewayDecision.AllowDecision.class, decision);
        assertEquals("fetch-resource", allowed.route().routeId());
        assertEquals(50, allowed.limit());
        assertEquals(49, allowed.remaining());
        assertEquals(1, shedder.inFlight());

        allowed.permit().release(Duration.ofMillis(10), RequestOutcome.SUCCESS);
        assertEquals(0, shedder.inFlight());
    }

    @Test
    void testRateLimitRejectionDoesNotConsumeInFlightSlot() {
        AdaptiveLoadShedder shedder = new AdaptiveLoadShedder(config);

        RateLimiter alwaysReject = (fp, policy, now) ->
                CompletableFuture.completedFuture(new RateLimitResult.Rejected(policy.maxRequests(), now.plus(policy.window()), Duration.ofSeconds(15)));

        GatewayPipeline pipeline = new GatewayPipeline(
                new RouteMatcher(routes),
                new ClientFingerprintGenerator(),
                new RateLimitPolicyResolver(policies, defaultPolicies),
                alwaysReject,
                shedder
        );
        RequestContext request = new RequestContext(
                UUID.randomUUID(),
                "/api/v1/resource",
                HttpMethod.GET,
                Instant.now(),
                "127.0.0.1",
                Map.of("User-Agent", "Chrome"),
                "auth-token"
        );

        GatewayDecision decision = pipeline.processRequest(request).toCompletableFuture().join();

        var rejected = assertInstanceOf(GatewayDecision.RejectDecision.class, decision);
        assertEquals(RejectReason.RATE_LIMIT_EXCEEDED, rejected.reason());
        assertEquals(Duration.ofSeconds(15), rejected.retryAfter());
        assertEquals(0, shedder.inFlight());
    }

    @Test
    void testLoadShedRejectionWhenCapacityFull() {
        AimdConfig tinyConfig = new AimdConfig(
                1,
                1,
                5,
                0.5,
                Duration.ofMillis(50),
                Duration.ofSeconds(30),
                Map.of(
                        PriorityTier.CRITICAL, 1.0,
                        PriorityTier.HIGH, 0.9,
                        PriorityTier.STANDARD, 0.8,
                        PriorityTier.LOW, 0.6
                )
        );
        AdaptiveLoadShedder shedder = new AdaptiveLoadShedder(tinyConfig);
        GatewayPipeline pipeline = new GatewayPipeline(
                new RouteMatcher(routes),
                new ClientFingerprintGenerator(),
                new RateLimitPolicyResolver(policies, defaultPolicies),
                new TestingRateLimiterAllow(),
                shedder
        );
        RequestContext paymentRequest = new RequestContext(
                UUID.randomUUID(),
                "/api/v1/payment",
                HttpMethod.POST,
                Instant.now(),
                "127.0.0.1",
                Map.of("User-Agent", "Chrome"),
                "auth-token"
        );

        assertInstanceOf(GatewayDecision.AllowDecision.class, pipeline.processRequest(paymentRequest).toCompletableFuture().join());

        GatewayDecision secondDecision = pipeline.processRequest(paymentRequest).toCompletableFuture().join();
        var shed = assertInstanceOf(GatewayDecision.RejectDecision.class, secondDecision);
        assertEquals(RejectReason.LOAD_SHED, shed.reason());
        assertEquals(Duration.ofSeconds(30), shed.retryAfter());
        assertEquals(1, shedder.inFlight());
    }
}
