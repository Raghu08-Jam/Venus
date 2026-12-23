package com.venus.gateway.proxy;

import com.venus.core.pipeline.GatewayDecision;
import com.venus.core.pipeline.GatewayPipeline;
import com.venus.core.pipeline.HttpMethod;
import com.venus.core.pipeline.RequestContext;
import org.springframework.core.io.buffer.DataBuffer;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.MediaType;
import org.springframework.http.server.reactive.ServerHttpRequest;
import org.springframework.http.server.reactive.ServerHttpResponse;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import org.springframework.web.server.WebFilter;
import org.springframework.web.server.WebFilterChain;
import reactor.core.publisher.Mono;
import tools.jackson.databind.json.JsonMapper;

import java.time.Duration;
import java.time.Instant;
import java.util.UUID;

@Component
public class VenusGatewayFilter implements WebFilter {

    private final GatewayPipeline gatewayPipeline;
    private final JsonMapper jsonMapper;
    private final UpstreamProxy upstreamProxy;

    public VenusGatewayFilter(GatewayPipeline gatewayPipeline, JsonMapper jsonMapper, UpstreamProxy upstreamProxy) {
        if (gatewayPipeline == null) {
            throw new IllegalArgumentException("GatewayPipeline cannot be null");
        }
        if (jsonMapper == null) {
            throw new IllegalArgumentException("JsonMapper cannot be null");
        }
        if  (upstreamProxy == null) {
            throw new IllegalArgumentException("UpstreamProxy cannot be null");
        }
        this.gatewayPipeline = gatewayPipeline;
        this.jsonMapper = jsonMapper;
        this.upstreamProxy = upstreamProxy;
    }

    private String extractClientIP(ServerHttpRequest request) {
        String address = request.getHeaders().getFirst("X-Forwarded-For");
        if (address != null && !address.isBlank()) {
            String firstIP = address.split(",")[0].trim();
            if (!firstIP.isBlank()) {
                return firstIP;
            }
        }
        if (request.getRemoteAddress() != null) {
            if (request.getRemoteAddress().getAddress() != null) {
                return request.getRemoteAddress().getAddress().getHostAddress();
            }
        }
        return "unknown";
    }

    private Mono<Void> writeJsonResponse(ServerWebExchange exchange, int status, Object body, Duration retryAfter) {
        ServerHttpResponse response = exchange.getResponse();
        response.setStatusCode(HttpStatusCode.valueOf(status));
        response.getHeaders().setContentType(MediaType.APPLICATION_JSON);
        if (retryAfter != null) {
            response.getHeaders().set(HttpHeaders.RETRY_AFTER, String.valueOf(Math.max(1, retryAfter.toSeconds())));
        }
        byte[] bytes = jsonMapper.writeValueAsBytes(body);
        DataBuffer buffer = response.bufferFactory().wrap(bytes);
        return response.writeWith(Mono.just(buffer));
    }

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, WebFilterChain chain) {
        String path = exchange.getRequest().getPath().value();
        if (path.equals("/admin") || path.startsWith("/admin/") || path.equals("/actuator") || path.startsWith("/actuator/")) {
            return chain.filter(exchange);
        }
        String method = exchange.getRequest().getMethod().name();
        HttpMethod httpMethod;
        try {
            httpMethod = HttpMethod.valueOf(method);
        }
        catch (IllegalArgumentException e) {
            GatewayErrorResponse errorBody = new GatewayErrorResponse(
                    405,
                    "The HTTP method " + method + " is not allowed for the requested resource.",
                    "Method Not Allowed",
                    UUID.randomUUID().toString()
            );
            return writeJsonResponse(exchange, 405, errorBody, null);
        }
        UUID requestId;
        try {
            String id = exchange.getRequest().getHeaders().getFirst("X-Request-ID");
            if (id != null && !id.isBlank()) {
                requestId = UUID.fromString(id);
            } else {
                requestId = null;
            }
        }
        catch (IllegalArgumentException e) {
            requestId = null;
        }
        String authToken = exchange.getRequest().getHeaders().getFirst("Authorization");
        RequestContext request = new RequestContext(
                requestId,
                path,
                httpMethod,
                Instant.now(),
                extractClientIP(exchange.getRequest()),
                exchange.getRequest().getHeaders().toSingleValueMap(),
                authToken == null || authToken.isBlank() ? null : authToken.trim()
        );
        return Mono.fromCompletionStage(() -> gatewayPipeline.processRequest(request))
                .flatMap(decision -> {
                    switch(decision) {
                        case GatewayDecision.RejectDecision rejected : {
                            GatewayErrorResponse errorBody = new GatewayErrorResponse(
                                    rejected.reason().statusCode(),
                                    rejected.message(),
                                    rejected.reason().name(),
                                    request.requestId().toString()
                            );
                            return writeJsonResponse(exchange, rejected.reason().statusCode(), errorBody, rejected.retryAfter());
                        }
                        case GatewayDecision.AllowDecision allowed : {
                            return upstreamProxy.forward(exchange, allowed.route(), allowed.permit(), request.requestId());
                        }
                    }
                });
    }
}
