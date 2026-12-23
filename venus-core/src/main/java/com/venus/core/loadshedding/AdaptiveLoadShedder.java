package com.venus.core.loadshedding;

import com.venus.core.routing.PriorityTier;

import java.time.Duration;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;

public class AdaptiveLoadShedder {

    private class SingleUsePermit implements LoadShedPermit {

        private final AtomicBoolean released = new AtomicBoolean(false);

        @Override
        public void release(Duration upstreamLatency, RequestOutcome outcome) {
            if (upstreamLatency == null) {
                throw new IllegalArgumentException("upstreamLatency must not be null");
            }
            if (upstreamLatency.isNegative()) {
                throw new IllegalArgumentException("upstreamLatency must not be negative");
            }
            if (outcome == null) {
                throw new IllegalArgumentException("outcome must not be null");
            }
            if (!released.compareAndSet(false, true)) {
                throw new IllegalStateException("Permit already released");
            }
            onRelease(upstreamLatency, outcome);
        }
    }

    private final AimdConfig config;
    private final AtomicInteger limit;
    private final AtomicInteger inFlight = new AtomicInteger(0);

    public AdaptiveLoadShedder(AimdConfig config) {
        if (config == null) {
            throw new IllegalArgumentException("Config must not be null");
        }
        this.config = config;
        this.limit = new AtomicInteger(config.initialLimit());
    }

    public LoadShedResult tryAcquire(PriorityTier tier) {
        if (tier == null) {
            throw new IllegalArgumentException("Priority tier must not be null");
        }
        while (true) {
            int currentLimit = limit.get();
            int allowed = (int)Math.floor(currentLimit * config.waterMarks().get(tier));
            int currentInFlight = inFlight.get();
            if (currentInFlight >= allowed) {
                return new LoadShedResult.Shed(currentInFlight, currentLimit, config.retryAfter());
            }
            if (inFlight.compareAndSet(currentInFlight, currentInFlight + 1)) {
                return new LoadShedResult.Admitted(currentInFlight + 1, currentLimit, new SingleUsePermit());
            }
        }
    }

    private void onRelease (Duration upstreamLatency, RequestOutcome outcome) {
        inFlight.decrementAndGet();
        boolean healthy = outcome == RequestOutcome.SUCCESS && upstreamLatency.compareTo(config.latencyThreshold()) <= 0;
        if (healthy) {
            limit.updateAndGet(current -> Math.min(config.maxLimit(), current + 1));
        } else {
            limit.updateAndGet(current -> Math.max(config.minLimit(), (int)Math.floor(current * config.backoffFactor())));
        }
    }

    public int currentLimit() {
        return limit.get();
    }

    public int inFlight() {
        return inFlight.get();
    }
}