package com.b2c2.challenge.persistence;

import java.io.BufferedWriter;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.Objects;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;

/**
 * Appends serialized values on one writer thread while preserving order.
 * A bounded queue applies backpressure instead of dropping required records.
 */
final class AsyncTextFileWriter<T> implements AutoCloseable {
    private static final long QUEUE_OPERATION_WAIT_MILLIS = 100L;

    private final LineSerializer<T> serializer;
    private final BlockingQueue<WriteTask<T>> queue;
    private final Thread writerThread;
    private final AtomicBoolean closed = new AtomicBoolean();
    private final AtomicReference<IOException> writerFailure = new AtomicReference<>();

    AsyncTextFileWriter(
            Path outputFile,
            int queueCapacity,
            String writerThreadName,
            LineSerializer<T> serializer) throws IOException {
        Objects.requireNonNull(outputFile, "outputFile must not be null");
        if (queueCapacity <= 0) {
            throw new IllegalArgumentException("queueCapacity must be positive");
        }
        if (writerThreadName == null || writerThreadName.isBlank()) {
            throw new IllegalArgumentException("writerThreadName must not be blank");
        }
        this.serializer = Objects.requireNonNull(serializer, "serializer must not be null");
        this.queue = new ArrayBlockingQueue<>(queueCapacity);

        Path normalizedOutputFile = outputFile.toAbsolutePath().normalize();
        Path parent = normalizedOutputFile.getParent();
        if (parent != null) {
            Files.createDirectories(parent);
        }
        BufferedWriter writer = Files.newBufferedWriter(
                normalizedOutputFile,
                StandardCharsets.UTF_8,
                StandardOpenOption.CREATE,
                StandardOpenOption.WRITE,
                StandardOpenOption.APPEND);
        this.writerThread = Thread.ofPlatform()
                .name(writerThreadName)
                .unstarted(() -> writeLoop(writer));
        this.writerThread.start();
    }

    synchronized void append(T value) {
        Objects.requireNonNull(value, "value must not be null");
        ensureOpen();
        throwIfWriterFailed();
        WriteValue<T> writeValue = new WriteValue<>(value);
        try {
            while (!queue.offer(writeValue,
                    QUEUE_OPERATION_WAIT_MILLIS, TimeUnit.MILLISECONDS)) {
                throwIfWriterFailed();
            }
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Interrupted while enqueueing a file record", exception);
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
                            && !queue.offer(new Stop<>(),
                            QUEUE_OPERATION_WAIT_MILLIS, TimeUnit.MILLISECONDS)) {
                        // Wait for queued records to drain without hanging if the writer fails.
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
                WriteTask<T> task = queue.take();
                if (task instanceof Stop<?>) {
                    return;
                }
                T value = ((WriteValue<T>) task).value();
                writer.write(serializer.serialize(value));
                writer.newLine();
                writer.flush();
            }
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            writerFailure.compareAndSet(null, new IOException("File writer interrupted", exception));
        } catch (IOException exception) {
            writerFailure.compareAndSet(null, exception);
        } catch (RuntimeException exception) {
            writerFailure.compareAndSet(
                    null, new IOException("Failed to serialize a file record", exception));
        }
    }

    private void ensureOpen() {
        if (closed.get()) {
            throw new IllegalStateException("File writer is closed");
        }
    }

    private void throwIfWriterFailed() {
        IOException failure = writerFailure.get();
        if (failure != null) {
            throw new UncheckedIOException("Asynchronous file writer failed", failure);
        }
    }

    @FunctionalInterface
    interface LineSerializer<T> {
        String serialize(T value) throws IOException;
    }

    private sealed interface WriteTask<T> permits WriteValue, Stop {
    }

    private record WriteValue<T>(T value) implements WriteTask<T> {
    }

    private record Stop<T>() implements WriteTask<T> {
    }
}
