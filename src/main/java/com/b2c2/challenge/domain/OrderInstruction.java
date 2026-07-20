package com.b2c2.challenge.domain;

import java.math.BigDecimal;
import java.util.Locale;
import java.util.Objects;

/** The canonical persisted order fields consumed by the Task 8 PnL utility. */
public record OrderInstruction(
        OrderSide side,
        BigDecimal quantity,
        String baseAsset,
        BigDecimal price,
        String quoteAsset) {

    public OrderInstruction {
        Objects.requireNonNull(side, "side must not be null");
        Objects.requireNonNull(quantity, "quantity must not be null");
        Objects.requireNonNull(baseAsset, "baseAsset must not be null");
        Objects.requireNonNull(price, "price must not be null");
        Objects.requireNonNull(quoteAsset, "quoteAsset must not be null");

        if (quantity.signum() <= 0) {
            throw new IllegalArgumentException("quantity must be positive");
        }
        if (!isAssetCode(baseAsset) || !isAssetCode(quoteAsset)) {
            throw new IllegalArgumentException("asset codes must contain only letters and digits");
        }
        if (price.signum() <= 0) {
            throw new IllegalArgumentException("price must be positive");
        }

        baseAsset = baseAsset.toUpperCase(Locale.ROOT);
        quoteAsset = quoteAsset.toUpperCase(Locale.ROOT);
        if (baseAsset.equals(quoteAsset)) {
            throw new IllegalArgumentException("baseAsset and quoteAsset must be different");
        }
    }

    public String toInstruction() {
        return side.name().toLowerCase(Locale.ROOT)
                + " qty=" + quantity.toPlainString()
                + " " + baseAsset
                + " for price=" + price.toPlainString()
                + " " + quoteAsset;
    }

    private static boolean isAssetCode(String value) {
        return !value.isBlank() && value.matches("[A-Za-z0-9]+");
    }
}
