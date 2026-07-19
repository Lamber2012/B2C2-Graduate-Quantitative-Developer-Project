package com.b2c2.challenge.config;

import java.nio.file.Path;
import java.util.Map;
import java.util.Objects;

/** Validated configuration for the Task 2 append-only market-data recording. */
public record RecordingConfig(Path outputFile, int writerQueueCapacity) {
    public static final Path DEFAULT_OUTPUT_FILE = Path.of("data", "order-book-updates.ndjson");
    public static final int DEFAULT_WRITER_QUEUE_CAPACITY = 1_024;

    public RecordingConfig {
        Objects.requireNonNull(outputFile, "outputFile must not be null");
        if (outputFile.toString().isBlank()) {
            throw new IllegalArgumentException("outputFile must not be blank");
        }
        if (writerQueueCapacity <= 0) {
            throw new IllegalArgumentException("writerQueueCapacity must be positive");
        }
        outputFile = outputFile.normalize();
    }

    public static RecordingConfig from(String[] arguments, Map<String, String> environment) {
        Map<String, String> options = CommandLineOptions.parse(arguments);
        String outputFile = value(options, environment, "output-file", "ORDER_BOOK_OUTPUT_FILE",
                DEFAULT_OUTPUT_FILE.toString());
        int queueCapacity = parseInteger(value(options, environment, "writer-queue-capacity",
                "ORDER_BOOK_WRITER_QUEUE_CAPACITY", Integer.toString(DEFAULT_WRITER_QUEUE_CAPACITY)),
                "writer-queue-capacity");
        return new RecordingConfig(Path.of(outputFile), queueCapacity);
    }

    private static String value(Map<String, String> options, Map<String, String> environment,
                                String option, String environmentVariable, String defaultValue) {
        return options.getOrDefault(option, environment.getOrDefault(environmentVariable, defaultValue));
    }

    private static int parseInteger(String value, String name) {
        try {
            return Integer.parseInt(value);
        } catch (NumberFormatException exception) {
            throw new IllegalArgumentException(name + " must be an integer", exception);
        }
    }
}
