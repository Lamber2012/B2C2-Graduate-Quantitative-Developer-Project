package com.b2c2.challenge.domain;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class OrderInstructionTest {
    @Test
    void normalizesAssetsAndPreservesTheCanonicalTextContract() {
        OrderInstruction order = new OrderInstruction(
                OrderSide.BUY, decimal("0.250"), "btc", decimal("1000.1250"), "usdt");

        assertAll(
                () -> assertEquals("BTC", order.baseAsset()),
                () -> assertEquals("USDT", order.quoteAsset()),
                () -> assertEquals(
                        "buy qty=0.250 BTC for price=1000.1250 USDT",
                        order.toInstruction()));
    }

    @Test
    void rejectsNonPositiveQuantityOrPrice() {
        assertAll(
                () -> assertThrows(IllegalArgumentException.class,
                        () -> new OrderInstruction(
                                OrderSide.BUY, BigDecimal.ZERO, "BTC", decimal("100"), "USDT")),
                () -> assertThrows(IllegalArgumentException.class,
                        () -> new OrderInstruction(
                                OrderSide.BUY, BigDecimal.ONE, "BTC", BigDecimal.ZERO, "USDT")));
    }

    @Test
    void rejectsInvalidOrIdenticalAssetCodes() {
        assertAll(
                () -> assertThrows(IllegalArgumentException.class,
                        () -> new OrderInstruction(
                                OrderSide.BUY, BigDecimal.ONE, "BT C", decimal("100"), "USDT")),
                () -> assertThrows(IllegalArgumentException.class,
                        () -> new OrderInstruction(
                                OrderSide.BUY, BigDecimal.ONE, "BTC", decimal("100"), "btc")));
    }

    @Test
    void rejectsNullRequiredFields() {
        assertAll(
                () -> assertThrows(NullPointerException.class,
                        () -> new OrderInstruction(
                                null, BigDecimal.ONE, "BTC", decimal("100"), "USDT")),
                () -> assertThrows(NullPointerException.class,
                        () -> new OrderInstruction(
                                OrderSide.BUY, null, "BTC", decimal("100"), "USDT")));
    }

    private static BigDecimal decimal(String value) {
        return new BigDecimal(value);
    }
}
