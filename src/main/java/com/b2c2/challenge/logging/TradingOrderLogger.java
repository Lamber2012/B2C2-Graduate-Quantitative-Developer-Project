package com.b2c2.challenge.logging;

import com.b2c2.challenge.domain.TradingOrder;

import java.util.Objects;
import java.util.function.Consumer;
import java.util.logging.Logger;

/** Logs each generated Task 7 order together with its triggering RSI context. */
public final class TradingOrderLogger implements Consumer<TradingOrder> {
    private static final Logger LOGGER = Logger.getLogger(TradingOrderLogger.class.getName());

    @Override
    public void accept(TradingOrder order) {
        Objects.requireNonNull(order, "order must not be null");
        LOGGER.info(() -> "TRADING_ORDER"
                + " instruction=\"" + order.toInstruction() + "\""
                + " sourceMetric=" + order.sourceMetric()
                + " sourceUpdateId=" + order.sourceUpdateId()
                + " triggeringRsi=" + order.triggeringRsi().toPlainString());
    }
}
