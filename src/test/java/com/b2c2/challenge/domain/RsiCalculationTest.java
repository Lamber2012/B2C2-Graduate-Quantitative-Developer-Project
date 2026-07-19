package com.b2c2.challenge.domain;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class RsiCalculationTest {
    @Test
    void normalizesSymbolAndAcceptsInclusiveBounds() {
        RsiCalculation zero = calculation("btcusdt", "0", 14);
        RsiCalculation oneHundred = calculation("btcusdt", "100", 14);

        assertEquals("BTCUSDT", zero.symbol());
        assertEquals(new BigDecimal("100"), oneHundred.value());
    }

    @Test
    void rejectsRsiBelowZero() {
        assertThrows(IllegalArgumentException.class,
                () -> calculation("BTCUSDT", "-0.01", 14));
    }

    @Test
    void rejectsRsiAboveOneHundred() {
        assertThrows(IllegalArgumentException.class,
                () -> calculation("BTCUSDT", "100.01", 14));
    }

    @Test
    void rejectsNonPositivePeriod() {
        assertThrows(IllegalArgumentException.class,
                () -> calculation("BTCUSDT", "50", 0));
    }

    private static RsiCalculation calculation(String symbol, String value, int period) {
        return new RsiCalculation(
                symbol, 42L, PriceMetric.MID_PRICE, period, new BigDecimal(value));
    }
}
