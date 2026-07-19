package com.b2c2.challenge.processing;

import com.b2c2.challenge.domain.OrderBookUpdate;

import java.util.List;
import java.util.Objects;
import java.util.function.Consumer;

/** Delivers each update to every configured downstream component in a defined order. */
public final class CompositeOrderBookUpdateConsumer implements Consumer<OrderBookUpdate> {
    private final List<Consumer<OrderBookUpdate>> consumers;

    public CompositeOrderBookUpdateConsumer(List<Consumer<OrderBookUpdate>> consumers) {
        Objects.requireNonNull(consumers, "consumers must not be null");
        if (consumers.isEmpty()) {
            throw new IllegalArgumentException("at least one consumer is required");
        }
        this.consumers = List.copyOf(consumers);
        this.consumers.forEach(consumer -> Objects.requireNonNull(consumer, "consumer must not be null"));
    }

    @Override
    public void accept(OrderBookUpdate update) {
        consumers.forEach(consumer -> consumer.accept(update));
    }
}
