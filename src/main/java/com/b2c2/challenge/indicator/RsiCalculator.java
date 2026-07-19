package com.b2c2.challenge.indicator;

import java.math.BigDecimal;
import java.math.MathContext;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Objects;
import java.util.Optional;

/** Maintains a simple rolling RSI over an exact number of price changes. */
public final class RsiCalculator {
    private static final MathContext CALCULATION_CONTEXT = MathContext.DECIMAL128;
    private static final BigDecimal MAXIMUM_RSI = BigDecimal.valueOf(100);
    private static final BigDecimal NEUTRAL_RSI = BigDecimal.valueOf(50);

    private final int period;
    private final BigDecimal periodDivisor;
    private final Deque<PriceChange> changes;

    private BigDecimal previousPrice;
    private BigDecimal gainTotal = BigDecimal.ZERO;
    private BigDecimal lossTotal = BigDecimal.ZERO;

    public RsiCalculator(int period) {
        if (period <= 0) {
            throw new IllegalArgumentException("period must be positive");
        }
        this.period = period;
        this.periodDivisor = BigDecimal.valueOf(period);
        this.changes = new ArrayDeque<>();
    }

    public Optional<BigDecimal> addPrice(BigDecimal price) {
        Objects.requireNonNull(price, "price must not be null");
        if (price.signum() <= 0) {
            throw new IllegalArgumentException("price must be positive");
        }
        if (previousPrice == null) {
            previousPrice = price;
            return Optional.empty();
        }

        BigDecimal difference = price.subtract(previousPrice);
        previousPrice = price;
        BigDecimal gain = difference.signum() > 0 ? difference : BigDecimal.ZERO;
        BigDecimal loss = difference.signum() < 0 ? difference.negate() : BigDecimal.ZERO;
        changes.addLast(new PriceChange(gain, loss));
        gainTotal = gainTotal.add(gain);
        lossTotal = lossTotal.add(loss);

        if (changes.size() > period) {
            PriceChange expired = changes.removeFirst();
            gainTotal = gainTotal.subtract(expired.gain());
            lossTotal = lossTotal.subtract(expired.loss());
        }
        if (changes.size() < period) {
            return Optional.empty();
        }
        return Optional.of(calculateRsi());
    }

    private BigDecimal calculateRsi() {
        BigDecimal averageGain = gainTotal.divide(periodDivisor, CALCULATION_CONTEXT);
        BigDecimal averageLoss = lossTotal.divide(periodDivisor, CALCULATION_CONTEXT);
        if (averageLoss.signum() == 0) {
            return averageGain.signum() == 0 ? NEUTRAL_RSI : MAXIMUM_RSI;
        }
        if (averageGain.signum() == 0) {
            return BigDecimal.ZERO;
        }

        BigDecimal relativeStrength = averageGain.divide(averageLoss, CALCULATION_CONTEXT);
        BigDecimal denominator = BigDecimal.ONE.add(relativeStrength, CALCULATION_CONTEXT);
        return MAXIMUM_RSI.subtract(
                MAXIMUM_RSI.divide(denominator, CALCULATION_CONTEXT),
                CALCULATION_CONTEXT);
    }

    private record PriceChange(BigDecimal gain, BigDecimal loss) {
    }
}
