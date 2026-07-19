package com.b2c2.challenge.logging;

import com.b2c2.challenge.domain.OrderBookUpdate;

import java.util.Objects;
import java.util.function.Consumer;
import java.util.logging.Logger;

/** Task 1 output adapter: logs every normalized order-book update. */
public final class OrderBookUpdateLogger implements Consumer<OrderBookUpdate> {
    private static final Logger LOGGER = Logger.getLogger(OrderBookUpdateLogger.class.getName());

    @Override
    public void accept(OrderBookUpdate update) {
        Objects.requireNonNull(update);
        LOGGER.info(() -> "ORDER_BOOK_UPDATE"
                + " symbol=" + update.symbol()
                + " lastUpdateId=" + update.lastUpdateId()
                + " bids=" + update.bids()
                + " asks=" + update.asks());
    }
}
