package com.venus.gateway.proxy;

import com.venus.core.loadshedding.LoadShedPermit;
import com.venus.core.loadshedding.RequestOutcome;
import com.venus.core.routing.Route;
import io.netty.handler.timeout.ReadTimeoutException;
import org.springframework.core.io.buffer.DataBuffer;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.server.reactive.ServerHttpRequest;
import org.springframework.http.server.reactive.ServerHttpResponse;
import org.springframework.stereotype.Component;
import org.springframework.web.reactive.function.BodyInserters;
import org.springframework.web.reactive.function.client.WebClient;
import org.springframework.web.server.ServerWebExchange;
import org.springframework.web.util.UriComponentsBuilder;
import reactor.core.publisher.Mono;
import tools.jackson.databind.json.JsonMapper;

import java.net.URI;
import java.time.Duration;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.TimeoutException;
import java.util.concurrent.atomic.AtomicReference;

@Component
public class UpstreamProxy {

    private final WebClient webClient;
    private final JsonMapper jsonMapper;

    public UpstreamProxy(WebClient webClient, JsonMapper jsonMapper) {
        if (webClient == null) {
            throw new IllegalArgumentException("WebClient cannot be null");
        }
        if  (jsonMapper == null) {
            throw new IllegalArgumentException("JsonMapper cannot be null");
        }
        this.webClient = webClient;
        this.jsonMapper = jsonMapper;
    }

    private static final Set<String> HOP_BY_HOP_HEADERS = Set.of(
            "connection",
            "keep-alive",
            "proxy-authenticate",
            "proxy-authorization",
            "te",
            "trailer",
            "transfer-encoding",
            "upgrade",
            "host"
    );

    public Mono<Void> forward(ServerWebExchange exchange, Route route, LoadShedPermit permit, UUID requestId) {
        ServerHttpRequest request = exchange.getRequest();
        ServerHttpResponse response = exchange.getResponse();
        URI targetURI = UriComponentsBuilder
                .fromUri(route.upstreamUri())
                .replacePath(request.getURI().getRawPath())
                .replaceQuery(request.getURI().getRawQuery())
                .build(true)
                .toUri();
        long startNanos = System.nanoTime();
        AtomicReference<RequestOutcome> outcome = new AtomicReference<>(RequestOutcome.ERROR);
        WebClient.RequestBodySpec builder = webClient
                .method(request.getMethod())
                .uri(targetURI)
                .headers(h -> copyFilterHeaders(request.getHeaders(), h));
        WebClient.RequestHeadersSpec<?> build = builder;
        if (!request.getMethod().matches("GET") && !request.getMethod().matches("HEAD")) {
            build = builder.body(BodyInserters.fromDataBuffers(request.getBody()));
        }
        return build
                .exchangeToMono(clientResponse -> {
                    if (!clientResponse.statusCode().is5xxServerError()) outcome.set(RequestOutcome.SUCCESS);
                    response.setStatusCode(clientResponse.statusCode());
                    copyFilterHeaders(clientResponse.headers().asHttpHeaders(), response.getHeaders());
                    return response.writeWith(clientResponse.bodyToFlux(DataBuffer.class));
                })
                .onErrorResume(ex -> {
                    GatewayErrorResponse errorResponse;
                    response.getHeaders().setContentType(MediaType.APPLICATION_JSON);
                    if (isResponseTimeout(ex)) {
                        outcome.set(RequestOutcome.TIMEOUT);
                        response.setStatusCode(HttpStatus.GATEWAY_TIMEOUT);
                        errorResponse = new GatewayErrorResponse(504, "Request has timed out", "GATEWAY_TIMEOUT", requestId.toString());
                    }
                    else {
                        response.setStatusCode(HttpStatus.BAD_GATEWAY);
                        errorResponse = new GatewayErrorResponse(502, "An error occurred from the server side while processing the request", "BAD_GATEWAY", requestId.toString());
                    }
                    byte[] bytes = jsonMapper.writeValueAsBytes(errorResponse);
                    DataBuffer buffer = response.bufferFactory().wrap(bytes);
                    return response.writeWith(Mono.just(buffer));
                })
                .doFinally(signalType -> {
                    Duration latency = Duration.ofNanos(System.nanoTime() - startNanos);
                    permit.release(latency, outcome.get());
                });
    }

    private void copyFilterHeaders(HttpHeaders headers, HttpHeaders h) {
        headers.forEach((key, values) -> {
            if (!HOP_BY_HOP_HEADERS.contains(key.toLowerCase(Locale.ROOT))) {
                h.put(key, values);
            }
        });
    }

    private boolean isResponseTimeout(Throwable ex) {
        for (Throwable t = ex; t != null; t = t.getCause()) {
            if (t instanceof TimeoutException || t instanceof ReadTimeoutException) {
                return true;
            }
        }
        return false;
    }
}
