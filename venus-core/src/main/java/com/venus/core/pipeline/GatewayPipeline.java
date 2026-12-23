package com.venus.core.pipeline;

import com.venus.core.fingerprint.ClientFingerprint;
import com.venus.core.fingerprint.ClientFingerprintGenerator;
import com.venus.core.loadshedding.AdaptiveLoadShedder;
import com.venus.core.loadshedding.LoadShedResult;
import com.venus.core.ratelimit.RateLimitPolicy;
import com.venus.core.ratelimit.RateLimitPolicyResolver;
import com.venus.core.ratelimit.RateLimitResult;
import com.venus.core.ratelimit.RateLimiter;
import com.venus.core.routing.Route;
import com.venus.core.routing.RouteMatcher;

import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionStage;

public class GatewayPipeline {

    private final RouteMatcher routeMatcher;
    private final ClientFingerprintGenerator fingerprintGenerator;
    private final RateLimitPolicyResolver rateLimitPolicyResolver;
    private final RateLimiter rateLimiter;
    private final AdaptiveLoadShedder adaptiveLoadShedder;

    public GatewayPipeline (
            RouteMatcher routeMatcher,
            ClientFingerprintGenerator fingerprintGenerator,
            RateLimitPolicyResolver rateLimitPolicyResolver,
            RateLimiter rateLimiter,
            AdaptiveLoadShedder adaptiveLoadShedder) {
        if (routeMatcher == null) {
            throw new IllegalArgumentException("routeMatcher cannot be null");
        }
        if (fingerprintGenerator == null) {
            throw new IllegalArgumentException("fingerprintGenerator cannot be null");
        }
        if (rateLimitPolicyResolver == null) {
            throw new IllegalArgumentException("rateLimitPolicyResolver cannot be null");
        }
        if (rateLimiter == null) {
            throw new IllegalArgumentException("rateLimiter cannot be null");
        }
        if (adaptiveLoadShedder == null) {
            throw new IllegalArgumentException("adaptiveLoadShedder cannot be null");
        }
        this.routeMatcher = routeMatcher;
        this.fingerprintGenerator = fingerprintGenerator;
        this.rateLimitPolicyResolver = rateLimitPolicyResolver;
        this.rateLimiter = rateLimiter;
        this.adaptiveLoadShedder = adaptiveLoadShedder;
    }

    public CompletionStage<GatewayDecision> processRequest(RequestContext requestContext) {

        if (requestContext == null) {
            throw new IllegalArgumentException("requestContext cannot be null");
        }

        Optional<Route> route = routeMatcher.match(requestContext);
        if (route.isEmpty()) {
            return CompletableFuture.completedFuture(new GatewayDecision.RejectDecision(RejectReason.ROUTE_NOT_FOUND, "No matching route found", null));
        }

        Route matchedRoute = route.get();

        ClientFingerprint fingerprint = fingerprintGenerator.generate(requestContext);

        RateLimitPolicy policy = rateLimitPolicyResolver.resolve(matchedRoute.routeId(), fingerprint.type());

        return rateLimiter
                .evaluate(fingerprint, policy, requestContext.arrivalTime())
                .thenApply(rateLimitResult -> switch (rateLimitResult) {
                    case RateLimitResult.Rejected rejected ->
                            new GatewayDecision.RejectDecision(RejectReason.RATE_LIMIT_EXCEEDED, "Rate limit exceeded", rejected.retryAfter());
                    case RateLimitResult.Allowed allowed ->
                            switch (adaptiveLoadShedder.tryAcquire(matchedRoute.priorityTier())) {
                                case LoadShedResult.Shed shed ->
                                        new GatewayDecision.RejectDecision(RejectReason.LOAD_SHED, "request shed due to server load", shed.retryAfter());
                                case LoadShedResult.Admitted admitted ->
                                        new GatewayDecision.AllowDecision(matchedRoute, admitted.permit(), allowed.resetAt(), allowed.limit(), allowed.remaining());
                            };
                });
    }
}
