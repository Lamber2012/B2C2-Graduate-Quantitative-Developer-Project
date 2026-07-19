package com.b2c2.challenge.config;

import org.junit.jupiter.api.Test;

import java.nio.file.Path;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class RecordingConfigTest {
    @Test
    void usesDocumentedDefaults() {
        RecordingConfig config = RecordingConfig.from(new String[0], Map.of());

        assertEquals(Path.of("data", "order-book-updates.ndjson"), config.outputFile());
        assertEquals(1_024, config.writerQueueCapacity());
    }

    @Test
    void commandLineOverridesEnvironment() {
        RecordingConfig config = RecordingConfig.from(
                new String[]{"--output-file=command-line.ndjson", "--writer-queue-capacity=16"},
                Map.of("ORDER_BOOK_OUTPUT_FILE", "environment.ndjson"));

        assertEquals(Path.of("command-line.ndjson"), config.outputFile());
        assertEquals(16, config.writerQueueCapacity());
    }

    @Test
    void rejectsNonPositiveQueueCapacity() {
        assertThrows(IllegalArgumentException.class,
                () -> new RecordingConfig(Path.of("updates.ndjson"), 0));
    }
}
