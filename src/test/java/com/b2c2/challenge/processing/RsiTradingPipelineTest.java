package com.b2c2.challenge.processing;

import com.b2c2.challenge.config.StrategyConfig;
import com.b2c2.challenge.domain.CalculatedPrice;
import com.b2c2.challenge.domain.OrderSide;
import com.b2c2.challenge.domain.PriceMetric;
import com.b2c2.challenge.domain.TradingOrder;
import com.b2c2.challenge.strategy.RsiThresholdStrategy;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class RsiTradingPipelineTest {
    @Test
    void convertsRollingRsiExtremesIntoOrdersAtTheirTriggeringPrices() {
        List<TradingOrder> orders = new ArrayList<>();
        TradingStrategyProcessor strategyProcessor = new TradingStrategyProcessor(
                new RsiThresholdStrategy(strategyConfig()),
                List.of(orders::add));
        RsiProcessor rsiProcessor = new RsiProcessor(2, List.of(strategyProcessor));

        rsiProcessor.accept(price(1L, "100"));
        rsiProcessor.accept(price(2L, "90"));
        rsiProcessor.accept(price(3L, "80"));
        rsiProcessor.accept(price(4L, "100"));
        rsiProcessor.accept(price(5L, "120"));

        assertEquals(List.of(OrderSide.BUY, OrderSide.SELL),
                orders.stream().map(TradingOrder::side).toList());
        assertEquals(List.of(decimal("80"), decimal("120")),
                orders.stream().map(TradingOrder::price).toList());
        assertEquals(List.of(BigDecimal.ZERO, decimal("100")),
                orders.stream().map(TradingOrder::triggeringRsi).toList());
        assertEquals(List.of(3L, 5L),
                orders.stream().map(TradingOrder::sourceUpdateId).toList());
    }

    private static CalculatedPrice price(long updateId, String value) {
        return new CalculatedPrice(
                "BTCUSDT", updateId, PriceMetric.MID_PRICE, decimal(value));
    }

    private static StrategyConfig strategyConfig() {
        return new StrategyConfig(
                decimal("30"),
                decimal("70"),
                BigDecimal.ONE,
                PriceMetric.MID_PRICE,
                "BTC",
                "USDT",
                Path.of("orders.txt"),
                8);
    }

    private static BigDecimal decimal(String value) {
        return new BigDecimal(value);
    }
}
