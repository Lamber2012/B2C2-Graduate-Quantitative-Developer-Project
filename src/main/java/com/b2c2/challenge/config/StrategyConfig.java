package com.b2c2.challenge.config;

import com.b2c2.challenge.domain.PriceMetric;

import java.math.BigDecimal;
import java.nio.file.Path;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;

/** Validated configuration for the Task 7 RSI threshold strategy and order output. */
public record StrategyConfig(
        BigDecimal buyRsiThreshold,
        BigDecimal sellRsiThreshold,
        BigDecimal orderQuantity,
        PriceMetric sourceMetric,
        String baseAsset,
        String quoteAsset,
        Path ordersOutputFile,
        int writerQueueCapacity) {

    public static final BigDecimal DEFAULT_BUY_RSI_THRESHOLD = new BigDecimal("30");
    public static final BigDecimal DEFAULT_SELL_RSI_THRESHOLD = new BigDecimal("70");
    public static final BigDecimal DEFAULT_ORDER_QUANTITY = BigDecimal.ONE;
    public static final PriceMetric DEFAULT_SOURCE_METRIC = PriceMetric.MID_PRICE;
    public static final String DEFAULT_BASE_ASSET = "BTC";
    public static final String DEFAULT_QUOTE_ASSET = "USDT";
    public static final Path DEFAULT_ORDERS_OUTPUT_FILE = Path.of("data", "orders.txt");
    public static final int DEFAULT_WRITER_QUEUE_CAPACITY = 1_024;

    private static final BigDecimal MINIMUM_RSI = BigDecimal.ZERO;
    private static final BigDecimal MAXIMUM_RSI = BigDecimal.valueOf(100);

    public StrategyConfig {
        Objects.requireNonNull(buyRsiThreshold, "buyRsiThreshold must not be null");
        Objects.requireNonNull(sellRsiThreshold, "sellRsiThreshold must not be null");
        Objects.requireNonNull(orderQuantity, "orderQuantity must not be null");
        Objects.requireNonNull(sourceMetric, "sourceMetric must not be null");
        Objects.requireNonNull(baseAsset, "baseAsset must not be null");
        Objects.requireNonNull(quoteAsset, "quoteAsset must not be null");
        Objects.requireNonNull(ordersOutputFile, "ordersOutputFile must not be null");

        if (buyRsiThreshold.compareTo(MINIMUM_RSI) <= 0
                || buyRsiThreshold.compareTo(MAXIMUM_RSI) >= 0) {
            throw new IllegalArgumentException("buyRsiThreshold must be between 0 and 100 exclusive");
        }
        if (sellRsiThreshold.compareTo(MINIMUM_RSI) <= 0
                || sellRsiThreshold.compareTo(MAXIMUM_RSI) >= 0) {
            throw new IllegalArgumentException("sellRsiThreshold must be between 0 and 100 exclusive");
        }
        if (buyRsiThreshold.compareTo(sellRsiThreshold) >= 0) {
            throw new IllegalArgumentException("buyRsiThreshold must be less than sellRsiThreshold");
        }
        if (orderQuantity.signum() <= 0) {
            throw new IllegalArgumentException("orderQuantity must be positive");
        }
        if (!isAssetCode(baseAsset)) {
            throw new IllegalArgumentException("baseAsset must contain only letters and digits");
        }
        if (!isAssetCode(quoteAsset)) {
            throw new IllegalArgumentException("quoteAsset must contain only letters and digits");
        }
        baseAsset = baseAsset.toUpperCase(Locale.ROOT);
        quoteAsset = quoteAsset.toUpperCase(Locale.ROOT);
        if (baseAsset.equals(quoteAsset)) {
            throw new IllegalArgumentException("baseAsset and quoteAsset must be different");
        }
        if (ordersOutputFile.toString().isBlank()) {
            throw new IllegalArgumentException("ordersOutputFile must not be blank");
        }
        if (writerQueueCapacity <= 0) {
            throw new IllegalArgumentException("writerQueueCapacity must be positive");
        }
        ordersOutputFile = ordersOutputFile.normalize();
    }

    public static StrategyConfig from(String[] arguments, Map<String, String> environment) {
        Map<String, String> options = CommandLineOptions.parse(arguments);
        return new StrategyConfig(
                parseDecimal(value(options, environment, "buy-rsi-threshold",
                        "BUY_RSI_THRESHOLD", DEFAULT_BUY_RSI_THRESHOLD.toPlainString()),
                        "buy-rsi-threshold"),
                parseDecimal(value(options, environment, "sell-rsi-threshold",
                        "SELL_RSI_THRESHOLD", DEFAULT_SELL_RSI_THRESHOLD.toPlainString()),
                        "sell-rsi-threshold"),
                parseDecimal(value(options, environment, "order-quantity",
                        "ORDER_QUANTITY", DEFAULT_ORDER_QUANTITY.toPlainString()),
                        "order-quantity"),
                parseMetric(value(options, environment, "strategy-source-metric",
                        "STRATEGY_SOURCE_METRIC", DEFAULT_SOURCE_METRIC.name())),
                value(options, environment, "base-asset", "BASE_ASSET", DEFAULT_BASE_ASSET),
                value(options, environment, "quote-asset", "QUOTE_ASSET", DEFAULT_QUOTE_ASSET),
                Path.of(value(options, environment, "orders-output-file",
                        "ORDERS_OUTPUT_FILE", DEFAULT_ORDERS_OUTPUT_FILE.toString())),
                parseInteger(value(options, environment, "order-writer-queue-capacity",
                        "ORDER_WRITER_QUEUE_CAPACITY",
                        Integer.toString(DEFAULT_WRITER_QUEUE_CAPACITY)),
                        "order-writer-queue-capacity"));
    }

    public String symbol() {
        return baseAsset + quoteAsset;
    }

    private static boolean isAssetCode(String value) {
        return !value.isBlank() && value.matches("[A-Za-z0-9]+");
    }

    private static String value(
            Map<String, String> options,
            Map<String, String> environment,
            String option,
            String environmentVariable,
            String defaultValue) {
        return options.getOrDefault(option, environment.getOrDefault(environmentVariable, defaultValue));
    }

    private static BigDecimal parseDecimal(String value, String name) {
        try {
            return new BigDecimal(value);
        } catch (NumberFormatException exception) {
            throw new IllegalArgumentException(name + " must be a decimal number", exception);
        }
    }

    private static int parseInteger(String value, String name) {
        try {
            return Integer.parseInt(value);
        } catch (NumberFormatException exception) {
            throw new IllegalArgumentException(name + " must be an integer", exception);
        }
    }

    private static PriceMetric parseMetric(String value) {
        try {
            return PriceMetric.valueOf(value.strip().replace('-', '_').toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException exception) {
            throw new IllegalArgumentException(
                    "strategy-source-metric must be MID_PRICE or VOLUME_WEIGHTED_MID_PRICE",
                    exception);
        }
    }
}
