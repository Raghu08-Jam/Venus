package com.venus.core.routing;

import com.venus.core.pipeline.RequestContext;

import java.util.List;
import java.util.Optional;

public class RouteMatcher {

    private final List<Route> routes;

    public RouteMatcher(List<Route> routes) {
        if (routes == null) {
            throw new IllegalArgumentException("routes must not be null");
        }
        this.routes = List.copyOf(routes);
    }

    public Optional<Route> match(RequestContext request) {
        if (request == null) {
            throw new IllegalArgumentException("request cannot be null");
        }
        Route bestMatch = null;
        for (Route route : routes) {
            if (route.method() != request.requestMethod()) {
                continue;
            }
            if (route.pathPattern().endsWith("/**")) {
                String prefix = route.pathPattern().substring(0, route.pathPattern().length() - 3);
                if (request.requestPath().equals(prefix) || request.requestPath().startsWith(prefix + "/")) {
                    if (bestMatch == null || route.pathPattern().length() > bestMatch.pathPattern().length()) {
                        bestMatch = route;
                    }
                }
            }
            else if (route.pathPattern().equals(request.requestPath())) {
                return Optional.of(route);
            }
        }
        return Optional.ofNullable(bestMatch);
    }
}
