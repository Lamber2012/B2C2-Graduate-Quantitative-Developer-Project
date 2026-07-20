package com.b2c2.challenge.pnl;

import com.b2c2.challenge.domain.OrderInstruction;
import com.b2c2.challenge.domain.OrderSide;

import java.math.BigDecimal;
import java.util.Locale;
import java.util.Objects;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Parses the canonical text instructions written by Task 7. */
public final class OrderInstructionParser {
    private static final String POSITIVE_DECIMAL = "(\\d+(?:\\.\\d+)?)";
    private static final String ASSET_CODE = "([A-Za-z0-9]+)";
    private static final Pattern INSTRUCTION_PATTERN = Pattern.compile(
            "^(buy|sell)\\s+qty=" + POSITIVE_DECIMAL
                    + "\\s+" + ASSET_CODE
                    + "\\s+for\\s+price=" + POSITIVE_DECIMAL
                    + "\\s+" + ASSET_CODE + "$",
            Pattern.CASE_INSENSITIVE);

    public OrderInstruction parse(String line) {
        Objects.requireNonNull(line, "line must not be null");
        Matcher matcher = INSTRUCTION_PATTERN.matcher(line.strip());
        if (!matcher.matches()) {
            throw new IllegalArgumentException("Order does not match the Task 7 instruction format");
        }

        OrderSide side = OrderSide.valueOf(matcher.group(1).toUpperCase(Locale.ROOT));
        return new OrderInstruction(
                side,
                new BigDecimal(matcher.group(2)),
                matcher.group(3),
                new BigDecimal(matcher.group(4)),
                matcher.group(5));
    }
}
