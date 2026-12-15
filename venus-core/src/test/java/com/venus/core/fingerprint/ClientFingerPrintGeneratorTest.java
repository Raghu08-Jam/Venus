package com.venus.core.fingerprint;

import com.venus.core.pipeline.HttpMethod;
import com.venus.core.pipeline.RequestContext;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

public class ClientFingerPrintGeneratorTest {

    private static RequestContext requestBuilder(String clientIpAddress, String authToken, Map<String, String> headers) {
        return new RequestContext(
                UUID.randomUUID(),
                "/test/path",
                HttpMethod.GET,
                Instant.now(),
                clientIpAddress,
                Map.of(
                        "user-agent", headers.getOrDefault("user-agent", ""),
                        "accept-language", headers.getOrDefault("accept-language", ""),
                        "accept-encoding", headers.getOrDefault("accept-encoding", "")
                ),
                authToken
        );
    }

    @Test
    void testNullRequestContextForGenerator() {
        assertThrows(IllegalArgumentException.class, () -> {
            ClientFingerprintGenerator generator = new ClientFingerprintGenerator();
            generator.generate(null);
        });
    }

    @Test
    void testForSameHashForAuthTokenWithDifferentIpAndHeaders() {
        ClientFingerprintGenerator generator = new ClientFingerprintGenerator();
        RequestContext request1 = requestBuilder("192.168.1.1", "authToken123", Map.of("user-agent", "Chrome", "accept-language", "en-US", "accept-encoding", "gzip"));
        RequestContext request2 = requestBuilder("192.168.1.2", "    authToken123   ", Map.of("user-agent", "Python-bot", "accept-language", "en-US", "accept-encoding", "gzip"));
        ClientFingerprint fingerprint1 = generator.generate(request1);
        ClientFingerprint fingerprint2 = generator.generate(request2);
        assertEquals(fingerprint1.hash(), fingerprint2.hash());
        assertEquals(FingerprintType.AUTHENTICATED, fingerprint1.type());
        assertEquals(FingerprintType.AUTHENTICATED, fingerprint2.type());
    }

    @Test
    void testForNoAuthTokenWithSameIpAndDifferentHeaders() {
        ClientFingerprintGenerator generator = new ClientFingerprintGenerator();
        RequestContext request1 = requestBuilder("192.168.1.1", null, Map.of("user-agent", "Chrome", "accept-language", "en-US", "accept-encoding", "gzip"));
        RequestContext request2 = requestBuilder("192.168.1.1", null, Map.of("user-agent", "Python-bot", "accept-language", "en-US", "accept-encoding", "gzip"));
        ClientFingerprint fingerprint1 = generator.generate(request1);
        ClientFingerprint fingerprint2 = generator.generate(request2);
        assertNotEquals(fingerprint1.hash(), fingerprint2.hash());
        assertEquals(FingerprintType.ANONYMOUS_COMPOSITE, fingerprint1.type());
        assertEquals(FingerprintType.ANONYMOUS_COMPOSITE, fingerprint2.type());
    }

    @Test
    void testForNoAuthTokenWithDifferentIpAndSameHeaders() {
        ClientFingerprintGenerator generator = new ClientFingerprintGenerator();
        RequestContext request1 = requestBuilder("192.168.1.1", null, Map.of("user-agent", "Chrome", "accept-language", "en-US", "accept-encoding", "gzip"));
        RequestContext request2 = requestBuilder("192.168.1.2", null, Map.of("user-agent", "Chrome", "accept-language", "en-US", "accept-encoding", "gzip"));
        ClientFingerprint fingerprint1 = generator.generate(request1);
        ClientFingerprint fingerprint2 = generator.generate(request2);
        assertNotEquals(fingerprint1.hash(), fingerprint2.hash());
        assertEquals(FingerprintType.ANONYMOUS_COMPOSITE, fingerprint1.type());
        assertEquals(FingerprintType.ANONYMOUS_COMPOSITE, fingerprint2.type());
    }

    @Test
    void testForNoAuthTokenWithDifferentIpAndNoHeaders() {
        ClientFingerprintGenerator generator = new ClientFingerprintGenerator();
        RequestContext request1 = new RequestContext(
                UUID.randomUUID(),
                "/test/path",
                HttpMethod.GET,
                Instant.now(),
                "192.168.1.1",
                Map.of(),
                null
        );
        RequestContext request2 = new RequestContext(
                UUID.randomUUID(),
                "/test/path",
                HttpMethod.GET,
                Instant.now(),
                "192.168.1.2",
                Map.of(),
                null
        );
        ClientFingerprint fingerprint1 = generator.generate(request1);
        ClientFingerprint fingerprint2 = generator.generate(request2);
        assertNotEquals(fingerprint1.hash(), fingerprint2.hash());
        assertEquals(FingerprintType.ANONYMOUS_COMPOSITE, fingerprint1.type());
        assertEquals(FingerprintType.ANONYMOUS_COMPOSITE, fingerprint2.type());
    }
}