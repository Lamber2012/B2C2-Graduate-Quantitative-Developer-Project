package com.b2c2.challenge.pricing;

import com.b2c2.challenge.domain.OrderBookUpdate;
import com.b2c2.challenge.domain.PriceLevel;
import com.b2c2.challenge.domain.PriceMetric;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class VolumeWeightedMidPriceCalculatorTest {
    @Test
    void identifiesItsMetricAsVolumeWeightedMidPrice() {
        VolumeWeightedMidPriceCalculator calculator = new VolumeWeightedMidPriceCalculator(1);

        assertEquals(PriceMetric.VOLUME_WEIGHTED_MID_PRICE, calculator.metric());
    }

    @Test
    void weightsEverySelectedPriceByItsDisplayedQuantity() {
        VolumeWeightedMidPriceCalculator calculator = new VolumeWeightedMidPriceCalculator(2);
        OrderBookUpdate update = update(
                List.of(level("100", "2"), level("99", "1")),
                List.of(level("102", "3"), level("103", "4")));

        assertEquals(new BigDecimal("101.7"), calculator.calculate(update));
    }

    @Test
    void givesGreaterInfluenceToTheLevelWithGreaterQuantity() {
        VolumeWeightedMidPriceCalculator calculator = new VolumeWeightedMidPriceCalculator(1);
        OrderBookUpdate update = update(
                List.of(level("100", "1")),
                List.of(level("110", "9")));

        assertEquals(new BigDecimal("109"), calculator.calculate(update));
    }

    @Test
    void ignoresLevelsDeeperThanConfiguredN() {
        VolumeWeightedMidPriceCalculator calculator = new VolumeWeightedMidPriceCalculator(1);
        OrderBookUpdate update = update(
                List.of(level("100", "1"), level("50", "1000")),
                List.of(level("102", "1"), level("200", "1000")));

        assertEquals(new BigDecimal("101"), calculator.calculate(update));
    }

    @Test
    void usesDecimal128ForARepeatingDecimalResult() {
        VolumeWeightedMidPriceCalculator calculator = new VolumeWeightedMidPriceCalculator(1);
        OrderBookUpdate update = update(
                List.of(level("100", "1")),
                List.of(level("101", "2")));

        assertEquals(
                new BigDecimal("100.6666666666666666666666666666667"),
                calculator.calculate(update));
    }

    @Test
    void rejectsNonPositiveConfiguredLevelCount() {
        assertThrows(IllegalArgumentException.class,
                () -> new VolumeWeightedMidPriceCalculator(0));
    }

    @Test
    void rejectsInsufficientBidLevelsBeforeCalculating() {
        VolumeWeightedMidPriceCalculator calculator = new VolumeWeightedMidPriceCalculator(2);
        OrderBookUpdate update = update(
                List.of(level("100", "1")),
                List.of(level("102", "1"), level("103", "1")));

        IllegalArgumentException exception = assertThrows(
                IllegalArgumentException.class, () -> calculator.calculate(update));

        assertEquals(
                "Cannot calculate volume-weighted mid price: requires 2 bid levels but received 1",
                exception.getMessage());
    }

    @Test
    void rejectsInsufficientAskLevelsBeforeCalculating() {
        VolumeWeightedMidPriceCalculator calculator = new VolumeWeightedMidPriceCalculator(2);
        OrderBookUpdate update = update(
                List.of(level("100", "1"), level("99", "1")),
                List.of(level("102", "1")));

        IllegalArgumentException exception = assertThrows(
                IllegalArgumentException.class, () -> calculator.calculate(update));

        assertEquals(
                "Cannot calculate volume-weighted mid price: requires 2 ask levels but received 1",
                exception.getMessage());
    }

    @Test
    void rejectsZeroTotalQuantityBeforeDivision() {
        VolumeWeightedMidPriceCalculator calculator = new VolumeWeightedMidPriceCalculator(1);
        OrderBookUpdate update = update(
                List.of(level("100", "0")),
                List.of(level("102", "0")));

        IllegalArgumentException exception = assertThrows(
                IllegalArgumentException.class, () -> calculator.calculate(update));

        assertEquals(
                "Cannot calculate volume-weighted mid price: total quantity is zero",
                exception.getMessage());
    }

    private static OrderBookUpdate update(List<PriceLevel> bids, List<PriceLevel> asks) {
        return new OrderBookUpdate("BTCUSDT", 42L, bids, asks);
    }

    private static PriceLevel level(String price, String quantity) {
        return new PriceLevel(new BigDecimal(price), new BigDecimal(quantity));
    }
}
