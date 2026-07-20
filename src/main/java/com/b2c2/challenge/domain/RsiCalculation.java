package com.b2c2.challenge.domain;

import java.math.BigDecimal;
import java.util.Locale;
import java.util.Objects;

/** An RSI value tied to its source price stream and order-book update. */
public record RsiCalculation(
        String symbol,
        long lastUpdateId,
        PriceMetric sourceMetric,
        int period,
        BigDecimal sourcePrice,
        BigDecimal value) {

    private static final BigDecimal MAXIMUM_RSI = BigDecimal.valueOf(100);

    public RsiCalculation {
        Objects.requireNonNull(symbol, "symbol must not be null");
        Objects.requireNonNull(sourceMetric, "sourceMetric must not be null");
        Objects.requireNonNull(sourcePrice, "sourcePrice must not be null");
        Objects.requireNonNull(value, "value must not be null");
        if (symbol.isBlank()) {
            throw new IllegalArgumentException("symbol must not be blank");
        }
        if (lastUpdateId < 0) {
            throw new IllegalArgumentException("lastUpdateId must not be negative");
        }
        if (period <= 0) {
            throw new IllegalArgumentException("period must be positive");
        }
        if (sourcePrice.signum() <= 0) {
            throw new IllegalArgumentException("sourcePrice must be positive");
        }
        if (value.signum() < 0 || value.compareTo(MAXIMUM_RSI) > 0) {
            throw new IllegalArgumentException("RSI must be between 0 and 100 inclusive");
        }
        symbol = symbol.toUpperCase(Locale.ROOT);
    }
}
