package com.b2c2.challenge.strategy;

import com.b2c2.challenge.config.StrategyConfig;
import com.b2c2.challenge.domain.OrderSide;
import com.b2c2.challenge.domain.RsiCalculation;
import com.b2c2.challenge.domain.TradingOrder;

import java.util.Objects;
import java.util.Optional;

/** Implements the Task 7 strict RSI threshold rules for one configured price stream. */
public final class RsiThresholdStrategy implements TradingStrategy {
    private final StrategyConfig config;

    public RsiThresholdStrategy(StrategyConfig config) {
        this.config = Objects.requireNonNull(config, "config must not be null");
    }

    @Override
    public Optional<TradingOrder> evaluate(RsiCalculation rsi) {
        Objects.requireNonNull(rsi, "rsi must not be null");
        if (rsi.sourceMetric() != config.sourceMetric() || !rsi.symbol().equals(config.symbol())) {
            return Optional.empty();
        }

        OrderSide side;
        if (rsi.value().compareTo(config.buyRsiThreshold()) < 0) {
            side = OrderSide.BUY;
        } else if (rsi.value().compareTo(config.sellRsiThreshold()) > 0) {
            side = OrderSide.SELL;
        } else {
            return Optional.empty();
        }

        return Optional.of(new TradingOrder(
                rsi.symbol(),
                rsi.lastUpdateId(),
                side,
                config.orderQuantity(),
                config.baseAsset(),
                rsi.sourcePrice(),
                config.quoteAsset(),
                rsi.sourceMetric(),
                rsi.value()));
    }
}
