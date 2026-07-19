package com.b2c2.challenge.marketdata;

import com.b2c2.challenge.domain.OrderBookUpdate;

import java.util.concurrent.CompletionStage;
import java.util.function.Consumer;

/** Produces normalized order-book updates, independently of the transport used. */
public interface MarketDataSource extends AutoCloseable {
    CompletionStage<Void> start(Consumer<OrderBookUpdate> updateConsumer);

    CompletionStage<Void> completion();

    @Override
    void close();
}
