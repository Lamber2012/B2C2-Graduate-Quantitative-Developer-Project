package com.b2c2.challenge.config;

import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class PricingConfigTest {
    @Test
    void defaultsToTheTaskOneBookDepth() {
        PricingConfig config = PricingConfig.from(new String[0], Map.of());

        assertEquals(MarketDataConfig.DEFAULT_DEPTH, config.volumeWeightedLevels());
    }

    @Test
    void commandLineOverridesEnvironment() {
        PricingConfig config = PricingConfig.from(
                new String[]{"--vwmp-levels=3"}, Map.of("VWMP_LEVELS", "2"));

        assertEquals(3, config.volumeWeightedLevels());
    }

    @Test
    void rejectsAValueThatIsNotAnInteger() {
        assertThrows(IllegalArgumentException.class,
                () -> PricingConfig.from(new String[]{"--vwmp-levels=three"}, Map.of()));
    }

    @Test
    void rejectsNonPositiveLevelCount() {
        assertThrows(IllegalArgumentException.class, () -> new PricingConfig(0));
    }

    @Test
    void rejectsLevelCountGreaterThanTheLiveBookDepth() {
        PricingConfig config = new PricingConfig(6);

        IllegalArgumentException exception = assertThrows(
                IllegalArgumentException.class, () -> config.validateAvailableDepth(5));

        assertEquals(
                "volumeWeightedLevels must not exceed live market depth 5",
                exception.getMessage());
    }
}
