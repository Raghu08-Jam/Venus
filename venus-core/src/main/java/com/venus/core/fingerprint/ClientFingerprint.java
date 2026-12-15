package com.venus.core.fingerprint;

public record ClientFingerprint(String hash, FingerprintType type) {
    public ClientFingerprint {
        if (hash == null || hash.isBlank()) {
            throw new IllegalArgumentException("Hash cannot be null or blank");
        }
        if (type == null) {
            throw new IllegalArgumentException("Fingerprint type cannot be null");
        }
    }
}
