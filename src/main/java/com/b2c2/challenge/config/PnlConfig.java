package com.b2c2.challenge.config;

import java.nio.file.Path;
import java.util.Map;
import java.util.Objects;

/** Validated input configuration for the Task 8 realized-PnL utility. */
public record PnlConfig(Path ordersInputFile) {
    public static final Path DEFAULT_ORDERS_INPUT_FILE = StrategyConfig.DEFAULT_ORDERS_OUTPUT_FILE;

    public PnlConfig {
        Objects.requireNonNull(ordersInputFile, "ordersInputFile must not be null");
        if (ordersInputFile.toString().isBlank()) {
            throw new IllegalArgumentException("ordersInputFile must not be blank");
        }
        ordersInputFile = ordersInputFile.normalize();
    }

    public static PnlConfig from(String[] arguments, Map<String, String> environment) {
        Objects.requireNonNull(arguments, "arguments must not be null");
        Objects.requireNonNull(environment, "environment must not be null");
        Map<String, String> options = CommandLineOptions.parse(arguments);
        String inputFile = options.getOrDefault(
                "orders-input-file",
                environment.getOrDefault(
                        "ORDERS_INPUT_FILE", DEFAULT_ORDERS_INPUT_FILE.toString()));
        return new PnlConfig(Path.of(inputFile));
    }
}
