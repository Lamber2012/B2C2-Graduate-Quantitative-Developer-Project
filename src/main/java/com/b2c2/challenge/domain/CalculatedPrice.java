package com.b2c2.challenge.domain;

import java.math.BigDecimal;
import java.util.Locale;
import java.util.Objects;

/** An immutable price calculation tied to the order-book update that produced it. */
public record CalculatedPrice(
        String symbol,
        long lastUpdateId,
        PriceMetric metric,
        BigDecimal value) {

    public CalculatedPrice {
        Objects.requireNonNull(symbol, "symbol must not be null");
        Objects.requireNonNull(metric, "metric must not be null");
        Objects.requireNonNull(value, "value must not be null");
        if (symbol.isBlank()) {
            throw new IllegalArgumentException("symbol must not be blank");
        }
        if (lastUpdateId < 0) {
            throw new IllegalArgumentException("lastUpdateId must not be negative");
        }
        if (value.signum() <= 0) {
            throw new IllegalArgumentException("calculated price must be positive");
        }
        symbol = symbol.toUpperCase(Locale.ROOT);
    }
}
