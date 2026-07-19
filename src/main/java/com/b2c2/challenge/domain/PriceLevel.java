package com.b2c2.challenge.domain;

import java.math.BigDecimal;
import java.util.Objects;

/** A single order-book level expressed in base-asset quantity. */
public record PriceLevel(BigDecimal price, BigDecimal quantity) {
    public PriceLevel {
        Objects.requireNonNull(price, "price must not be null");
        Objects.requireNonNull(quantity, "quantity must not be null");
        if (price.signum() <= 0) {
            throw new IllegalArgumentException("price must be positive");
        }
        if (quantity.signum() < 0) {
            throw new IllegalArgumentException("quantity must not be negative");
        }
    }
}
