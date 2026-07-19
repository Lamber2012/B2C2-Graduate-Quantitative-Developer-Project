package com.b2c2.challenge.config;

import java.nio.file.Path;
import java.util.Map;
import java.util.Objects;

/** Selects either the live Binance source or a Task 2 NDJSON recording. */
public record SourceSelectionConfig(MarketDataSourceType sourceType, Path inputFile) {
    public static final MarketDataSourceType DEFAULT_SOURCE_TYPE = MarketDataSourceType.BINANCE;
    public static final Path DEFAULT_INPUT_FILE = RecordingConfig.DEFAULT_OUTPUT_FILE;

    public SourceSelectionConfig {
        Objects.requireNonNull(sourceType, "sourceType must not be null");
        Objects.requireNonNull(inputFile, "inputFile must not be null");
        if (inputFile.toString().isBlank()) {
            throw new IllegalArgumentException("inputFile must not be blank");
        }
        inputFile = inputFile.normalize();
    }

    public static SourceSelectionConfig from(String[] arguments, Map<String, String> environment) {
        Map<String, String> options = CommandLineOptions.parse(arguments);
        MarketDataSourceType sourceType = MarketDataSourceType.parse(value(
                options, environment, "source", "MARKET_DATA_SOURCE", DEFAULT_SOURCE_TYPE.name()));
        Path inputFile = Path.of(value(
                options, environment, "input-file", "ORDER_BOOK_INPUT_FILE", DEFAULT_INPUT_FILE.toString()));
        return new SourceSelectionConfig(sourceType, inputFile);
    }

    private static String value(Map<String, String> options, Map<String, String> environment,
                                String option, String environmentVariable, String defaultValue) {
        return options.getOrDefault(option, environment.getOrDefault(environmentVariable, defaultValue));
    }
}
