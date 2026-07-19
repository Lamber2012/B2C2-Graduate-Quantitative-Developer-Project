package com.b2c2.challenge.config;

import org.junit.jupiter.api.Test;

import java.nio.file.Path;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class SourceSelectionConfigTest {
    @Test
    void defaultsToLiveBinanceAndTaskTwoOutputFile() {
        SourceSelectionConfig config = SourceSelectionConfig.from(new String[0], Map.of());

        assertEquals(MarketDataSourceType.BINANCE, config.sourceType());
        assertEquals(Path.of("data", "order-book-updates.ndjson"), config.inputFile());
    }

    @Test
    void parsesFileSourceCaseInsensitively() {
        SourceSelectionConfig config = SourceSelectionConfig.from(
                new String[]{"--source=FiLe", "--input-file=data/replay.ndjson"}, Map.of());

        assertEquals(MarketDataSourceType.FILE, config.sourceType());
        assertEquals(Path.of("data", "replay.ndjson"), config.inputFile());
    }

    @Test
    void commandLineOverridesEnvironment() {
        SourceSelectionConfig config = SourceSelectionConfig.from(
                new String[]{"--source=file"},
                Map.of("MARKET_DATA_SOURCE", "binance", "ORDER_BOOK_INPUT_FILE", "environment.ndjson"));

        assertEquals(MarketDataSourceType.FILE, config.sourceType());
        assertEquals(Path.of("environment.ndjson"), config.inputFile());
    }

    @Test
    void rejectsUnknownSource() {
        assertThrows(IllegalArgumentException.class,
                () -> SourceSelectionConfig.from(new String[]{"--source=database"}, Map.of()));
    }
}
