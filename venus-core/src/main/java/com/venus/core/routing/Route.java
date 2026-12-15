package com.venus.core.routing;

import com.venus.core.pipeline.HttpMethod;

import java.net.URI;

public record Route(String routeId,
                    String pathPattern,
                    HttpMethod method,
                    URI upstreamUri,
                    PriorityTier priorityTier) {

    public Route {
        if (routeId == null || routeId.isBlank()) {
            throw new IllegalArgumentException("routeId cannot be null or blank");
        }
        if (pathPattern == null || pathPattern.isBlank()) {
            throw new IllegalArgumentException("pathPattern cannot be null or blank");
        }
        if (!pathPattern.startsWith("/")) {
            throw new IllegalArgumentException("pathPattern must start with '/'");
        }
        if (method == null) {
            throw new IllegalArgumentException("method cannot be null");
        }
        if (upstreamUri == null) {
            throw new IllegalArgumentException("upstreamUri cannot be null");
        }
        if (upstreamUri.getScheme() == null || upstreamUri.getScheme().isBlank()) {
            throw new IllegalArgumentException("upstreamUri must have a valid scheme");
        }
        if (upstreamUri.getHost() == null || upstreamUri.getHost().isBlank()) {
            throw new IllegalArgumentException("upstreamUri must have a valid host");
        }
        if  (priorityTier == null) {
            throw new IllegalArgumentException("priorityTier cannot be null");
        }
    }
}
