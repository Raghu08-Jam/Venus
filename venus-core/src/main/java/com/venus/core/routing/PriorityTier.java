package com.venus.core.routing;

public enum PriorityTier {

    CRITICAL(1),
    HIGH(2),
    STANDARD(3),
    LOW(4);

    private final int priority;

    PriorityTier(int priority) {
        this.priority = priority;
    }

    public int getPriority() {
        return priority;
    }

    public boolean isHigherPriorityThan(PriorityTier other) {
        return this.priority < other.priority;
    }

}
