package com.b2c2.challenge.config;

import java.util.Locale;

/** Supported upstream market-data transports. */
public enum MarketDataSourceType {
    BINANCE,
    FILE;

    public static MarketDataSourceType parse(String value) {
        try {
            return valueOf(value.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException exception) {
            throw new IllegalArgumentException("source must be one of: binance, file", exception);
        }
    }
}
