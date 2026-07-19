package com.b2c2.challenge.marketdata;

import com.b2c2.challenge.domain.OrderBookUpdate;
import com.b2c2.challenge.persistence.RecordedOrderBookUpdate;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.io.BufferedReader;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.util.Objects;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionStage;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Consumer;
import java.util.logging.Level;
import java.util.logging.Logger;

/** Streams Task 2 NDJSON records as normalized order-book updates. */
public final class FileMarketDataSource implements MarketDataSource {
    private static final Logger LOGGER = Logger.getLogger(FileMarketDataSource.class.getName());
    private static final String REPLAY_THREAD_NAME = "file-market-data-replay";

    private final Path inputFile;
    private final ObjectMapper objectMapper;
    private final AtomicBoolean started = new AtomicBoolean();
    private final AtomicBoolean closed = new AtomicBoolean();
    private final AtomicReference<BufferedReader> activeReader = new AtomicReference<>();
    private final AtomicReference<Thread> workerThread = new AtomicReference<>();
    private final CompletableFuture<Void> completion = new CompletableFuture<>();

    public FileMarketDataSource(Path inputFile, ObjectMapper objectMapper) {
        this.inputFile = Objects.requireNonNull(inputFile, "inputFile must not be null")
                .toAbsolutePath()
                .normalize();
        this.objectMapper = Objects.requireNonNull(objectMapper, "objectMapper must not be null");
    }

    @Override
    public CompletionStage<Void> start(Consumer<OrderBookUpdate> updateConsumer) {
        Objects.requireNonNull(updateConsumer, "updateConsumer must not be null");
        if (!started.compareAndSet(false, true)) {
            return CompletableFuture.failedStage(new IllegalStateException("Market data source already started"));
        }
        if (!Files.isRegularFile(inputFile) || !Files.isReadable(inputFile)) {
            IOException exception = new NoSuchFileException(inputFile.toString());
            completion.completeExceptionally(exception);
            return CompletableFuture.failedStage(exception);
        }

        LOGGER.info(() -> "Replaying order-book updates from " + inputFile);
        Thread worker = Thread.ofPlatform()
                .name(REPLAY_THREAD_NAME)
                .unstarted(() -> replay(updateConsumer));
        workerThread.set(worker);
        worker.start();
        return CompletableFuture.completedFuture(null);
    }

    @Override
    public CompletionStage<Void> completion() {
        return completion;
    }

    @Override
    public void close() {
        if (!closed.compareAndSet(false, true)) {
            return;
        }
        BufferedReader reader = activeReader.getAndSet(null);
        if (reader != null) {
            try {
                reader.close();
            } catch (IOException exception) {
                LOGGER.log(Level.WARNING, "Failed to close replay input", exception);
            }
        }
        Thread worker = workerThread.get();
        if (worker != null) {
            worker.interrupt();
        }
        completion.complete(null);
    }

    private void replay(Consumer<OrderBookUpdate> updateConsumer) {
        long lineNumber = 0L;
        try (BufferedReader reader = Files.newBufferedReader(inputFile, StandardCharsets.UTF_8)) {
            activeReader.set(reader);
            String line;
            while (!closed.get() && (line = reader.readLine()) != null) {
                lineNumber++;
                if (line.isBlank()) {
                    continue;
                }
                RecordedOrderBookUpdate recordedUpdate = parseLine(line, lineNumber);
                updateConsumer.accept(recordedUpdate.toOrderBookUpdate());
            }
            LOGGER.info(() -> "Completed order-book replay from " + inputFile);
            completion.complete(null);
        } catch (Exception exception) {
            if (closed.get()) {
                completion.complete(null);
            } else {
                completion.completeExceptionally(exception);
            }
        } finally {
            activeReader.set(null);
        }
    }

    private RecordedOrderBookUpdate parseLine(String line, long lineNumber) throws IOException {
        try {
            return objectMapper.readValue(line, RecordedOrderBookUpdate.class);
        } catch (IOException | RuntimeException exception) {
            throw new IOException("Invalid order-book record at line " + lineNumber + " in " + inputFile,
                    exception);
        }
    }
}
