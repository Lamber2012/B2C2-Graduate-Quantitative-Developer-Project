package com.b2c2.challenge.marketdata;

import com.b2c2.challenge.config.MarketDataConfig;
import com.b2c2.challenge.config.MarketDataSourceType;
import com.b2c2.challenge.config.SourceSelectionConfig;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

import java.net.URI;
import java.net.http.HttpClient;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertInstanceOf;

class MarketDataSourceFactoryTest {
    private final ObjectMapper objectMapper = new ObjectMapper();

    @Test
    void createsFileSourceWhenSelected() {
        MarketDataSource source = MarketDataSourceFactory.create(
                new SourceSelectionConfig(MarketDataSourceType.FILE, Path.of("replay.ndjson")),
                null,
                null,
                objectMapper);

        assertInstanceOf(FileMarketDataSource.class, source);
        source.close();
    }

    @Test
    void createsBinanceSourceWhenSelected() {
        MarketDataSource source = MarketDataSourceFactory.create(
                new SourceSelectionConfig(MarketDataSourceType.BINANCE, Path.of("unused.ndjson")),
                new MarketDataConfig(
                        URI.create("wss://stream.binance.com:443/ws/"), "BTCUSDT", 5, 1_000),
                HttpClient.newHttpClient(),
                objectMapper);

        assertInstanceOf(BinanceWebSocketMarketDataSource.class, source);
        source.close();
    }
}
