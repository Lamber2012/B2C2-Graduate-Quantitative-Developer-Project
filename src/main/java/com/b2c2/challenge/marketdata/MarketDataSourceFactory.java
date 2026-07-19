package com.b2c2.challenge.marketdata;

import com.b2c2.challenge.config.MarketDataConfig;
import com.b2c2.challenge.config.SourceSelectionConfig;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.net.http.HttpClient;
import java.util.Objects;

/** Creates the selected source without exposing transport decisions to downstream code. */
public final class MarketDataSourceFactory {
    private MarketDataSourceFactory() {
    }

    public static MarketDataSource create(
            SourceSelectionConfig sourceSelection,
            MarketDataConfig marketDataConfig,
            HttpClient httpClient,
            ObjectMapper objectMapper) {
        Objects.requireNonNull(sourceSelection, "sourceSelection must not be null");
        Objects.requireNonNull(objectMapper, "objectMapper must not be null");

        return switch (sourceSelection.sourceType()) {
            case BINANCE -> new BinanceWebSocketMarketDataSource(
                    Objects.requireNonNull(httpClient, "httpClient must not be null"),
                    Objects.requireNonNull(marketDataConfig, "marketDataConfig must not be null"),
                    new BinanceOrderBookParser(objectMapper));
            case FILE -> new FileMarketDataSource(sourceSelection.inputFile(), objectMapper);
        };
    }
}
