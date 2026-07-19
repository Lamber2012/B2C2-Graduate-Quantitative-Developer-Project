package com.b2c2.challenge.config;

import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class IndicatorConfigTest {
    @Test
    void defaultsToTheRequiredFourteenPriceChanges() {
        IndicatorConfig config = IndicatorConfig.from(new String[0], Map.of());

        assertEquals(14, config.rsiPeriod());
    }

    @Test
    void commandLineOverridesEnvironment() {
        IndicatorConfig config = IndicatorConfig.from(
                new String[]{"--rsi-period=10"}, Map.of("RSI_PERIOD", "7"));

        assertEquals(10, config.rsiPeriod());
    }

    @Test
    void rejectsAValueThatIsNotAnInteger() {
        assertThrows(IllegalArgumentException.class,
                () -> IndicatorConfig.from(new String[]{"--rsi-period=fourteen"}, Map.of()));
    }

    @Test
    void rejectsNonPositivePeriod() {
        assertThrows(IllegalArgumentException.class, () -> new IndicatorConfig(0));
    }
}
