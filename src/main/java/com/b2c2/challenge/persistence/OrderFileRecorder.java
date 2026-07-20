package com.b2c2.challenge.persistence;

import com.b2c2.challenge.config.StrategyConfig;
import com.b2c2.challenge.domain.TradingOrder;

import java.io.IOException;
import java.util.Objects;
import java.util.function.Consumer;

/** Asynchronously appends canonical Task 7 order instructions to a text file. */
public final class OrderFileRecorder implements Consumer<TradingOrder>, AutoCloseable {
    private static final String WRITER_THREAD_NAME = "order-file-writer";

    private final AsyncTextFileWriter<TradingOrder> writer;

    public OrderFileRecorder(StrategyConfig config) throws IOException {
        Objects.requireNonNull(config, "config must not be null");
        this.writer = new AsyncTextFileWriter<>(
                config.ordersOutputFile(),
                config.writerQueueCapacity(),
                WRITER_THREAD_NAME,
                TradingOrder::toInstruction);
    }

    @Override
    public void accept(TradingOrder order) {
        writer.append(order);
    }

    @Override
    public void close() throws IOException {
        writer.close();
    }
}
