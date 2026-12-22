package com.venus.gateway.config;

import com.venus.core.fingerprint.ClientFingerprintGenerator;
import com.venus.core.fingerprint.FingerprintType;
import com.venus.core.loadshedding.AdaptiveLoadShedder;
import com.venus.core.loadshedding.AimdConfig;
import com.venus.core.pipeline.GatewayPipeline;
import com.venus.core.ratelimit.RateLimitPolicy;
import com.venus.core.ratelimit.RateLimitPolicyResolver;
import com.venus.core.ratelimit.RateLimiter;
import com.venus.core.routing.RouteMatcher;
import io.netty.channel.ChannelOption;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.reactive.ReactorClientHttpConnector;
import org.springframework.web.reactive.function.client.WebClient;
import reactor.netty.http.client.HttpClient;
import reactor.netty.resources.ConnectionProvider;

import java.time.Duration;
import java.util.List;
import java.util.Map;

@Configuration
public class VenusGatewayConfig {

    @Bean
    public RouteMatcher routeMatcher(VenusProperties properties) {
        return new RouteMatcher(properties.routes());
    }

    @Bean
    public ClientFingerprintGenerator clientFingerprintGenerator() {
        return new ClientFingerprintGenerator();
    }

    @Bean
    public RateLimitPolicyResolver rateLimitPolicyResolver() {
        return new RateLimitPolicyResolver(List.of(), Map.of(
                FingerprintType.AUTHENTICATED, new RateLimitPolicy("default", FingerprintType.AUTHENTICATED, 50, Duration.ofSeconds(60)),
                FingerprintType.ANONYMOUS_COMPOSITE, new RateLimitPolicy("default", FingerprintType.ANONYMOUS_COMPOSITE, 5, Duration.ofSeconds(60))
        ));
    }

    @Bean
    public RateLimiter rateLimiter() {
        return new NoOpRateLimiter();
    }

    @Bean
    public AdaptiveLoadShedder adaptiveLoadShedder(VenusProperties properties) {
        AimdConfig config = new AimdConfig(
                properties.config().initialLimit(),
                properties.config().minLimit(),
                properties.config().maxLimit(),
                properties.config().backoffFactor(),
                properties.config().latencyThreshold(),
                properties.config().retryAfter());
        return new AdaptiveLoadShedder(config);
    }

    @Bean
    public GatewayPipeline gatewayPipeline(
            RouteMatcher routeMatcher,
            ClientFingerprintGenerator fingerprintGenerator,
            RateLimitPolicyResolver rateLimitPolicyResolver,
            RateLimiter rateLimiter,
            AdaptiveLoadShedder adaptiveLoadShedder) {
        return new GatewayPipeline(routeMatcher,
                fingerprintGenerator,
                rateLimitPolicyResolver,
                rateLimiter,
                adaptiveLoadShedder);
    }

    @Bean
    public WebClient webClient(VenusProperties properties) {
        ConnectionProvider provider = ConnectionProvider.builder("venus-upstream")
                .maxConnections(properties.proxy().maxConnections())
                .pendingAcquireTimeout(properties.proxy().pendingAcquireTimeout())
                .maxIdleTime(properties.proxy().maxIdleTime())
                .maxLifeTime(properties.proxy().maxLifeTime())
                .build();

        HttpClient httpClient = HttpClient.create(provider)
                .option(ChannelOption.CONNECT_TIMEOUT_MILLIS, Math.toIntExact(properties.proxy().connectionTimeout().toMillis()))
                .responseTimeout(properties.proxy().responseTimeout())
                .followRedirect(false);

        return WebClient.builder()
                .clientConnector(new ReactorClientHttpConnector(httpClient))
                .build();
    }
}
