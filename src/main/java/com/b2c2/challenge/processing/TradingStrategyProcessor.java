package com.b2c2.challenge.processing;

import com.b2c2.challenge.domain.RsiCalculation;
import com.b2c2.challenge.domain.TradingOrder;
import com.b2c2.challenge.strategy.TradingStrategy;

import java.util.List;
import java.util.Objects;
import java.util.function.Consumer;

/** Evaluates each RSI result once and distributes any generated order. */
public final class TradingStrategyProcessor implements Consumer<RsiCalculation> {
    private final TradingStrategy strategy;
    private final List<Consumer<TradingOrder>> consumers;

    public TradingStrategyProcessor(
            TradingStrategy strategy,
            List<Consumer<TradingOrder>> consumers) {
        this.strategy = Objects.requireNonNull(strategy, "strategy must not be null");
        Objects.requireNonNull(consumers, "order consumers must not be null");
        if (consumers.isEmpty()) {
            throw new IllegalArgumentException("at least one order consumer is required");
        }
        consumers.forEach(consumer -> Objects.requireNonNull(
                consumer, "order consumer must not be null"));
        this.consumers = List.copyOf(consumers);
    }

    @Override
    public void accept(RsiCalculation rsi) {
        Objects.requireNonNull(rsi, "rsi must not be null");
        strategy.evaluate(rsi).ifPresent(order ->
                consumers.forEach(consumer -> consumer.accept(order)));
    }
}
