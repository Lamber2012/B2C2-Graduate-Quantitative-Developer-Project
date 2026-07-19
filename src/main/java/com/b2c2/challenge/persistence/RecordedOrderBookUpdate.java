package com.b2c2.challenge.persistence;

import com.b2c2.challenge.domain.OrderBookUpdate;
import com.b2c2.challenge.domain.PriceLevel;

import java.util.List;

/** Stable, line-oriented storage representation used by Task 2 and future Task 3 replay. */
public record RecordedOrderBookUpdate(
        long receivedAtEpochMillis,
        String symbol,
        long lastUpdateId,
        List<PriceLevel> bids,
        List<PriceLevel> asks) {

    public RecordedOrderBookUpdate {
        if (receivedAtEpochMillis < 0) {
            throw new IllegalArgumentException("receivedAtEpochMillis must not be negative");
        }
        OrderBookUpdate validated = new OrderBookUpdate(symbol, lastUpdateId, bids, asks);
        symbol = validated.symbol();
        bids = validated.bids();
        asks = validated.asks();
    }

    public static RecordedOrderBookUpdate from(OrderBookUpdate update, long receivedAtEpochMillis) {
        return new RecordedOrderBookUpdate(
                receivedAtEpochMillis,
                update.symbol(),
                update.lastUpdateId(),
                update.bids(),
                update.asks());
    }

    public OrderBookUpdate toOrderBookUpdate() {
        return new OrderBookUpdate(symbol, lastUpdateId, bids, asks);
    }
}
