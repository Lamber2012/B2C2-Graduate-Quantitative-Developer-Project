package com.b2c2.challenge.config;

import java.util.Map;

/** Validated configuration for stateful market indicators. */
public record IndicatorConfig(int rsiPeriod) {
    public static final int DEFAULT_RSI_PERIOD = 14;

    public IndicatorConfig {
        if (rsiPeriod <= 0) {
            throw new IllegalArgumentException("rsiPeriod must be positive");
        }
    }

    public static IndicatorConfig from(String[] arguments, Map<String, String> environment) {
        Map<String, String> options = CommandLineOptions.parse(arguments);
        String configuredPeriod = options.getOrDefault(
                "rsi-period",
                environment.getOrDefault("RSI_PERIOD", Integer.toString(DEFAULT_RSI_PERIOD)));
        return new IndicatorConfig(parseInteger(configuredPeriod));
    }

    private static int parseInteger(String value) {
        try {
            return Integer.parseInt(value);
        } catch (NumberFormatException exception) {
            throw new IllegalArgumentException("rsi-period must be an integer", exception);
        }
    }
}
