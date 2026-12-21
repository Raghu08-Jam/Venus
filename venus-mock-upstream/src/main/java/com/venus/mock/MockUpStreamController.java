package com.venus.mock;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;
import reactor.core.publisher.Mono;

import java.time.Duration;
import java.util.concurrent.atomic.AtomicReference;

@RestController
public class MockUpStreamController {

    private final AtomicReference<ChaosConfig> config = new AtomicReference<>(new ChaosConfig(0, false));

    private Mono<ResponseEntity<MockUpStreamResponse>> simulateResponse(String endpoint) {
        ChaosConfig chaosConfig = config.get();
        boolean forceError = chaosConfig.forceError();
        long delayMS = chaosConfig.delayMS();
        if (forceError) {
            if (delayMS > 0) {
                return Mono.delay(Duration.ofMillis(delayMS))
                        .thenReturn(ResponseEntity.status(500).body(new MockUpStreamResponse(endpoint, "delayed error")));
            }
            return Mono.just(ResponseEntity.status(500).body(new MockUpStreamResponse(endpoint, "instant error")));
        }
        if  (delayMS > 0) {
            return Mono.delay(Duration.ofMillis(delayMS))
                    .thenReturn(ResponseEntity.ok(new MockUpStreamResponse(endpoint, "delayed success")));
        } else {
            return Mono.just(ResponseEntity.ok(new MockUpStreamResponse(endpoint, "instant success")));
        }
    }

    @GetMapping("/admin/chaos")
    public Mono<ChaosConfig> getConfig() {
        return Mono.just(config.get());
    }

    @PostMapping("/admin/chaos")
    public Mono<ChaosConfig> setConfig(@RequestBody ChaosConfig newConfig) {
        config.set(newConfig);
        return Mono.just(newConfig);
    }

    @PostMapping("/checkout")
    public Mono<ResponseEntity<MockUpStreamResponse>> checkout() {
        return simulateResponse("/checkout");
    }

    @PostMapping("/login")
    public Mono<ResponseEntity<MockUpStreamResponse>> login() {
        return simulateResponse("/login");
    }

    @GetMapping("/resource")
    public Mono<ResponseEntity<MockUpStreamResponse>> getResource() {
        return simulateResponse("/resource");
    }

    @PostMapping("/resource")
    public Mono<ResponseEntity<MockUpStreamResponse>> postResource() {
        return simulateResponse("/resource");
    }

    @GetMapping("/recommendations")
    public Mono<ResponseEntity<MockUpStreamResponse>> getRecommendations() {
        return simulateResponse("/recommendations");
    }

}