package com.b2c2.challenge.persistence;

import com.b2c2.challenge.config.RecordingConfig;
import com.b2c2.challenge.domain.OrderBookUpdate;
import com.b2c2.challenge.domain.PriceLevel;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class OrderBookFileRecorderTest {
    private static final long FIXED_TIMESTAMP = 1_750_000_000_000L;

    @TempDir
    Path tempDirectory;

    private final ObjectMapper objectMapper = new ObjectMapper();
    private final Clock clock = Clock.fixed(Instant.ofEpochMilli(FIXED_TIMESTAMP), ZoneOffset.UTC);

    @Test
    void writesOneSelfContainedJsonObjectPerUpdateAndDrainsOnClose() throws Exception {
        Path outputFile = tempDirectory.resolve("nested").resolve("updates.ndjson");
        RecordingConfig config = new RecordingConfig(outputFile, 8);

        try (OrderBookFileRecorder recorder = new OrderBookFileRecorder(config, objectMapper, clock)) {
            recorder.accept(update(101L, "64562.60"));
            recorder.accept(update(102L, "64562.61"));
        }

        List<String> lines = Files.readAllLines(outputFile);
        assertEquals(2, lines.size());
        RecordedOrderBookUpdate first = objectMapper.readValue(lines.getFirst(), RecordedOrderBookUpdate.class);
        RecordedOrderBookUpdate second = objectMapper.readValue(lines.getLast(), RecordedOrderBookUpdate.class);
        assertEquals(FIXED_TIMESTAMP, first.receivedAtEpochMillis());
        assertEquals("BTCUSDT", first.symbol());
        assertEquals(101L, first.lastUpdateId());
        assertEquals(new BigDecimal("64562.60"), first.bids().getFirst().price());
        assertEquals(102L, second.lastUpdateId());
    }

    @Test
    void appendsAcrossRecordingSessions() throws Exception {
        Path outputFile = tempDirectory.resolve("updates.ndjson");
        RecordingConfig config = new RecordingConfig(outputFile, 8);

        try (OrderBookFileRecorder recorder = new OrderBookFileRecorder(config, objectMapper, clock)) {
            recorder.accept(update(1L, "100.00"));
        }
        try (OrderBookFileRecorder recorder = new OrderBookFileRecorder(config, objectMapper, clock)) {
            recorder.accept(update(2L, "101.00"));
        }

        assertEquals(2, Files.readAllLines(outputFile).size());
    }

    @Test
    void rejectsUpdatesAfterClose() throws Exception {
        OrderBookFileRecorder recorder = new OrderBookFileRecorder(
                new RecordingConfig(tempDirectory.resolve("updates.ndjson"), 8), objectMapper, clock);
        recorder.close();

        assertThrows(IllegalStateException.class, () -> recorder.accept(update(1L, "100.00")));
    }

    private static OrderBookUpdate update(long updateId, String bestBid) {
        return new OrderBookUpdate(
                "BTCUSDT",
                updateId,
                List.of(new PriceLevel(new BigDecimal(bestBid), new BigDecimal("1.25"))),
                List.of(new PriceLevel(new BigDecimal("64562.70"), new BigDecimal("0.75"))));
    }
}
