package com.b2c2.challenge.processing;

import com.b2c2.challenge.domain.CalculatedPrice;
import com.b2c2.challenge.domain.OrderBookUpdate;
import com.b2c2.challenge.domain.PriceLevel;
import com.b2c2.challenge.domain.PriceMetric;
import com.b2c2.challenge.pricing.MidPriceCalculator;
import com.b2c2.challenge.pricing.OrderBookPriceCalculator;
import com.b2c2.challenge.pricing.VolumeWeightedMidPriceCalculator;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class OrderBookPriceProcessorTest {
    @Test
    void publishesEachConfiguredPriceMetricInCalculatorOrder() {
        List<CalculatedPrice> results = new ArrayList<>();
        OrderBookPriceProcessor processor = new OrderBookPriceProcessor(
                List.of(new MidPriceCalculator(), new VolumeWeightedMidPriceCalculator(1)),
                List.of(results::add));

        processor.accept(update());

        assertEquals(
                List.of(PriceMetric.MID_PRICE, PriceMetric.VOLUME_WEIGHTED_MID_PRICE),
                results.stream().map(CalculatedPrice::metric).toList());
        assertEquals(List.of(new BigDecimal("101.25"), new BigDecimal("101.25")),
                results.stream().map(CalculatedPrice::value).toList());
    }

    @Test
    void calculatesOnceAndDeliversTheContextualResultToEveryConsumer() {
        AtomicInteger calculationCount = new AtomicInteger();
        OrderBookPriceCalculator calculator = new OrderBookPriceCalculator() {
            @Override
            public PriceMetric metric() {
                return PriceMetric.MID_PRICE;
            }

            @Override
            public BigDecimal calculate(OrderBookUpdate update) {
                calculationCount.incrementAndGet();
                return new BigDecimal("101.25");
            }
        };
        List<CalculatedPrice> firstConsumerResults = new ArrayList<>();
        List<CalculatedPrice> secondConsumerResults = new ArrayList<>();
        OrderBookPriceProcessor processor = new OrderBookPriceProcessor(
                List.of(calculator),
                List.of(firstConsumerResults::add, secondConsumerResults::add));

        processor.accept(update());

        CalculatedPrice expected = new CalculatedPrice(
                "BTCUSDT", 42L, PriceMetric.MID_PRICE, new BigDecimal("101.25"));
        assertEquals(1, calculationCount.get());
        assertEquals(List.of(expected), firstConsumerResults);
        assertEquals(List.of(expected), secondConsumerResults);
    }

    @Test
    void requiresAtLeastOneCalculator() {
        assertThrows(IllegalArgumentException.class, () -> new OrderBookPriceProcessor(
                List.of(), List.of(ignored -> { })));
    }

    @Test
    void requiresAtLeastOneCalculatedPriceConsumer() {
        assertThrows(IllegalArgumentException.class, () -> new OrderBookPriceProcessor(
                List.of(new MidPriceCalculator()), List.of()));
    }

    private static OrderBookUpdate update() {
        return new OrderBookUpdate(
                "BTCUSDT",
                42L,
                List.of(new PriceLevel(new BigDecimal("100.00"), BigDecimal.ONE)),
                List.of(new PriceLevel(new BigDecimal("102.50"), BigDecimal.ONE)));
    }
}
