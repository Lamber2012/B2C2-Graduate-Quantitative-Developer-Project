package com.b2c2.challenge.domain;

import java.util.List;
import java.util.Locale;
import java.util.Objects;

/** An immutable partial order-book snapshot received from a market-data source. */
public record OrderBookUpdate(
        String symbol,
        long lastUpdateId,
        List<PriceLevel> bids,
        List<PriceLevel> asks) {

    public OrderBookUpdate {
        Objects.requireNonNull(symbol, "symbol must not be null");
        Objects.requireNonNull(bids, "bids must not be null");
        Objects.requireNonNull(asks, "asks must not be null");
        if (symbol.isBlank()) {
            throw new IllegalArgumentException("symbol must not be blank");
        }
        if (lastUpdateId < 0) {
            throw new IllegalArgumentException("lastUpdateId must not be negative");
        }
        symbol = symbol.toUpperCase(Locale.ROOT);
        bids = List.copyOf(bids);
        asks = List.copyOf(asks);
    }
}
