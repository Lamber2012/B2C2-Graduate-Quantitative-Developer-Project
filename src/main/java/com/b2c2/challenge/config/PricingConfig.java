package com.b2c2.challenge.config;

import java.util.Map;

/** Validated configuration for order-book-derived price calculations. */
public record PricingConfig(int volumeWeightedLevels) {
    public static final int DEFAULT_VOLUME_WEIGHTED_LEVELS = MarketDataConfig.DEFAULT_DEPTH;

    public PricingConfig {
        if (volumeWeightedLevels <= 0) {
            throw new IllegalArgumentException("volumeWeightedLevels must be positive");
        }
    }

    public static PricingConfig from(String[] arguments, Map<String, String> environment) {
        Map<String, String> options = CommandLineOptions.parse(arguments);
        String configuredLevels = options.getOrDefault(
                "vwmp-levels",
                environment.getOrDefault(
                        "VWMP_LEVELS", Integer.toString(DEFAULT_VOLUME_WEIGHTED_LEVELS)));
        return new PricingConfig(parseInteger(configuredLevels));
    }

    public void validateAvailableDepth(int availableDepth) {
        if (volumeWeightedLevels > availableDepth) {
            throw new IllegalArgumentException(
                    "volumeWeightedLevels must not exceed live market depth " + availableDepth);
        }
    }

    private static int parseInteger(String value) {
        try {
            return Integer.parseInt(value);
        } catch (NumberFormatException exception) {
            throw new IllegalArgumentException("vwmp-levels must be an integer", exception);
        }
    }
}
