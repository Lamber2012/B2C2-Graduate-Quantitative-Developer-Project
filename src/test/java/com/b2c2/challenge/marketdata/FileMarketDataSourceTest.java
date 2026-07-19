package com.b2c2.challenge.marketdata;

import com.b2c2.challenge.domain.OrderBookUpdate;
import com.b2c2.challenge.domain.PriceLevel;
import com.b2c2.challenge.persistence.RecordedOrderBookUpdate;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletionException;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class FileMarketDataSourceTest {
    @TempDir
    Path tempDirectory;

    private final ObjectMapper objectMapper = new ObjectMapper();

    @Test
    void streamsEveryNonBlankRecordInFileOrder() throws Exception {
        Path inputFile = tempDirectory.resolve("updates.ndjson");
        String first = objectMapper.writeValueAsString(record(101L, "100.00"));
        String second = objectMapper.writeValueAsString(record(102L, "101.00"));
        Files.writeString(inputFile, first + System.lineSeparator() + System.lineSeparator() + second);

        List<OrderBookUpdate> updates = new ArrayList<>();
        try (FileMarketDataSource source = new FileMarketDataSource(inputFile, objectMapper)) {
            source.start(updates::add).toCompletableFuture().join();
            source.completion().toCompletableFuture().join();
        }

        assertEquals(2, updates.size());
        assertEquals(List.of(101L, 102L), updates.stream().map(OrderBookUpdate::lastUpdateId).toList());
        assertEquals(new BigDecimal("100.00"), updates.getFirst().bids().getFirst().price());
    }

    @Test
    void failsStartForMissingInputFile() {
        Path missingFile = tempDirectory.resolve("missing.ndjson");

        try (FileMarketDataSource source = new FileMarketDataSource(missingFile, objectMapper)) {
            CompletionException exception = assertThrows(
                    CompletionException.class,
                    () -> source.start(ignored -> { }).toCompletableFuture().join());

            assertInstanceOf(NoSuchFileException.class, exception.getCause());
        }
    }

    @Test
    void reportsTheLineNumberOfMalformedInput() throws Exception {
        Path inputFile = tempDirectory.resolve("invalid.ndjson");
        String valid = objectMapper.writeValueAsString(record(101L, "100.00"));
        Files.writeString(inputFile, valid + System.lineSeparator() + "{not-json}");

        try (FileMarketDataSource source = new FileMarketDataSource(inputFile, objectMapper)) {
            source.start(ignored -> { }).toCompletableFuture().join();
            CompletionException exception = assertThrows(
                    CompletionException.class,
                    () -> source.completion().toCompletableFuture().join());

            assertTrue(exception.getCause().getMessage().contains("line 2"));
        }
    }

    @Test
    void rejectsASecondSubscription() throws Exception {
        Path inputFile = tempDirectory.resolve("empty.ndjson");
        Files.writeString(inputFile, "");

        try (FileMarketDataSource source = new FileMarketDataSource(inputFile, objectMapper)) {
            source.start(ignored -> { }).toCompletableFuture().join();
            source.completion().toCompletableFuture().join();

            assertThrows(CompletionException.class,
                    () -> source.start(ignored -> { }).toCompletableFuture().join());
        }
    }

    private static RecordedOrderBookUpdate record(long updateId, String bidPrice) {
        return new RecordedOrderBookUpdate(
                1_750_000_000_000L + updateId,
                "BTCUSDT",
                updateId,
                List.of(new PriceLevel(new BigDecimal(bidPrice), new BigDecimal("1.25"))),
                List.of(new PriceLevel(new BigDecimal("102.00"), new BigDecimal("0.75"))));
    }
}
