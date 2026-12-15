package com.venus.core.fingerprint;

import com.venus.core.pipeline.RequestContext;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;

public class ClientFingerprintGenerator {

    private static final HexFormat HEX_FORMAT = HexFormat.of();

    public ClientFingerprint generate(RequestContext request) {
        if (request == null) {
            throw new IllegalArgumentException("Request context cannot be null");
        }
        if (request.authToken() != null && !request.authToken().isBlank()) {
            String hexHash = generateSHA256Hash("auth:" + request.authToken().trim());
            return new ClientFingerprint(hexHash, FingerprintType.AUTHENTICATED);
        } else {
            String compositeData = "anon:" + request.clientIpAddress() + "|" + request.headers().getOrDefault("user-agent", "") + "|" + request.headers().getOrDefault("accept-language", "") + "|" + request.headers().getOrDefault("accept-encoding", "");
            String hexHash = generateSHA256Hash(compositeData);
            return new ClientFingerprint(hexHash, FingerprintType.ANONYMOUS_COMPOSITE);
        }
    }

    private String generateSHA256Hash(String input) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(input.getBytes(StandardCharsets.UTF_8));
            return ClientFingerprintGenerator.HEX_FORMAT.formatHex(hash);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 unavailable", e);
        }
    }
}
