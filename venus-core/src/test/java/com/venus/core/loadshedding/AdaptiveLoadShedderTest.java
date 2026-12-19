package com.venus.core.loadshedding;

import com.venus.core.routing.PriorityTier;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

public class AdaptiveLoadShedderTest {

    AdaptiveLoadShedder adaptiveLoadShedder;
    AimdConfig config = new AimdConfig(
            10,
            5,
            15,
            0.5,
            Duration.ofMillis(50),
            Duration.ofSeconds(30),
            Map.of(
                    PriorityTier.CRITICAL, 1.0,
                    PriorityTier.HIGH, 0.9,
                    PriorityTier.STANDARD, 0.8,
                    PriorityTier.LOW, 0.6
            )
    );

    @Test
    void testForNullConfig() {
        assertThrows(IllegalArgumentException.class, () -> {
            adaptiveLoadShedder = new AdaptiveLoadShedder(null);
        });
    }

    @Test
    void testForTryAcquire() {

        adaptiveLoadShedder = new AdaptiveLoadShedder(config);
        assertThrows(IllegalArgumentException.class, () -> adaptiveLoadShedder.tryAcquire(null));

        //choosing the tier as STANDARD
        LoadShedResult result = adaptiveLoadShedder.tryAcquire(PriorityTier.STANDARD);
        assertEquals(LoadShedResult.Admitted.class, result.getClass());
        assertEquals(1, ((LoadShedResult.Admitted) result).inFlight());
        assertEquals(10, ((LoadShedResult.Admitted) result).limit());

        //the admit was successful, the inFlight should have gone up by 1 as well
        assertEquals(1, adaptiveLoadShedder.inFlight());

        //releasing the permit will increase the limit by 1 since its a successful request and the inFlight will go down by 1
        ((LoadShedResult.Admitted) result).permit().release(Duration.ofMillis(10), RequestOutcome.SUCCESS);
        assertEquals(11, adaptiveLoadShedder.currentLimit());
        assertEquals(0, adaptiveLoadShedder.inFlight());

        //releasing the permit again should not proceed
        assertThrows(IllegalStateException.class, () -> ((LoadShedResult.Admitted) result).permit().release(Duration.ofMillis(10), RequestOutcome.SUCCESS));

        //now the limit is 11, inFlight is 0
        //sending again a standard tier request
        LoadShedResult oneAllowedStandard = adaptiveLoadShedder.tryAcquire(PriorityTier.STANDARD);
        assertEquals(LoadShedResult.Admitted.class, oneAllowedStandard.getClass());
        assertEquals(1, ((LoadShedResult.Admitted) oneAllowedStandard).inFlight());

        //2nd standard tier request should be allowed as well since the limit is 11 and the water mark for standard is 0.8, so 11 * 0.8 = 8.8, which means we can have up to 8 in flight requests for standard tier
        LoadShedResult twoAllowedStandard = adaptiveLoadShedder.tryAcquire(PriorityTier.STANDARD);
        assertEquals(LoadShedResult.Admitted.class, twoAllowedStandard.getClass());
        assertEquals(2, ((LoadShedResult.Admitted) twoAllowedStandard).inFlight());

        //sending critical now
        LoadShedResult threeAllowedCritical = adaptiveLoadShedder.tryAcquire(PriorityTier.CRITICAL);
        assertEquals(LoadShedResult.Admitted.class, threeAllowedCritical.getClass());
        assertEquals(3, ((LoadShedResult.Admitted) threeAllowedCritical).inFlight());

        //sending high now
        LoadShedResult fourAllowedHigh = adaptiveLoadShedder.tryAcquire(PriorityTier.HIGH);
        assertEquals(LoadShedResult.Admitted.class, fourAllowedHigh.getClass());
        assertEquals(4, ((LoadShedResult.Admitted) fourAllowedHigh).inFlight());

        //releasing the threeAllowedCritical with upstreamTime more than threshold and outcome as SUCCESS, should reduce the limit by backoff factor and inFlight should go down by 1
        ((LoadShedResult.Admitted) threeAllowedCritical).permit().release(Duration.ofMillis(100), RequestOutcome.SUCCESS);
        assertEquals(5, adaptiveLoadShedder.currentLimit());
        assertEquals(3, adaptiveLoadShedder.inFlight());

        //releasing the twoAllowedStandard with upstreamTime less than threshold and outcome as FAILURE, should reduce the limit by backoff factor and inFlight should go down by 1
        ((LoadShedResult.Admitted) twoAllowedStandard).permit().release(Duration.ofMillis(10), RequestOutcome.ERROR);
        //limit cant go down the minimum limit which is 5 in this case
        assertEquals(5, adaptiveLoadShedder.currentLimit());
        assertEquals(2, adaptiveLoadShedder.inFlight());

        //filling all the requests with critical and trying to send a low tier request at end when there is only inflight is off limit by 1
        LoadShedResult fiveAllowedCritical = adaptiveLoadShedder.tryAcquire(PriorityTier.CRITICAL); //flight 3, limit 5
        assertEquals(LoadShedResult.Admitted.class, fiveAllowedCritical.getClass());
        assertEquals(3, ((LoadShedResult.Admitted) fiveAllowedCritical).inFlight());

        LoadShedResult sixAllowedCritical = adaptiveLoadShedder.tryAcquire(PriorityTier.CRITICAL); //flight 4, limit 5
        assertEquals(LoadShedResult.Admitted.class, sixAllowedCritical.getClass());
        assertEquals(4, ((LoadShedResult.Admitted) sixAllowedCritical).inFlight());

        LoadShedResult sevenShedLow = adaptiveLoadShedder.tryAcquire(PriorityTier.LOW); //flight 4, limit 5, low tier water mark is 0.6, so allowed inflight for low is 5 * 0.6 = 3, so this should be shed
        assertEquals(LoadShedResult.Shed.class, sevenShedLow.getClass());
        assertEquals(4, ((LoadShedResult.Shed) sevenShedLow).inFlight());

        //check for standard, high and critical as well but only critical is allowed since, for standard allowed is floor(0.8 * 5) = 4 >= flight(4), for high allowed is floor(0.9 * 5) = 4 which is >= flight(4), for critical allowed is floor(1.0 * 5) = 5 < flight, so only critical should be allowed
        LoadShedResult shedHigh = adaptiveLoadShedder.tryAcquire(PriorityTier.HIGH);
        assertEquals(LoadShedResult.Shed.class, shedHigh.getClass());
        assertEquals(4, ((LoadShedResult.Shed) shedHigh).inFlight());
        LoadShedResult shedStandard = adaptiveLoadShedder.tryAcquire(PriorityTier.STANDARD);
        assertEquals(LoadShedResult.Shed.class, shedStandard.getClass());
        assertEquals(4, ((LoadShedResult.Shed) shedStandard).inFlight());
        LoadShedResult allowedCritical = adaptiveLoadShedder.tryAcquire(PriorityTier.CRITICAL);
        assertEquals(LoadShedResult.Admitted.class, allowedCritical.getClass());
        assertEquals(5, ((LoadShedResult.Admitted) allowedCritical).inFlight());

    }
}
