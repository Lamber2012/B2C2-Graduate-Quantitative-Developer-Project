package com.b2c2.challenge.pricing;

import com.b2c2.challenge.domain.OrderBookUpdate;
import com.b2c2.challenge.domain.PriceMetric;

import java.math.BigDecimal;

/** Calculates one named price metric from a normalized order-book update. */
public interface OrderBookPriceCalculator {
    PriceMetric metric();

    BigDecimal calculate(OrderBookUpdate update);
}
