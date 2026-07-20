package com.b2c2.challenge.processing;

import com.b2c2.challenge.domain.OrderSide;
import com.b2c2.challenge.domain.PriceMetric;
import com.b2c2.challenge.domain.RsiCalculation;
import com.b2c2.challenge.domain.TradingOrder;
import com.b2c2.challenge.strategy.TradingStrategy;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class TradingStrategyProcessorTest {
    @Test
    void evaluatesOnceAndDeliversTheOrderToEveryConsumer() {
        AtomicInteger evaluations = new AtomicInteger();
        TradingOrder expected = order();
        TradingStrategy strategy = ignored -> {
            evaluations.incrementAndGet();
            return Optional.of(expected);
        };
        List<TradingOrder> first = new ArrayList<>();
        List<TradingOrder> second = new ArrayList<>();
        TradingStrategyProcessor processor = new TradingStrategyProcessor(
                strategy, List.of(first::add, second::add));

        processor.accept(rsi());

        assertEquals(1, evaluations.get());
        assertEquals(List.of(expected), first);
        assertEquals(first, second);
    }

    @Test
    void publishesNothingWhenTheStrategyProducesNoOrder() {
        List<TradingOrder> results = new ArrayList<>();
        TradingStrategyProcessor processor = new TradingStrategyProcessor(
                ignored -> Optional.empty(), List.of(results::add));

        processor.accept(rsi());

        assertEquals(List.of(), results);
    }

    @Test
    void requiresAValidStrategyAndAtLeastOneConsumer() {
        assertThrows(NullPointerException.class,
                () -> new TradingStrategyProcessor(null, List.of(ignored -> { })));
        assertThrows(IllegalArgumentException.class,
                () -> new TradingStrategyProcessor(ignored -> Optional.empty(), List.of()));
    }

    @Test
    void rejectsNullRsiBeforeEvaluatingTheStrategy() {
        AtomicInteger evaluations = new AtomicInteger();
        TradingStrategyProcessor processor = new TradingStrategyProcessor(
                ignored -> {
                    evaluations.incrementAndGet();
                    return Optional.empty();
                },
                List.of(ignored -> { }));

        assertThrows(NullPointerException.class, () -> processor.accept(null));
        assertEquals(0, evaluations.get());
    }

    private static RsiCalculation rsi() {
        return new RsiCalculation(
                "BTCUSDT", 42L, PriceMetric.MID_PRICE, 14, decimal("1000"), decimal("20"));
    }

    private static TradingOrder order() {
        return new TradingOrder(
                "BTCUSDT",
                42L,
                OrderSide.BUY,
                BigDecimal.ONE,
                "BTC",
                decimal("1000"),
                "USDT",
                PriceMetric.MID_PRICE,
                decimal("20"));
    }

    private static BigDecimal decimal(String value) {
        return new BigDecimal(value);
    }
}
