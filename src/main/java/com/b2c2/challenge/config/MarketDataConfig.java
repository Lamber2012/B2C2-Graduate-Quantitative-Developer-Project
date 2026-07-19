package com.b2c2.challenge.config;

import java.net.URI;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/** Validated runtime configuration for Binance partial book-depth market data. */
public record MarketDataConfig(
        URI websocketBaseUri,
        String symbol,
        int depth,
        int updateIntervalMillis) {

    public static final URI DEFAULT_WEBSOCKET_BASE_URI = URI.create("wss://stream.binance.com:443/ws/");
    public static final String DEFAULT_SYMBOL = "BTCUSDT";
    public static final int DEFAULT_DEPTH = 5;
    public static final int DEFAULT_UPDATE_INTERVAL_MILLIS = 1_000;
    public static final int FAST_UPDATE_INTERVAL_MILLIS = 100;

    private static final Set<Integer> SUPPORTED_DEPTHS = Set.of(5, 10, 20);
    private static final Set<Integer> SUPPORTED_UPDATE_INTERVALS =
            Set.of(FAST_UPDATE_INTERVAL_MILLIS, DEFAULT_UPDATE_INTERVAL_MILLIS);

    public MarketDataConfig {
        Objects.requireNonNull(websocketBaseUri, "websocketBaseUri must not be null");
        Objects.requireNonNull(symbol, "symbol must not be null");
        if (!"wss".equalsIgnoreCase(websocketBaseUri.getScheme())) {
            throw new IllegalArgumentException("websocketBaseUri must use wss");
        }
        if (symbol.isBlank() || !symbol.matches("[A-Za-z0-9]+")) {
            throw new IllegalArgumentException("symbol must contain only letters and digits");
        }
        if (!SUPPORTED_DEPTHS.contains(depth)) {
            throw new IllegalArgumentException("depth must be one of " + SUPPORTED_DEPTHS);
        }
        if (!SUPPORTED_UPDATE_INTERVALS.contains(updateIntervalMillis)) {
            throw new IllegalArgumentException(
                    "updateIntervalMillis must be one of " + SUPPORTED_UPDATE_INTERVALS);
        }
        symbol = symbol.toUpperCase(Locale.ROOT);
    }

    public static MarketDataConfig from(String[] arguments, Map<String, String> environment) {
        Map<String, String> options = CommandLineOptions.parse(arguments);
        URI baseUri = URI.create(value(options, environment, "websocket-base-uri", "BINANCE_WEBSOCKET_BASE_URI",
                DEFAULT_WEBSOCKET_BASE_URI.toString()));
        String symbol = value(options, environment, "symbol", "BINANCE_SYMBOL", DEFAULT_SYMBOL);
        int depth = parseInteger(value(options, environment, "depth", "BINANCE_DEPTH",
                Integer.toString(DEFAULT_DEPTH)), "depth");
        int interval = parseInteger(value(options, environment, "update-interval-ms", "BINANCE_UPDATE_INTERVAL_MS",
                Integer.toString(DEFAULT_UPDATE_INTERVAL_MILLIS)), "update-interval-ms");
        return new MarketDataConfig(baseUri, symbol, depth, interval);
    }

    public URI streamUri() {
        String streamName = symbol.toLowerCase(Locale.ROOT) + "@depth" + depth;
        if (updateIntervalMillis == 100) {
            streamName += "@100ms";
        }
        String separator = websocketBaseUri.toString().endsWith("/") ? "" : "/";
        return URI.create(websocketBaseUri + separator + streamName);
    }

    private static String value(Map<String, String> options, Map<String, String> environment,
                                String option, String environmentVariable, String defaultValue) {
        return options.getOrDefault(option, environment.getOrDefault(environmentVariable, defaultValue));
    }

    private static int parseInteger(String value, String name) {
        try {
            return Integer.parseInt(value);
        } catch (NumberFormatException exception) {
            throw new IllegalArgumentException(name + " must be an integer", exception);
        }
    }
}
