package com.venus.core.loadshedding;

import com.venus.core.routing.PriorityTier;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.HashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertThrows;

public class AimdConfigTest {

    Map<PriorityTier, Double> validWaterMarks = Map.of(
            PriorityTier.CRITICAL, 1.0,
            PriorityTier.HIGH, 0.9,
            PriorityTier.STANDARD, 0.8,
            PriorityTier.LOW, 0.6
    );

    @Test
    void testForInvalidInputs() {
        assertThrows(
                IllegalArgumentException.class, () -> new AimdConfig(
                        -1,
                        20,
                        30,
                        0.5,
                        Duration.ofMillis(100),
                        Duration.ofMillis(100),
                        validWaterMarks
                )
        );
        assertThrows(IllegalArgumentException.class, () -> new AimdConfig(
                0,
                5,
                30,
                0.5,
                Duration.ofMillis(100),
                Duration.ofMillis(100),
                validWaterMarks
                )
        );
        assertThrows(IllegalArgumentException.class, () -> new AimdConfig(
                        10,
                        11,
                        30,
                        0.5,
                        Duration.ofMillis(100),
                        Duration.ofMillis(100),
                        validWaterMarks
                )
        );
        assertThrows(IllegalArgumentException.class, () -> new AimdConfig(
                        10,
                        5,
                        6,
                        0.5,
                        Duration.ofMillis(100),
                        Duration.ofMillis(100),
                        validWaterMarks
                )
        );
        assertThrows(IllegalArgumentException.class, () -> new AimdConfig(
                        10,
                        5,
                        4,
                        0.5,
                        Duration.ofMillis(100),
                        Duration.ofMillis(100),
                        validWaterMarks
                )
        );
        assertThrows(IllegalArgumentException.class, () -> new AimdConfig(
                        10,
                        5,
                        30,
                        0.0,
                        Duration.ofMillis(100),
                        Duration.ofMillis(100),
                        validWaterMarks
                )
        );
        assertThrows(IllegalArgumentException.class, () -> new AimdConfig(
                        10,
                        5,
                        30,
                        1.0,
                        Duration.ofMillis(100),
                        Duration.ofMillis(100),
                        validWaterMarks
                )
        );
        assertThrows(IllegalArgumentException.class, () -> new AimdConfig(
                        10,
                        5,
                        30,
                        0.5,
                        null,
                        Duration.ofMillis(100),
                        validWaterMarks
                )
        );
        assertThrows(IllegalArgumentException.class, () -> new AimdConfig(
                        10,
                        5,
                        30,
                        0.5,
                        Duration.ofMillis(0),
                        Duration.ofMillis(100),
                        validWaterMarks
                )
        );
        assertThrows(IllegalArgumentException.class, () -> new AimdConfig(
                        10,
                        5,
                        30,
                        0.5,
                        Duration.ofMillis(-1),
                        Duration.ofMillis(100),
                        validWaterMarks
                )
        );
        assertThrows(IllegalArgumentException.class, () -> new AimdConfig(
                        10,
                        5,
                        30,
                        0.5,
                        Duration.ofMillis(100),
                        null,
                        validWaterMarks
                )
        );
        assertThrows(IllegalArgumentException.class, () -> new AimdConfig(
                        10,
                        5,
                        30,
                        0.5,
                        Duration.ofMillis(100),
                        Duration.ofMillis(0),
                        validWaterMarks
                )
        );
        assertThrows(IllegalArgumentException.class, () -> new AimdConfig(
                        10,
                        5,
                        30,
                        0.5,
                        Duration.ofMillis(100),
                        Duration.ofMillis(-1),
                        validWaterMarks
                )
        );
        assertThrows(IllegalArgumentException.class, () -> new AimdConfig(
                        10,
                        5,
                        30,
                        0.5,
                        Duration.ofMillis(100),
                        Duration.ofMillis(100),
                null
                )
        );
        assertThrows(IllegalArgumentException.class, () -> new AimdConfig(
                        10,
                        5,
                        30,
                        0.5,
                        Duration.ofMillis(100),
                        Duration.ofMillis(100),
                        Map.of(
                                PriorityTier.CRITICAL, 1.0,
                                PriorityTier.HIGH, 0.9,
                                PriorityTier.STANDARD, 0.8
                        )
                )
        );
        Map<PriorityTier, Double> invalidWaterMarks = new HashMap<>();
        invalidWaterMarks.put(PriorityTier.CRITICAL, 1.0);
        invalidWaterMarks.put(PriorityTier.HIGH, 0.9);
        invalidWaterMarks.put(PriorityTier.STANDARD, null);
        invalidWaterMarks.put(PriorityTier.LOW, 1.0);
        assertThrows(IllegalArgumentException.class, () -> new AimdConfig(
                        10,
                        5,
                        30,
                        0.5,
                        Duration.ofMillis(100),
                        Duration.ofMillis(100),
                        invalidWaterMarks
                )
        );
    }
}