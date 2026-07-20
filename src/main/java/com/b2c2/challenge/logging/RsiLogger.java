package com.b2c2.challenge.logging;

import com.b2c2.challenge.domain.RsiCalculation;

import java.util.Objects;
import java.util.function.Consumer;
import java.util.logging.Logger;

/** Logs each fully warmed-up RSI calculation with its source price metric. */
public final class RsiLogger implements Consumer<RsiCalculation> {
    private static final Logger LOGGER = Logger.getLogger(RsiLogger.class.getName());

    @Override
    public void accept(RsiCalculation rsi) {
        Objects.requireNonNull(rsi, "rsi must not be null");
        LOGGER.info(() -> "RSI"
                + " sourceMetric=" + rsi.sourceMetric()
                + " period=" + rsi.period()
                + " symbol=" + rsi.symbol()
                + " lastUpdateId=" + rsi.lastUpdateId()
                + " sourcePrice=" + rsi.sourcePrice().toPlainString()
                + " value=" + rsi.value().toPlainString());
    }
}
