package com.b2c2.challenge.pricing;

import com.b2c2.challenge.domain.OrderBookUpdate;
import com.b2c2.challenge.domain.PriceLevel;
import com.b2c2.challenge.domain.PriceMetric;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class MidPriceCalculatorTest {
    private final MidPriceCalculator calculator = new MidPriceCalculator();

    @Test
    void identifiesItsMetricAsMidPrice() {
        assertEquals(PriceMetric.MID_PRICE, calculator.metric());
    }

    @Test
    void calculatesArithmeticMeanOfBestBidAndBestAsk() {
        OrderBookUpdate update = update(
                List.of(level("100.00")),
                List.of(level("102.00")));

        assertEquals(new BigDecimal("101.00"), calculator.calculate(update));
    }

    @Test
    void retainsTheAdditionalDecimalPlaceWithoutRounding() {
        OrderBookUpdate update = update(
                List.of(level("100.00")),
                List.of(level("100.01")));

        assertEquals(new BigDecimal("100.005"), calculator.calculate(update));
    }

    @Test
    void usesOnlyTheFirstLevelOnEachSide() {
        OrderBookUpdate update = update(
                List.of(level("100.00"), level("99.00")),
                List.of(level("102.00"), level("103.00")));

        assertEquals(new BigDecimal("101.00"), calculator.calculate(update));
    }

    @Test
    void rejectsAnEmptyBidSideBeforeCalculating() {
        OrderBookUpdate update = update(List.of(), List.of(level("102.00")));

        IllegalArgumentException exception = assertThrows(
                IllegalArgumentException.class, () -> calculator.calculate(update));

        assertEquals("Cannot calculate mid price: bid side is empty", exception.getMessage());
    }

    @Test
    void rejectsAnEmptyAskSideBeforeCalculating() {
        OrderBookUpdate update = update(List.of(level("100.00")), List.of());

        IllegalArgumentException exception = assertThrows(
                IllegalArgumentException.class, () -> calculator.calculate(update));

        assertEquals("Cannot calculate mid price: ask side is empty", exception.getMessage());
    }

    private static OrderBookUpdate update(List<PriceLevel> bids, List<PriceLevel> asks) {
        return new OrderBookUpdate("BTCUSDT", 42L, bids, asks);
    }

    private static PriceLevel level(String price) {
        return new PriceLevel(new BigDecimal(price), BigDecimal.ONE);
    }
}
