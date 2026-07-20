package com.b2c2.challenge.domain;

import java.math.BigDecimal;
import java.util.Locale;
import java.util.Objects;

/** Immutable Task 7 order instruction with its triggering market context. */
public record TradingOrder(
        String symbol,
        long sourceUpdateId,
        OrderSide side,
        BigDecimal quantity,
        String baseAsset,
        BigDecimal price,
        String quoteAsset,
        PriceMetric sourceMetric,
        BigDecimal triggeringRsi) {

    private static final BigDecimal MAXIMUM_RSI = BigDecimal.valueOf(100);

    public TradingOrder {
        Objects.requireNonNull(symbol, "symbol must not be null");
        Objects.requireNonNull(side, "side must not be null");
        Objects.requireNonNull(quantity, "quantity must not be null");
        Objects.requireNonNull(baseAsset, "baseAsset must not be null");
        Objects.requireNonNull(price, "price must not be null");
        Objects.requireNonNull(quoteAsset, "quoteAsset must not be null");
        Objects.requireNonNull(sourceMetric, "sourceMetric must not be null");
        Objects.requireNonNull(triggeringRsi, "triggeringRsi must not be null");

        if (symbol.isBlank() || !symbol.matches("[A-Za-z0-9]+")) {
            throw new IllegalArgumentException("symbol must contain only letters and digits");
        }
        if (sourceUpdateId < 0) {
            throw new IllegalArgumentException("sourceUpdateId must not be negative");
        }
        if (quantity.signum() <= 0) {
            throw new IllegalArgumentException("quantity must be positive");
        }
        if (!isAssetCode(baseAsset) || !isAssetCode(quoteAsset)) {
            throw new IllegalArgumentException("asset codes must contain only letters and digits");
        }
        if (price.signum() <= 0) {
            throw new IllegalArgumentException("price must be positive");
        }
        if (triggeringRsi.signum() < 0 || triggeringRsi.compareTo(MAXIMUM_RSI) > 0) {
            throw new IllegalArgumentException("triggeringRsi must be between 0 and 100 inclusive");
        }

        symbol = symbol.toUpperCase(Locale.ROOT);
        baseAsset = baseAsset.toUpperCase(Locale.ROOT);
        quoteAsset = quoteAsset.toUpperCase(Locale.ROOT);
        if (baseAsset.equals(quoteAsset)) {
            throw new IllegalArgumentException("baseAsset and quoteAsset must be different");
        }
        if (!symbol.equals(baseAsset + quoteAsset)) {
            throw new IllegalArgumentException("symbol must equal baseAsset + quoteAsset");
        }
    }

    private static boolean isAssetCode(String value) {
        return !value.isBlank() && value.matches("[A-Za-z0-9]+");
    }

    /** Canonical text format required by Task 7 and consumed later by Task 8. */
    public String toInstruction() {
        return side.name().toLowerCase(Locale.ROOT)
                + " qty=" + quantity.toPlainString()
                + " " + baseAsset
                + " for price=" + price.toPlainString()
                + " " + quoteAsset;
    }
}
