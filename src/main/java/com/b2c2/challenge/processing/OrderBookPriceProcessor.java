package com.b2c2.challenge.processing;

import com.b2c2.challenge.domain.CalculatedPrice;
import com.b2c2.challenge.domain.OrderBookUpdate;
import com.b2c2.challenge.pricing.OrderBookPriceCalculator;

import java.math.BigDecimal;
import java.util.List;
import java.util.Objects;
import java.util.function.Consumer;

/** Calculates each configured price once and distributes the contextual result. */
public final class OrderBookPriceProcessor implements Consumer<OrderBookUpdate> {
    private final List<OrderBookPriceCalculator> calculators;
    private final List<Consumer<CalculatedPrice>> consumers;

    public OrderBookPriceProcessor(
            List<OrderBookPriceCalculator> calculators,
            List<Consumer<CalculatedPrice>> consumers) {
        this.calculators = requireNonEmptyCopy(calculators, "calculator");
        this.consumers = requireNonEmptyCopy(consumers, "calculated-price consumer");
    }

    @Override
    public void accept(OrderBookUpdate update) {
        Objects.requireNonNull(update, "update must not be null");
        for (OrderBookPriceCalculator calculator : calculators) {
            BigDecimal value = Objects.requireNonNull(
                    calculator.calculate(update), "calculator result must not be null");
            CalculatedPrice result = new CalculatedPrice(
                    update.symbol(), update.lastUpdateId(), calculator.metric(), value);
            consumers.forEach(consumer -> consumer.accept(result));
        }
    }

    private static <T> List<T> requireNonEmptyCopy(List<T> values, String description) {
        Objects.requireNonNull(values, description + "s must not be null");
        if (values.isEmpty()) {
            throw new IllegalArgumentException("at least one " + description + " is required");
        }
        List<T> copy = List.copyOf(values);
        copy.forEach(value -> Objects.requireNonNull(value, description + " must not be null"));
        return copy;
    }
}
