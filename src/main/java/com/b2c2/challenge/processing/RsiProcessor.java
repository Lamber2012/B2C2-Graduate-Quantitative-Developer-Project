package com.b2c2.challenge.processing;

import com.b2c2.challenge.domain.CalculatedPrice;
import com.b2c2.challenge.domain.PriceMetric;
import com.b2c2.challenge.domain.RsiCalculation;
import com.b2c2.challenge.indicator.RsiCalculator;

import java.math.BigDecimal;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Consumer;

/** Maintains independent RSI state for every symbol and calculated-price metric. */
public final class RsiProcessor implements Consumer<CalculatedPrice> {
    private final int period;
    private final List<Consumer<RsiCalculation>> consumers;
    private final Map<PriceStreamKey, RsiCalculator> calculators = new HashMap<>();

    public RsiProcessor(int period, List<Consumer<RsiCalculation>> consumers) {
        if (period <= 0) {
            throw new IllegalArgumentException("period must be positive");
        }
        Objects.requireNonNull(consumers, "consumers must not be null");
        if (consumers.isEmpty()) {
            throw new IllegalArgumentException("at least one RSI consumer is required");
        }
        consumers.forEach(consumer -> Objects.requireNonNull(consumer, "consumer must not be null"));
        this.period = period;
        this.consumers = List.copyOf(consumers);
    }

    @Override
    public void accept(CalculatedPrice calculatedPrice) {
        Objects.requireNonNull(calculatedPrice, "calculatedPrice must not be null");
        PriceStreamKey key = new PriceStreamKey(
                calculatedPrice.symbol(), calculatedPrice.metric());
        RsiCalculator calculator = calculators.computeIfAbsent(
                key, ignored -> new RsiCalculator(period));
        calculator.addPrice(calculatedPrice.value()).ifPresent(value ->
                publish(calculatedPrice, value));
    }

    private void publish(CalculatedPrice calculatedPrice, BigDecimal value) {
        RsiCalculation result = new RsiCalculation(
                calculatedPrice.symbol(),
                calculatedPrice.lastUpdateId(),
                calculatedPrice.metric(),
                period,
                calculatedPrice.value(),
                value);
        consumers.forEach(consumer -> consumer.accept(result));
    }

    private record PriceStreamKey(String symbol, PriceMetric metric) {
    }
}
