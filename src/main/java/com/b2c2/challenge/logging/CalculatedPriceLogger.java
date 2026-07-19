package com.b2c2.challenge.logging;

import com.b2c2.challenge.domain.CalculatedPrice;

import java.util.Objects;
import java.util.function.Consumer;
import java.util.logging.Logger;

/** Logs every derived order-book price with its source update identity. */
public final class CalculatedPriceLogger implements Consumer<CalculatedPrice> {
    private static final Logger LOGGER = Logger.getLogger(CalculatedPriceLogger.class.getName());

    @Override
    public void accept(CalculatedPrice calculatedPrice) {
        Objects.requireNonNull(calculatedPrice, "calculatedPrice must not be null");
        LOGGER.info(() -> "CALCULATED_PRICE"
                + " metric=" + calculatedPrice.metric()
                + " symbol=" + calculatedPrice.symbol()
                + " lastUpdateId=" + calculatedPrice.lastUpdateId()
                + " value=" + calculatedPrice.value().toPlainString());
    }
}
