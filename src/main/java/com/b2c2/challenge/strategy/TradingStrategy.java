package com.b2c2.challenge.strategy;

import com.b2c2.challenge.domain.RsiCalculation;
import com.b2c2.challenge.domain.TradingOrder;

import java.util.Optional;

/** Converts an indicator result into zero or one trading instruction. */
@FunctionalInterface
public interface TradingStrategy {
    Optional<TradingOrder> evaluate(RsiCalculation rsi);
}
