package com.b2c2.challenge.processing;

import com.b2c2.challenge.domain.CalculatedPrice;
import com.b2c2.challenge.domain.PriceMetric;
import com.b2c2.challenge.domain.RsiCalculation;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class RsiProcessorTest {
    @Test
    void maintainsIndependentWindowsForMidPriceAndVwmp() {
        List<RsiCalculation> results = new ArrayList<>();
        RsiProcessor processor = new RsiProcessor(2, List.of(results::add));

        processor.accept(price("BTCUSDT", 1L, PriceMetric.MID_PRICE, "100"));
        processor.accept(price("BTCUSDT", 1L, PriceMetric.VOLUME_WEIGHTED_MID_PRICE, "200"));
        processor.accept(price("BTCUSDT", 2L, PriceMetric.MID_PRICE, "110"));
        processor.accept(price("BTCUSDT", 2L, PriceMetric.VOLUME_WEIGHTED_MID_PRICE, "190"));
        processor.accept(price("BTCUSDT", 3L, PriceMetric.MID_PRICE, "120"));
        processor.accept(price("BTCUSDT", 3L, PriceMetric.VOLUME_WEIGHTED_MID_PRICE, "180"));

        assertEquals(2, results.size());
        assertEquals(PriceMetric.MID_PRICE, results.getFirst().sourceMetric());
        assertEquals(decimal("100"), results.getFirst().value());
        assertEquals(PriceMetric.VOLUME_WEIGHTED_MID_PRICE, results.getLast().sourceMetric());
        assertEquals(BigDecimal.ZERO, results.getLast().value());
        assertEquals(3L, results.getLast().lastUpdateId());
        assertEquals(2, results.getLast().period());
        assertEquals(decimal("180"), results.getLast().sourcePrice());
    }

    @Test
    void maintainsIndependentWindowsForEachSymbol() {
        List<RsiCalculation> results = new ArrayList<>();
        RsiProcessor processor = new RsiProcessor(1, List.of(results::add));

        processor.accept(price("BTCUSDT", 1L, PriceMetric.MID_PRICE, "100"));
        processor.accept(price("ETHUSDT", 1L, PriceMetric.MID_PRICE, "200"));
        processor.accept(price("BTCUSDT", 2L, PriceMetric.MID_PRICE, "110"));
        processor.accept(price("ETHUSDT", 2L, PriceMetric.MID_PRICE, "190"));

        assertEquals(List.of("BTCUSDT", "ETHUSDT"),
                results.stream().map(RsiCalculation::symbol).toList());
        assertEquals(List.of(decimal("100"), BigDecimal.ZERO),
                results.stream().map(RsiCalculation::value).toList());
    }

    @Test
    void publishesEachRsiToEveryConfiguredConsumer() {
        List<RsiCalculation> first = new ArrayList<>();
        List<RsiCalculation> second = new ArrayList<>();
        RsiProcessor processor = new RsiProcessor(1, List.of(first::add, second::add));

        processor.accept(price("BTCUSDT", 1L, PriceMetric.MID_PRICE, "100"));
        processor.accept(price("BTCUSDT", 2L, PriceMetric.MID_PRICE, "101"));

        assertEquals(first, second);
        assertEquals(1, first.size());
    }

    @Test
    void validatesPeriodAndConsumers() {
        assertThrows(IllegalArgumentException.class,
                () -> new RsiProcessor(0, List.of(ignored -> { })));
        assertThrows(IllegalArgumentException.class,
                () -> new RsiProcessor(14, List.of()));
    }

    private static CalculatedPrice price(
            String symbol,
            long updateId,
            PriceMetric metric,
            String value) {
        return new CalculatedPrice(symbol, updateId, metric, decimal(value));
    }

    private static BigDecimal decimal(String value) {
        return new BigDecimal(value);
    }
}
