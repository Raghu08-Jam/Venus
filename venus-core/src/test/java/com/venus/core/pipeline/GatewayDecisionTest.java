package com.venus.core.pipeline;

import org.junit.jupiter.api.Test;


import java.time.Duration;
import java.time.Instant;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class GatewayDecisionTest {

    @Test
    void testSuccessfulGatewayAllowDecisionCreation() {
        GatewayDecision.AllowDecision allowDecision = new GatewayDecision.AllowDecision(
                Instant.now().plusSeconds(60), 100, 50);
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
                Instant.now().plusSeconds(60), -1, 50
        ));
        assertThrows(IllegalArgumentException.class, () -> new GatewayDecision.AllowDecision(
                Instant.now().plusSeconds(60), 100, -1
        ));
        assertThrows(IllegalArgumentException.class, () -> new GatewayDecision.AllowDecision(
                null, 100, 50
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
