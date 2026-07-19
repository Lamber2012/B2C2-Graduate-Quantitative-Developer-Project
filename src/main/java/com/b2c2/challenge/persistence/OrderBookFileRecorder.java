package com.b2c2.challenge.persistence;

import com.b2c2.challenge.config.RecordingConfig;
import com.b2c2.challenge.domain.OrderBookUpdate;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.io.BufferedWriter;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.Clock;
import java.util.Objects;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Consumer;

/**
 * Asynchronously appends one NDJSON record per order-book update while preserving order.
 * A bounded queue applies backpressure instead of silently dropping market data.
 */
public final class OrderBookFileRecorder implements Consumer<OrderBookUpdate>, AutoCloseable {
    private static final String WRITER_THREAD_NAME = "order-book-file-writer";
    private static final long QUEUE_OPERATION_WAIT_MILLIS = 100L;

    private final ObjectMapper objectMapper;
    private final Clock clock;
    private final BlockingQueue<WriteTask> queue;
    private final Thread writerThread;
    private final AtomicBoolean closed = new AtomicBoolean();
    private final AtomicReference<IOException> writerFailure = new AtomicReference<>();

    public OrderBookFileRecorder(RecordingConfig config, ObjectMapper objectMapper) throws IOException {
        this(config, objectMapper, Clock.systemUTC());
    }

    OrderBookFileRecorder(RecordingConfig config, ObjectMapper objectMapper, Clock clock) throws IOException {
        Objects.requireNonNull(config, "config must not be null");
        this.objectMapper = Objects.requireNonNull(objectMapper, "objectMapper must not be null");
        this.clock = Objects.requireNonNull(clock, "clock must not be null");
        this.queue = new ArrayBlockingQueue<>(config.writerQueueCapacity());

        Path outputFile = config.outputFile().toAbsolutePath().normalize();
        Path parent = outputFile.getParent();
        if (parent != null) {
            Files.createDirectories(parent);
        }
        BufferedWriter writer = Files.newBufferedWriter(
                outputFile,
                StandardCharsets.UTF_8,
                StandardOpenOption.CREATE,
                StandardOpenOption.WRITE,
                StandardOpenOption.APPEND);
        this.writerThread = Thread.ofPlatform()
                .name(WRITER_THREAD_NAME)
                .unstarted(() -> writeLoop(writer));
        this.writerThread.start();
    }

    @Override
    public synchronized void accept(OrderBookUpdate update) {
        Objects.requireNonNull(update, "update must not be null");
        ensureOpen();
        throwIfWriterFailed();
        try {
            WriteUpdate writeUpdate = new WriteUpdate(RecordedOrderBookUpdate.from(update, clock.millis()));
            while (!queue.offer(writeUpdate, QUEUE_OPERATION_WAIT_MILLIS, TimeUnit.MILLISECONDS)) {
                // Preserve every update, but re-check failures while applying bounded backpressure.
                throwIfWriterFailed();
            }
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Interrupted while enqueueing an order-book update", exception);
        }
        throwIfWriterFailed();
    }

    @Override
    public void close() throws IOException {
        synchronized (this) {
            if (!closed.compareAndSet(false, true)) {
                return;
            }
            if (writerThread.isAlive()) {
                try {
                    while (writerThread.isAlive()
                            && !queue.offer(Stop.INSTANCE, QUEUE_OPERATION_WAIT_MILLIS, TimeUnit.MILLISECONDS)) {
                        // Wait for queued data to drain without hanging if the writer fails.
                    }
                } catch (InterruptedException exception) {
                    Thread.currentThread().interrupt();
                    writerThread.interrupt();
                    throw new IOException("Interrupted while stopping the file writer", exception);
                }
            }
        }

        try {
            writerThread.join();
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            throw new IOException("Interrupted while waiting for the file writer", exception);
        }

        IOException failure = writerFailure.get();
        if (failure != null) {
            throw failure;
        }
    }

    private void writeLoop(BufferedWriter writer) {
        try (writer) {
            while (true) {
                WriteTask task = queue.take();
                if (task == Stop.INSTANCE) {
                    return;
                }
                RecordedOrderBookUpdate update = ((WriteUpdate) task).update();
                writer.write(objectMapper.writeValueAsString(update));
                writer.newLine();
                writer.flush();
            }
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            writerFailure.compareAndSet(null, new IOException("File writer interrupted", exception));
        } catch (IOException exception) {
            writerFailure.compareAndSet(null, exception);
        }
    }

    private void ensureOpen() {
        if (closed.get()) {
            throw new IllegalStateException("File recorder is closed");
        }
    }

    private void throwIfWriterFailed() {
        IOException failure = writerFailure.get();
        if (failure != null) {
            throw new UncheckedIOException("Order-book file writer failed", failure);
        }
    }

    private sealed interface WriteTask permits WriteUpdate, Stop {
    }

    private record WriteUpdate(RecordedOrderBookUpdate update) implements WriteTask {
    }

    private enum Stop implements WriteTask {
        INSTANCE
    }
}
