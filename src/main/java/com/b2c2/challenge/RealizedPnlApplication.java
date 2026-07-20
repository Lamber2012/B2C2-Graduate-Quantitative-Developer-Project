package com.b2c2.challenge;

import com.b2c2.challenge.config.PnlConfig;
import com.b2c2.challenge.pnl.OrderHistoryReader;
import com.b2c2.challenge.pnl.RealizedPnlCalculator;

import java.io.IOException;
import java.io.PrintStream;
import java.math.BigDecimal;
import java.util.Map;
import java.util.Objects;

/** Independent Task 8 command-line utility that prints one realized-PnL number. */
public final class RealizedPnlApplication {
    private static final int SUCCESS_EXIT_CODE = 0;
    private static final int INPUT_ERROR_EXIT_CODE = 2;
    private static final int FILE_ERROR_EXIT_CODE = 1;

    private RealizedPnlApplication() {
    }

    public static void main(String[] args) {
        int exitCode = run(args, System.getenv(), System.out, System.err);
        if (exitCode != SUCCESS_EXIT_CODE) {
            System.exit(exitCode);
        }
    }

    static int run(
            String[] args,
            Map<String, String> environment,
            PrintStream standardOutput,
            PrintStream errorOutput) {
        Objects.requireNonNull(standardOutput, "standardOutput must not be null");
        Objects.requireNonNull(errorOutput, "errorOutput must not be null");
        try {
            PnlConfig config = PnlConfig.from(args, environment);
            RealizedPnlCalculator calculator = new RealizedPnlCalculator();
            new OrderHistoryReader().read(config.ordersInputFile(), calculator);
            standardOutput.println(format(calculator.totalRealizedPnl()));
            return SUCCESS_EXIT_CODE;
        } catch (IllegalArgumentException exception) {
            errorOutput.println("Invalid order history: " + exception.getMessage());
            return INPUT_ERROR_EXIT_CODE;
        } catch (IOException exception) {
            errorOutput.println("Unable to read order history: " + exception.getMessage());
            return FILE_ERROR_EXIT_CODE;
        }
    }

    private static String format(BigDecimal value) {
        return value.signum() == 0
                ? BigDecimal.ZERO.toPlainString()
                : value.stripTrailingZeros().toPlainString();
    }
}
