package com.b2c2.challenge.pnl;

import com.b2c2.challenge.domain.OrderInstruction;
import com.b2c2.challenge.domain.OrderSide;
import com.b2c2.challenge.domain.PriceMetric;
import com.b2c2.challenge.domain.TradingOrder;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class OrderInstructionParserTest {
    private final OrderInstructionParser parser = new OrderInstructionParser();

    @Test
    void parsesTheAssignmentExample() {
        OrderInstruction order = parser.parse("buy qty=1 BTC for price=1000 USDT");

        assertAll(
                () -> assertEquals(OrderSide.BUY, order.side()),
                () -> assertEquals(BigDecimal.ONE, order.quantity()),
                () -> assertEquals("BTC", order.baseAsset()),
                () -> assertEquals(decimal("1000"), order.price()),
                () -> assertEquals("USDT", order.quoteAsset()));
    }

    @Test
    void parsesTheExactTextProducedByTaskSeven() {
        TradingOrder taskSevenOrder = new TradingOrder(
                "BTCUSDT",
                42L,
                OrderSide.SELL,
                decimal("0.125"),
                "BTC",
                decimal("1200.00000001"),
                "USDT",
                PriceMetric.MID_PRICE,
                decimal("75"));

        OrderInstruction parsed = parser.parse(taskSevenOrder.toInstruction());

        assertEquals(
                "sell qty=0.125 BTC for price=1200.00000001 USDT",
                parsed.toInstruction());
    }

    @Test
    void acceptsCaseAndWhitespaceVariationsWithoutLosingPrecision() {
        OrderInstruction order = parser.parse(
                "  SeLl   qty=0.00000001   btc   FOR   price=64562.123456789   usdt  ");

        assertAll(
                () -> assertEquals(OrderSide.SELL, order.side()),
                () -> assertEquals(decimal("0.00000001"), order.quantity()),
                () -> assertEquals(decimal("64562.123456789"), order.price()),
                () -> assertEquals("BTC", order.baseAsset()));
    }

    @Test
    void rejectsMalformedInstructionSyntax() {
        assertAll(
                () -> assertThrows(IllegalArgumentException.class,
                        () -> parser.parse("buy 1 BTC at 1000 USDT")),
                () -> assertThrows(IllegalArgumentException.class,
                        () -> parser.parse("hold qty=1 BTC for price=1000 USDT")),
                () -> assertThrows(IllegalArgumentException.class,
                        () -> parser.parse("buy qty=1 BTC for price=1000 USDT extra")));
    }

    @Test
    void rejectsNonCanonicalOrNonPositiveNumbers() {
        assertAll(
                () -> assertThrows(IllegalArgumentException.class,
                        () -> parser.parse("buy qty=-1 BTC for price=1000 USDT")),
                () -> assertThrows(IllegalArgumentException.class,
                        () -> parser.parse("buy qty=1e-3 BTC for price=1000 USDT")),
                () -> assertThrows(IllegalArgumentException.class,
                        () -> parser.parse("buy qty=0 BTC for price=1000 USDT")),
                () -> assertThrows(IllegalArgumentException.class,
                        () -> parser.parse("buy qty=1 BTC for price=0 USDT")));
    }

    @Test
    void rejectsNullInput() {
        assertThrows(NullPointerException.class, () -> parser.parse(null));
    }

    private static BigDecimal decimal(String value) {
        return new BigDecimal(value);
    }
}
