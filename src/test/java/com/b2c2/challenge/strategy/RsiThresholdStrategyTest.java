package com.b2c2.challenge.strategy;

import com.b2c2.challenge.config.StrategyConfig;
import com.b2c2.challenge.domain.OrderSide;
import com.b2c2.challenge.domain.PriceMetric;
import com.b2c2.challenge.domain.RsiCalculation;
import com.b2c2.challenge.domain.TradingOrder;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.nio.file.Path;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RsiThresholdStrategyTest {
    private final RsiThresholdStrategy strategy = new RsiThresholdStrategy(defaultConfig());

    @Test
    void buysWhenRsiIsStrictlyBelowThirtyAtTheTriggeringSourcePrice() {
        Optional<TradingOrder> result = strategy.evaluate(
                rsi("BTCUSDT", PriceMetric.MID_PRICE, "64562.605", "29.999"));

        assertTrue(result.isPresent());
        TradingOrder order = result.orElseThrow();
        assertAll(
                () -> assertEquals(OrderSide.BUY, order.side()),
                () -> assertEquals(BigDecimal.ONE, order.quantity()),
                () -> assertEquals(decimal("64562.605"), order.price()),
                () -> assertEquals(decimal("29.999"), order.triggeringRsi()),
                () -> assertEquals(42L, order.sourceUpdateId()));
    }

    @Test
    void sellsWhenRsiIsStrictlyAboveSeventyAtTheTriggeringSourcePrice() {
        TradingOrder order = strategy.evaluate(
                        rsi("BTCUSDT", PriceMetric.MID_PRICE, "65000.0001", "70.001"))
                .orElseThrow();

        assertAll(
                () -> assertEquals(OrderSide.SELL, order.side()),
                () -> assertEquals(decimal("65000.0001"), order.price()),
                () -> assertEquals(PriceMetric.MID_PRICE, order.sourceMetric()));
    }

    @Test
    void producesNoOrderAtEitherThresholdBoundary() {
        assertAll(
                () -> assertFalse(strategy.evaluate(
                        rsi("BTCUSDT", PriceMetric.MID_PRICE, "100", "30")).isPresent()),
                () -> assertFalse(strategy.evaluate(
                        rsi("BTCUSDT", PriceMetric.MID_PRICE, "100", "70")).isPresent()));
    }

    @Test
    void producesNoOrderInsideTheNeutralBand() {
        assertFalse(strategy.evaluate(
                rsi("BTCUSDT", PriceMetric.MID_PRICE, "100", "50")).isPresent());
    }

    @Test
    void ignoresRsiFromAnUnconfiguredPriceMetric() {
        assertFalse(strategy.evaluate(
                rsi("BTCUSDT", PriceMetric.VOLUME_WEIGHTED_MID_PRICE, "100", "20")).isPresent());
    }

    @Test
    void ignoresRsiFromAnUnconfiguredSymbol() {
        assertFalse(strategy.evaluate(
                rsi("ETHUSDT", PriceMetric.MID_PRICE, "100", "20")).isPresent());
    }

    @Test
    void appliesCustomThresholdsAndQuantityWithoutRounding() {
        StrategyConfig config = new StrategyConfig(
                decimal("20.5"),
                decimal("80.5"),
                decimal("0.125"),
                PriceMetric.VOLUME_WEIGHTED_MID_PRICE,
                "ETH",
                "USDT",
                Path.of("orders.txt"),
                8);
        RsiThresholdStrategy customStrategy = new RsiThresholdStrategy(config);

        TradingOrder order = customStrategy.evaluate(
                        rsi("ETHUSDT", PriceMetric.VOLUME_WEIGHTED_MID_PRICE,
                                "3000.00000001", "20.499"))
                .orElseThrow();

        assertAll(
                () -> assertEquals(decimal("0.125"), order.quantity()),
                () -> assertEquals(decimal("3000.00000001"), order.price()),
                () -> assertEquals("ETH", order.baseAsset()));
    }

    @Test
    void evaluatesEveryQualifyingRsiIndependently() {
        Optional<TradingOrder> first = strategy.evaluate(
                rsi("BTCUSDT", PriceMetric.MID_PRICE, "100", "20"));
        Optional<TradingOrder> second = strategy.evaluate(
                rsi("BTCUSDT", PriceMetric.MID_PRICE, "99", "19"));

        assertAll(
                () -> assertTrue(first.isPresent()),
                () -> assertTrue(second.isPresent()));
    }

    @Test
    void rejectsNullInput() {
        assertThrows(NullPointerException.class, () -> strategy.evaluate(null));
    }

    private static StrategyConfig defaultConfig() {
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

    private static RsiCalculation rsi(
            String symbol,
            PriceMetric metric,
            String sourcePrice,
            String value) {
        return new RsiCalculation(
                symbol,
                42L,
                metric,
                14,
                decimal(sourcePrice),
                decimal(value));
    }

    private static BigDecimal decimal(String value) {
        return new BigDecimal(value);
    }
}
