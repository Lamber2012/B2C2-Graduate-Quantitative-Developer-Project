package com.b2c2.challenge.pricing;

import com.b2c2.challenge.domain.OrderBookUpdate;
import com.b2c2.challenge.domain.PriceLevel;
import com.b2c2.challenge.domain.PriceMetric;

import java.math.BigDecimal;
import java.util.List;
import java.util.Objects;

/** Calculates the arithmetic midpoint between the best bid and best ask. */
public final class MidPriceCalculator implements OrderBookPriceCalculator {
    private static final BigDecimal MIDPOINT_DIVISOR = BigDecimal.valueOf(2);

    @Override
    public PriceMetric metric() {
        return PriceMetric.MID_PRICE;
    }

    @Override
    public BigDecimal calculate(OrderBookUpdate update) {
        Objects.requireNonNull(update, "update must not be null");
        PriceLevel bestBid = requireTopLevel(update.bids(), "bid");
        PriceLevel bestAsk = requireTopLevel(update.asks(), "ask");

        return bestBid.price().add(bestAsk.price()).divide(MIDPOINT_DIVISOR);
    }

    private static PriceLevel requireTopLevel(List<PriceLevel> levels, String side) {
        if (levels.isEmpty()) {
            throw new IllegalArgumentException(
                    "Cannot calculate mid price: " + side + " side is empty");
        }
        return levels.getFirst();
    }
}
