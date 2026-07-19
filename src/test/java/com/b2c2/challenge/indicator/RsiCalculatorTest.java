package com.b2c2.challenge.indicator;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RsiCalculatorTest {
    @Test
    void waitsForExactlyOneMorePriceThanTheChangePeriod() {
        RsiCalculator calculator = new RsiCalculator(3);

        assertFalse(calculator.addPrice(decimal("100")).isPresent());
        assertFalse(calculator.addPrice(decimal("101")).isPresent());
        assertFalse(calculator.addPrice(decimal("102")).isPresent());
        assertEquals(decimal("100"), calculator.addPrice(decimal("103")).orElseThrow());
    }

    @Test
    void returnsOneHundredForFourteenConsecutiveGains() {
        RsiCalculator calculator = new RsiCalculator(14);

        Optional<BigDecimal> result = addArithmeticSequence(calculator, 30, 10, 15);

        assertEquals(decimal("100"), result.orElseThrow());
    }

    @Test
    void returnsZeroForFourteenConsecutiveLosses() {
        RsiCalculator calculator = new RsiCalculator(14);

        Optional<BigDecimal> result = addArithmeticSequence(calculator, 170, -10, 15);

        assertEquals(BigDecimal.ZERO, result.orElseThrow());
    }

    @Test
    void returnsNeutralRsiWhenEveryPriceIsUnchanged() {
        RsiCalculator calculator = new RsiCalculator(3);

        add(calculator, "100", "100", "100");

        assertEquals(decimal("50"), calculator.addPrice(decimal("100")).orElseThrow());
    }

    @Test
    void calculatesMixedGainsAndLossesWithDecimal128Precision() {
        RsiCalculator calculator = new RsiCalculator(4);

        Optional<BigDecimal> result = add(calculator, "100", "110", "105", "115", "110");

        assertEquals(
                decimal("66.66666666666666666666666666666667"),
                result.orElseThrow());
    }

    @Test
    void expiresTheOldestChangeWhenTheWindowRolls() {
        RsiCalculator calculator = new RsiCalculator(3);

        Optional<BigDecimal> firstWindow = add(calculator, "100", "110", "105", "100");
        Optional<BigDecimal> secondWindow = calculator.addPrice(decimal("90"));

        assertEquals(decimal("50"), firstWindow.orElseThrow());
        assertEquals(BigDecimal.ZERO, secondWindow.orElseThrow());
    }

    @Test
    void rejectsNonPositivePeriod() {
        assertThrows(IllegalArgumentException.class, () -> new RsiCalculator(0));
    }

    @Test
    void rejectsNonPositivePrices() {
        RsiCalculator calculator = new RsiCalculator(3);

        assertThrows(IllegalArgumentException.class, () -> calculator.addPrice(BigDecimal.ZERO));
        assertThrows(IllegalArgumentException.class, () -> calculator.addPrice(decimal("-1")));
    }

    @Test
    void rejectsNullPrice() {
        RsiCalculator calculator = new RsiCalculator(3);

        assertThrows(NullPointerException.class, () -> calculator.addPrice(null));
    }

    @Test
    void continuesProducingAfterTheWindowIsWarm() {
        RsiCalculator calculator = new RsiCalculator(2);

        add(calculator, "100", "101");
        assertTrue(calculator.addPrice(decimal("102")).isPresent());
        assertTrue(calculator.addPrice(decimal("103")).isPresent());
    }

    private static Optional<BigDecimal> add(RsiCalculator calculator, String... prices) {
        Optional<BigDecimal> result = Optional.empty();
        for (String price : prices) {
            result = calculator.addPrice(decimal(price));
        }
        return result;
    }

    private static Optional<BigDecimal> addArithmeticSequence(
            RsiCalculator calculator,
            int first,
            int increment,
            int count) {
        Optional<BigDecimal> result = Optional.empty();
        for (int index = 0; index < count; index++) {
            result = calculator.addPrice(BigDecimal.valueOf(first + (long) increment * index));
        }
        return result;
    }

    private static BigDecimal decimal(String value) {
        return new BigDecimal(value);
    }
}
