package com.venus.core.pipeline;

import com.venus.core.loadshedding.LoadShedPermit;
import com.venus.core.loadshedding.RequestOutcome;
import com.venus.core.routing.PriorityTier;
import com.venus.core.routing.Route;
import org.junit.jupiter.api.Test;


import java.net.URI;
import java.time.Duration;
import java.time.Instant;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class GatewayDecisionTest {

    Route route = new Route("test-route", "/test", HttpMethod.GET, URI.create("http://localhost:8080"), PriorityTier.STANDARD);
    private static class TestPermit implements LoadShedPermit {
        @Override
        public void release(Duration upstreamLatency, RequestOutcome outcome) {
            // No-op for testing
        }
    }
    LoadShedPermit permit = new TestPermit();

    @Test
    void testSuccessfulGatewayAllowDecisionCreation() {
        GatewayDecision.AllowDecision allowDecision = new GatewayDecision.AllowDecision(
                route, permit, Instant.now().plusSeconds(60), 100, 50);
        assertEquals(100, allowDecision.limit());
        assertEquals(50, allowDecision.remaining());
    }
    @Test
    void testSuccessfulGatewayRejectDecisionCreation() {
        GatewayDecision.RejectDecision rejectDecision = new GatewayDecision.RejectDecision(
                RejectReason.RATE_LIMIT_EXCEEDED, "Rate limit exceeded", Duration.ofSeconds(30));
        assertEquals(RejectReason.RATE_LIMIT_EXCEEDED, rejectDecision.reason());
        assertEquals("Rate limit exceeded", rejectDecision.message());
        assertEquals(Duration.ofSeconds(30), rejectDecision.retryAfter());
    }

    @Test
    void testGatewayAllowDecisionCreationWithInvalidInputs() {
        assertThrows(IllegalArgumentException.class, () -> new GatewayDecision.AllowDecision(
                route, permit, Instant.now().plusSeconds(60), -1, 50
        ));
        assertThrows(IllegalArgumentException.class, () -> new GatewayDecision.AllowDecision(
                route, permit, Instant.now().plusSeconds(60), 100, -1
        ));
        assertThrows(IllegalArgumentException.class, () -> new GatewayDecision.AllowDecision(
                route, permit, null, 100, 50
        ));
    }

    @Test
    void testGatewayRejectDecisionCreationWithInvalidInputs() {
        assertThrows(IllegalArgumentException.class, () -> new GatewayDecision.RejectDecision(
                null, "Rate limit exceeded", Duration.ofSeconds(30)
        ));
        assertThrows(IllegalArgumentException.class, () -> new GatewayDecision.RejectDecision(
                RejectReason.RATE_LIMIT_EXCEEDED, null, Duration.ofSeconds(30)
        ));
        assertThrows(IllegalArgumentException.class, () -> new GatewayDecision.RejectDecision(
                RejectReason.RATE_LIMIT_EXCEEDED, "  ", Duration.ofSeconds(30)
        ));
        assertThrows(IllegalArgumentException.class, () -> new GatewayDecision.RejectDecision(
                RejectReason.RATE_LIMIT_EXCEEDED, "Rate limit exceeded", null
        ));
        assertThrows(IllegalArgumentException.class, () -> new GatewayDecision.RejectDecision(
                RejectReason.RATE_LIMIT_EXCEEDED, "Rate limit exceeded", Duration.ofSeconds(-1)
        ));
    }
}
