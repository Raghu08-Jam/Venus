package com.venus.gateway.config;

import com.venus.core.routing.Route;
import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;
import java.util.List;

@ConfigurationProperties(prefix = "venus")
public record VenusProperties(AimdProperties config, List<Route> routes, ProxyProperties proxy) {

    public record AimdProperties (int initialLimit,
                                  int minLimit,
                                  int maxLimit,
                                  double backoffFactor,
                                  Duration latencyThreshold,
                                  Duration retryAfter) {
    }

    public record ProxyProperties(Duration connectionTimeout,
                                  Duration responseTimeout,
                                  int maxConnections,
                                  Duration pendingAcquireTimeout,
                                  Duration maxIdleTime,
                                  Duration maxLifeTime) {
    }

    public VenusProperties {
        if (config == null) {
            throw new IllegalArgumentException("AimdProperties cannot be null");
        }
        if (routes == null || routes.isEmpty()) {
            throw new IllegalArgumentException("Routes cannot be null or empty");
        }
        if (proxy == null) {
            throw new IllegalArgumentException("ProxyProperties cannot be null");
        }
    }
}
