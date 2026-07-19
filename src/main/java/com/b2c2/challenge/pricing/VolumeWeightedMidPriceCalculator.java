package com.b2c2.challenge.pricing;

import com.b2c2.challenge.domain.OrderBookUpdate;
import com.b2c2.challenge.domain.PriceLevel;
import com.b2c2.challenge.domain.PriceMetric;

import java.math.BigDecimal;
import java.math.MathContext;
import java.util.List;
import java.util.Objects;

/** Calculates a quantity-weighted price across the first N bid and ask levels. */
public final class VolumeWeightedMidPriceCalculator implements OrderBookPriceCalculator {
    private static final MathContext DIVISION_CONTEXT = MathContext.DECIMAL128;

    private final int levelCount;

    public VolumeWeightedMidPriceCalculator(int levelCount) {
        if (levelCount <= 0) {
            throw new IllegalArgumentException("levelCount must be positive");
        }
        this.levelCount = levelCount;
    }

    @Override
    public PriceMetric metric() {
        return PriceMetric.VOLUME_WEIGHTED_MID_PRICE;
    }

    @Override
    public BigDecimal calculate(OrderBookUpdate update) {
        Objects.requireNonNull(update, "update must not be null");
        requireLevelCount(update.bids(), "bid");
        requireLevelCount(update.asks(), "ask");

        BigDecimal weightedPriceTotal = BigDecimal.ZERO;
        BigDecimal quantityTotal = BigDecimal.ZERO;
        for (int index = 0; index < levelCount; index++) {
            PriceLevel bid = update.bids().get(index);
            PriceLevel ask = update.asks().get(index);
            weightedPriceTotal = weightedPriceTotal
                    .add(bid.price().multiply(bid.quantity()))
                    .add(ask.price().multiply(ask.quantity()));
            quantityTotal = quantityTotal.add(bid.quantity()).add(ask.quantity());
        }

        if (quantityTotal.signum() == 0) {
            throw new IllegalArgumentException(
                    "Cannot calculate volume-weighted mid price: total quantity is zero");
        }
        return weightedPriceTotal.divide(quantityTotal, DIVISION_CONTEXT);
    }

    private void requireLevelCount(List<PriceLevel> levels, String side) {
        if (levels.size() < levelCount) {
            throw new IllegalArgumentException(
                    "Cannot calculate volume-weighted mid price: requires " + levelCount
                            + " " + side + " levels but received " + levels.size());
        }
    }
}
