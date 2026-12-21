package com.venus.mock;

import java.time.Duration;

public record ChaosConfig(long delayMS, boolean forceError) {

    public ChaosConfig {
        if (delayMS < 0) {
            throw new IllegalArgumentException("delay cannot be negative");
        }
    }
}
