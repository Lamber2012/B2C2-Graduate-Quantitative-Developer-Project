package com.b2c2.challenge.processing;

import com.b2c2.challenge.domain.OrderBookUpdate;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class CompositeOrderBookUpdateConsumerTest {
    @Test
    void invokesEveryConsumerInConfiguredOrder() {
        List<String> calls = new ArrayList<>();
        CompositeOrderBookUpdateConsumer consumer = new CompositeOrderBookUpdateConsumer(List.of(
                ignored -> calls.add("log"),
                ignored -> calls.add("record")));

        consumer.accept(new OrderBookUpdate("BTCUSDT", 1L, List.of(), List.of()));

        assertEquals(List.of("log", "record"), calls);
    }
}
