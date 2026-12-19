package com.venus.core.loadshedding;

import java.time.Duration;

public interface LoadShedPermit {
    void release(Duration upstreamLatency, RequestOutcome outcome);
}
