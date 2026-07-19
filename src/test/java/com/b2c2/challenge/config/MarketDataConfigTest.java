package com.b2c2.challenge.config;

import org.junit.jupiter.api.Test;

import java.net.URI;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class MarketDataConfigTest {
    @Test
    void createsTaskOneStreamUriWithImplicitOneSecondFrequency() {
        MarketDataConfig config = new MarketDataConfig(
                URI.create("wss://stream.binance.com:9443/ws/"), "BTCUSDT", 5, 1_000);

        assertEquals(URI.create("wss://stream.binance.com:9443/ws/btcusdt@depth5"), config.streamUri());
    }

    @Test
    void addsExplicitSuffixForOneHundredMillisecondFrequency() {
        MarketDataConfig config = new MarketDataConfig(
                URI.create("wss://stream.binance.com:9443/ws/"), "ETHUSDT", 10, 100);

        assertEquals(URI.create("wss://stream.binance.com:9443/ws/ethusdt@depth10@100ms"), config.streamUri());
    }

    @Test
    void commandLineOverridesEnvironment() {
        MarketDataConfig config = MarketDataConfig.from(
                new String[]{"--symbol=ETHUSDT"}, Map.of("BINANCE_SYMBOL", "BNBUSDT"));

        assertEquals("ETHUSDT", config.symbol());
    }

    @Test
    void rejectsUnsupportedDepth() {
        assertThrows(IllegalArgumentException.class, () -> new MarketDataConfig(
                URI.create("wss://stream.binance.com:9443/ws/"), "BTCUSDT", 7, 1_000));
    }
}
