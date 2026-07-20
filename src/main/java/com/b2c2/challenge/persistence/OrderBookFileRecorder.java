package com.b2c2.challenge.persistence;

import com.b2c2.challenge.config.RecordingConfig;
import com.b2c2.challenge.domain.OrderBookUpdate;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.time.Clock;
import java.util.Objects;
import java.util.function.Consumer;

/**
 * Asynchronously appends one NDJSON record per order-book update while preserving order.
 * A bounded queue applies backpressure instead of silently dropping market data.
 */
public final class OrderBookFileRecorder implements Consumer<OrderBookUpdate>, AutoCloseable {
    private static final String WRITER_THREAD_NAME = "order-book-file-writer";

    private final Clock clock;
    private final AsyncTextFileWriter<RecordedOrderBookUpdate> writer;

    public OrderBookFileRecorder(RecordingConfig config, ObjectMapper objectMapper) throws IOException {
        this(config, objectMapper, Clock.systemUTC());
    }

    OrderBookFileRecorder(RecordingConfig config, ObjectMapper objectMapper, Clock clock) throws IOException {
        Objects.requireNonNull(config, "config must not be null");
        Objects.requireNonNull(objectMapper, "objectMapper must not be null");
        this.clock = Objects.requireNonNull(clock, "clock must not be null");
        this.writer = new AsyncTextFileWriter<>(
                config.outputFile(),
                config.writerQueueCapacity(),
                WRITER_THREAD_NAME,
                objectMapper::writeValueAsString);
    }

    @Override
    public void accept(OrderBookUpdate update) {
        Objects.requireNonNull(update, "update must not be null");
        writer.append(RecordedOrderBookUpdate.from(update, clock.millis()));
    }

    @Override
    public void close() throws IOException {
        writer.close();
    }
}
