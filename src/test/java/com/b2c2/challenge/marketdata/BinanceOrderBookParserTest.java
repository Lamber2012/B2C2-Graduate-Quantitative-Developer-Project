package com.b2c2.challenge.marketdata;

import com.b2c2.challenge.domain.OrderBookUpdate;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class BinanceOrderBookParserTest {
    private final BinanceOrderBookParser parser = new BinanceOrderBookParser(new ObjectMapper());

    @Test
    void parsesBinancePartialDepthMessageWithoutLosingDecimalPrecision() {
        String json = """
                {
                  "lastUpdateId": 160,
                  "bids": [["0.00240000", "10.00000000"]],
                  "asks": [["0.00260000", "100.00000000"]]
                }
                """;

        OrderBookUpdate update = parser.parse("btcusdt", json);

        assertEquals("BTCUSDT", update.symbol());
        assertEquals(160L, update.lastUpdateId());
        assertEquals(new BigDecimal("0.00240000"), update.bids().getFirst().price());
        assertEquals(new BigDecimal("10.00000000"), update.bids().getFirst().quantity());
        assertEquals(new BigDecimal("0.00260000"), update.asks().getFirst().price());
    }

    @Test
    void rejectsMissingRequiredFields() {
        IllegalArgumentException error = assertThrows(
                IllegalArgumentException.class,
                () -> parser.parse("BTCUSDT", "{\"lastUpdateId\":160,\"bids\":[]}"));

        assertEquals("Missing required field: asks", error.getMessage());
    }

    @Test
    void rejectsMalformedPriceLevel() {
        assertThrows(IllegalArgumentException.class, () -> parser.parse(
                "BTCUSDT", "{\"lastUpdateId\":160,\"bids\":[[\"1\"]],\"asks\":[]}"));
    }
}
