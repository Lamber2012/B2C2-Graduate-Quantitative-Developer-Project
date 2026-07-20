package com.b2c2.challenge.pnl;

import com.b2c2.challenge.domain.OrderInstruction;
import com.b2c2.challenge.domain.OrderSide;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class RealizedPnlCalculatorTest {
    @Test
    void calculatesTheAssignmentExampleAsTwoHundred() {
        RealizedPnlCalculator calculator = new RealizedPnlCalculator();

        calculator.accept(order(OrderSide.BUY, "1", "1000"));
        calculator.accept(order(OrderSide.SELL, "1", "1200"));

        assertEquals(decimal("200"), calculator.totalRealizedPnl());
    }

    @Test
    void calculatesALosingLongTradeAsNegativePnl() {
        RealizedPnlCalculator calculator = new RealizedPnlCalculator();

        calculator.accept(order(OrderSide.BUY, "1", "1200"));
        calculator.accept(order(OrderSide.SELL, "1", "1000"));

        assertEquals(decimal("-200"), calculator.totalRealizedPnl());
    }

    @Test
    void multipliesPerUnitPnlByTheMatchedQuantity() {
        RealizedPnlCalculator calculator = new RealizedPnlCalculator();

        calculator.accept(order(OrderSide.BUY, "2.5", "100"));
        calculator.accept(order(OrderSide.SELL, "2.5", "120"));

        assertEquals(decimal("50.0"), calculator.totalRealizedPnl());
    }

    @Test
    void matchesPartialQuantitiesAgainstOldestLotsFirst() {
        RealizedPnlCalculator calculator = new RealizedPnlCalculator();

        calculator.accept(order(OrderSide.BUY, "1", "100"));
        calculator.accept(order(OrderSide.BUY, "2", "110"));
        calculator.accept(order(OrderSide.SELL, "2", "130"));
        calculator.accept(order(OrderSide.SELL, "1", "100"));

        assertEquals(decimal("40"), calculator.totalRealizedPnl());
    }

    @Test
    void excludesUnmatchedOpenLotsFromRealizedPnl() {
        RealizedPnlCalculator calculator = new RealizedPnlCalculator();

        calculator.accept(order(OrderSide.BUY, "2", "100"));
        calculator.accept(order(OrderSide.SELL, "1", "120"));

        assertEquals(decimal("20"), calculator.totalRealizedPnl());
    }

    @Test
    void realizesProfitWhenAShortIsBoughtBackBelowItsSalePrice() {
        RealizedPnlCalculator calculator = new RealizedPnlCalculator();

        calculator.accept(order(OrderSide.SELL, "1", "120"));
        calculator.accept(order(OrderSide.BUY, "1", "100"));

        assertEquals(decimal("20"), calculator.totalRealizedPnl());
    }

    @Test
    void realizesLossWhenAShortIsBoughtBackAboveItsSalePrice() {
        RealizedPnlCalculator calculator = new RealizedPnlCalculator();

        calculator.accept(order(OrderSide.SELL, "1", "100"));
        calculator.accept(order(OrderSide.BUY, "1", "120"));

        assertEquals(decimal("-20"), calculator.totalRealizedPnl());
    }

    @Test
    void closesTheExistingPositionBeforeOpeningTheOppositeDirection() {
        RealizedPnlCalculator calculator = new RealizedPnlCalculator();

        calculator.accept(order(OrderSide.BUY, "1", "100"));
        calculator.accept(order(OrderSide.SELL, "2", "120"));
        calculator.accept(order(OrderSide.BUY, "1", "90"));

        assertEquals(decimal("50"), calculator.totalRealizedPnl());
    }

    @Test
    void preservesArbitraryDecimalPrecisionWithoutRounding() {
        RealizedPnlCalculator calculator = new RealizedPnlCalculator();

        calculator.accept(order(OrderSide.BUY, "0.12345678", "1.00000001"));
        calculator.accept(order(OrderSide.SELL, "0.12345678", "1.00000009"));

        assertEquals(decimal("0.0000000098765424"), calculator.totalRealizedPnl());
    }

    @Test
    void rejectsMixedAssetPairsBeforeChangingExistingPositionState() {
        RealizedPnlCalculator calculator = new RealizedPnlCalculator();
        calculator.accept(order(OrderSide.BUY, "1", "100"));

        assertThrows(IllegalArgumentException.class,
                () -> calculator.accept(new OrderInstruction(
                        OrderSide.SELL,
                        BigDecimal.ONE,
                        "ETH",
                        decimal("120"),
                        "USDT")));
        calculator.accept(order(OrderSide.SELL, "1", "120"));

        assertEquals(decimal("20"), calculator.totalRealizedPnl());
    }

    @Test
    void rejectsNullOrdersWithoutChangingTheTotal() {
        RealizedPnlCalculator calculator = new RealizedPnlCalculator();

        assertThrows(NullPointerException.class, () -> calculator.accept(null));
        assertEquals(BigDecimal.ZERO, calculator.totalRealizedPnl());
    }

    private static OrderInstruction order(OrderSide side, String quantity, String price) {
        return new OrderInstruction(
                side, decimal(quantity), "BTC", decimal(price), "USDT");
    }

    private static BigDecimal decimal(String value) {
        return new BigDecimal(value);
    }
}
