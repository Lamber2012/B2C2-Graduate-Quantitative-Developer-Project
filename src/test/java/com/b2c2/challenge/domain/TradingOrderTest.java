package com.b2c2.challenge.domain;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class TradingOrderTest {
    @Test
    void normalizesAssetsAndFormatsTheCanonicalTaskSevenInstruction() {
        TradingOrder order = order(OrderSide.BUY, "0.250", "1000.1250", "29.99");

        assertAll(
                () -> assertEquals("BTCUSDT", order.symbol()),
                () -> assertEquals("BTC", order.baseAsset()),
                () -> assertEquals("USDT", order.quoteAsset()),
                () -> assertEquals(
                        "buy qty=0.250 BTC for price=1000.1250 USDT",
                        order.toInstruction()));
    }

    @Test
    void formatsSellInstructionWithoutConvertingThroughBinaryFloatingPoint() {
        TradingOrder order = order(OrderSide.SELL, "1", "1200.00000001", "70.01");

        assertEquals("sell qty=1 BTC for price=1200.00000001 USDT", order.toInstruction());
    }

    @Test
    void rejectsSymbolThatDoesNotMatchTheConfiguredAssetPair() {
        assertThrows(IllegalArgumentException.class,
                () -> new TradingOrder(
                        "ETHUSDT", 1L, OrderSide.BUY, BigDecimal.ONE, "BTC",
                        decimal("1000"), "USDT", PriceMetric.MID_PRICE, decimal("20")));
    }

    @Test
    void rejectsInvalidOrIdenticalAssetCodes() {
        assertAll(
                () -> assertThrows(IllegalArgumentException.class,
                        () -> new TradingOrder(
                                "BT CUSDT", 1L, OrderSide.BUY, BigDecimal.ONE, "BT C",
                                decimal("1000"), "USDT", PriceMetric.MID_PRICE, decimal("20"))),
                () -> assertThrows(IllegalArgumentException.class,
                        () -> new TradingOrder(
                                "BTCBTC", 1L, OrderSide.BUY, BigDecimal.ONE, "BTC",
                                decimal("1000"), "btc", PriceMetric.MID_PRICE, decimal("20"))));
    }

    @Test
    void rejectsNonPositiveQuantityOrPrice() {
        assertAll(
                () -> assertThrows(IllegalArgumentException.class,
                        () -> order(OrderSide.BUY, "0", "1000", "20")),
                () -> assertThrows(IllegalArgumentException.class,
                        () -> order(OrderSide.BUY, "1", "0", "20")));
    }

    @Test
    void rejectsInvalidUpdateIdOrRsi() {
        assertAll(
                () -> assertThrows(IllegalArgumentException.class,
                        () -> new TradingOrder(
                                "BTCUSDT", -1L, OrderSide.BUY, BigDecimal.ONE, "BTC",
                                decimal("1000"), "USDT", PriceMetric.MID_PRICE, decimal("20"))),
                () -> assertThrows(IllegalArgumentException.class,
                        () -> order(OrderSide.BUY, "1", "1000", "100.01")));
    }

    private static TradingOrder order(
            OrderSide side,
            String quantity,
            String price,
            String rsi) {
        return new TradingOrder(
                "btcusdt",
                42L,
                side,
                decimal(quantity),
                "btc",
                decimal(price),
                "usdt",
                PriceMetric.MID_PRICE,
                decimal(rsi));
    }

    private static BigDecimal decimal(String value) {
        return new BigDecimal(value);
    }
}
