package com.venus.core.routing;

import com.venus.core.pipeline.HttpMethod;
import com.venus.core.pipeline.RequestContext;
import org.junit.jupiter.api.Test;

import java.net.URI;
import java.time.Instant;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;

public class RouteMatcherTest {

    @Test
    void testForNullRoutesAndNullRequest() {
        assertThrows(IllegalArgumentException.class, () -> new RouteMatcher(null));
        List<Route> routes = new ArrayList<>();
        RouteMatcher routeMatcher = new RouteMatcher(routes);
        assertThrows(IllegalArgumentException.class, () -> routeMatcher.match(null));

    }

    @Test
    void testForExactRouteMatch() {
        List<Route> routes = List.of(
                new Route("fetch-resources", "/api/v1/resource", HttpMethod.GET, URI.create("http://localhost:8080"), PriorityTier.LOW),
                new Route("create-resource", "/api/v1/resource", HttpMethod.POST, URI.create("http://localhost:8080"), PriorityTier.HIGH),
                new Route("update-resource", "/api/v1/resource/**", HttpMethod.PUT, URI.create("http://localhost:8080"), PriorityTier.HIGH),
                new Route("basic-fetch", "/api/**", HttpMethod.GET, URI.create("http://localhost:8080"), PriorityTier.LOW),
                new Route("fetch-resource-details", "/api/v1/resource/details", HttpMethod.GET, URI.create("http://localhost:8080"), PriorityTier.STANDARD),
                new Route("fetch-order", "/api/v1/order", HttpMethod.GET, URI.create("http://localhost:8080"), PriorityTier.STANDARD),
                new Route("fetch-order-details", "/api/v1/order/details", HttpMethod.GET, URI.create("http://localhost:8080"), PriorityTier.STANDARD),
                new Route("create-payment", "/api/v1/payment", HttpMethod.POST, URI.create("http://localhost:8080"), PriorityTier.CRITICAL),
                new Route("fetch-payment", "/api/v1/payment", HttpMethod.GET, URI.create("http://localhost:8080"), PriorityTier.STANDARD),
                new Route("fetch-recommendations", "/api/v1/recommendations", HttpMethod.GET, URI.create("http://localhost:8080"), PriorityTier.LOW)
        );
        RequestContext request = new RequestContext(
                UUID.randomUUID(),
                "/api/v1/resource",
                HttpMethod.POST,
                Instant.now(),
                "127.0.0.1",
                Map.of("User-Agent", "Chrome"),
                "Bearer token"
        );
        RouteMatcher routeMatcher = new RouteMatcher(routes);
        Optional<Route> matchedRoute = routeMatcher.match(request);
        assertTrue(matchedRoute.isPresent());
        assertEquals("create-resource", matchedRoute.get().routeId());
    }

    @Test
    void testForWildcardRouteMatch() {
        List<Route> routes = List.of(
                new Route("basic-fetch", "/api/**", HttpMethod.GET, URI.create("http://localhost:8080"), PriorityTier.LOW),
                new Route("fetch-resources", "/api/v1/resource/all", HttpMethod.GET, URI.create("http://localhost:8080"), PriorityTier.LOW),
                new Route("fetch-specific-resource", "/api/v1/resource/**", HttpMethod.GET, URI.create("http://localhost:8080"), PriorityTier.STANDARD),
                new Route("create-resource", "/api/v1/resource", HttpMethod.POST, URI.create("http://localhost:8080"), PriorityTier.HIGH),
                new Route("update-resource", "/api/v1/resource/**", HttpMethod.PUT, URI.create("http://localhost:8080"), PriorityTier.HIGH)
        );
        RequestContext request = new RequestContext(
                UUID.randomUUID(),
                "/api/v1/resource/123",
                HttpMethod.GET,
                Instant.now(),
                "127.0.0.1",
                Map.of("User-Agent", "Chrome"),
                "Bearer token"
        );
        RouteMatcher routeMatcher = new RouteMatcher(routes);
        Optional<Route> matchedRoute = routeMatcher.match(request);
        assertTrue(matchedRoute.isPresent());
        assertEquals("fetch-specific-resource", matchedRoute.get().routeId());
    }

    @Test
    void testForExactBeatingWildcardEvenIfWildcardFoundEarlierThanExact () {
        List<Route> routes = List.of(
                new Route("basic-fetch", "/api/**", HttpMethod.GET, URI.create("http://localhost:8080"), PriorityTier.LOW),
                new Route("fetch-specific-resource", "/api/v1/resource/**", HttpMethod.GET, URI.create("http://localhost:8080"), PriorityTier.STANDARD),
                new Route("fetch-resources", "/api/v1/resource/all", HttpMethod.GET, URI.create("http://localhost:8080"), PriorityTier.LOW),
                new Route("create-resource", "/api/v1/resource", HttpMethod.POST, URI.create("http://localhost:8080"), PriorityTier.HIGH),
                new Route("update-resource", "/api/v1/resource/**", HttpMethod.PUT, URI.create("http://localhost:8080"), PriorityTier.HIGH)
        );
        RequestContext request = new RequestContext(
                UUID.randomUUID(),
                "/api/v1/resource/all",
                HttpMethod.GET,
                Instant.now(),
                "127.0.0.1",
                Map.of("User-Agent", "Chrome"),
                "Bearer token"
        );
        RouteMatcher routeMatcher = new RouteMatcher(routes);
        Optional<Route> matchedRoute = routeMatcher.match(request);
        assertTrue(matchedRoute.isPresent());
        assertEquals("fetch-resources", matchedRoute.get().routeId());
    }

    @Test
    void testForPathBoundaryNotBeingMatchAndPathNotFoundInRoutes () {
        List<Route> routes = List.of(
                new Route("fetch-specific-resource", "/api/v1/resource/**", HttpMethod.GET, URI.create("http://localhost:8080"), PriorityTier.STANDARD)
                );
        RequestContext request = new RequestContext(
                UUID.randomUUID(),
                "/api/v1/resource-admin",
                HttpMethod.GET,
                Instant.now(),
                "127.0.0.1",
                Map.of("User-Agent", "Chrome"),
                "Bearer token"
        );
        RouteMatcher routeMatcher = new RouteMatcher(routes);
        Optional<Route> matchedRoute = routeMatcher.match(request);
        assertTrue(matchedRoute.isEmpty());
        RequestContext request2 = new RequestContext(
                UUID.randomUUID(),
                "/api/v1/orders",
                HttpMethod.GET,
                Instant.now(),
                "127.0.0.1",
                Map.of("User-Agent", "Chrome"),
                "Bearer token"
        );
        matchedRoute = routeMatcher.match(request2);
        assertTrue(matchedRoute.isEmpty());
    }

    @Test
    void testForInvalidRouteInputs() {
        assertThrows(IllegalArgumentException.class, () -> new Route(
                " ",
                "/api/v1/resource/**",
                HttpMethod.GET,
                URI.create("http://localhost:8080"),
                PriorityTier.STANDARD
        ));
        assertThrows(IllegalArgumentException.class, () -> new Route(
                null,
                "/api/v1/resource/**",
                HttpMethod.GET,
                URI.create("http://localhost:8080"),
                PriorityTier.STANDARD
        ));
        assertThrows(IllegalArgumentException.class, () -> new Route(
                "fetch-specific-resource",
                null,
                HttpMethod.GET,
                URI.create("http://localhost:8080"),
                PriorityTier.STANDARD
        ));
        assertThrows(IllegalArgumentException.class, () -> new Route(
                "fetch-specific-resource",
                "api/v1/resource/**",
                HttpMethod.GET,
                URI.create("http://localhost:8080"),
                PriorityTier.STANDARD
        ));
        assertThrows(IllegalArgumentException.class, () -> new Route(
                "fetch-specific-resource",
                "/api/v1/resource/**",
                null,
                URI.create("http://localhost:8080"),
                PriorityTier.STANDARD
        ));
        assertThrows(IllegalArgumentException.class, () -> new Route(
                "fetch-specific-resource",
                "/api/v1/resource/**",
                HttpMethod.GET,
                null,
                PriorityTier.STANDARD
        ));
        assertThrows(IllegalArgumentException.class, () -> new Route(
                "fetch-specific-resource",
                "/api/v1/resource/**",
                HttpMethod.GET,
                URI.create("localhost:8080"),
                PriorityTier.STANDARD
        ));
        assertThrows(IllegalArgumentException.class, () -> new Route(
                "fetch-specific-resource",
                "/api/v1/resource/**",
                HttpMethod.GET,
                URI.create("http://:8080"),
                PriorityTier.STANDARD
        ));
        assertThrows(IllegalArgumentException.class, () -> new Route(
                "fetch-specific-resource",
                "/api/v1/resource/**",
                HttpMethod.GET,
                URI.create("http://localhost:8080"),
                null
        ));
    }
}