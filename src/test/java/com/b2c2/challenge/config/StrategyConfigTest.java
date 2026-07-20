package com.b2c2.challenge.config;

import com.b2c2.challenge.domain.PriceMetric;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.nio.file.Path;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class StrategyConfigTest {
    @Test
    void usesDocumentedTaskSevenDefaults() {
        StrategyConfig config = StrategyConfig.from(new String[0], Map.of());

        assertAll(
                () -> assertEquals(decimal("30"), config.buyRsiThreshold()),
                () -> assertEquals(decimal("70"), config.sellRsiThreshold()),
                () -> assertEquals(BigDecimal.ONE, config.orderQuantity()),
                () -> assertEquals(PriceMetric.MID_PRICE, config.sourceMetric()),
                () -> assertEquals("BTC", config.baseAsset()),
                () -> assertEquals("USDT", config.quoteAsset()),
                () -> assertEquals(Path.of("data", "orders.txt"), config.ordersOutputFile()),
                () -> assertEquals(1_024, config.writerQueueCapacity()),
                () -> assertEquals("BTCUSDT", config.symbol()));
    }

    @Test
    void commandLineOverridesEnvironmentForEveryStrategySetting() {
        StrategyConfig config = StrategyConfig.from(
                new String[]{
                        "--buy-rsi-threshold=25.5",
                        "--sell-rsi-threshold=75.5",
                        "--order-quantity=0.25",
                        "--strategy-source-metric=volume-weighted-mid-price",
                        "--base-asset=eth",
                        "--quote-asset=usdt",
                        "--orders-output-file=custom/orders.txt",
                        "--order-writer-queue-capacity=32"
                },
                Map.ofEntries(
                        Map.entry("BUY_RSI_THRESHOLD", "20"),
                        Map.entry("SELL_RSI_THRESHOLD", "80"),
                        Map.entry("ORDER_QUANTITY", "2"),
                        Map.entry("STRATEGY_SOURCE_METRIC", "MID_PRICE"),
                        Map.entry("BASE_ASSET", "BTC"),
                        Map.entry("QUOTE_ASSET", "EUR"),
                        Map.entry("ORDERS_OUTPUT_FILE", "ignored.txt"),
                        Map.entry("ORDER_WRITER_QUEUE_CAPACITY", "16")));

        assertAll(
                () -> assertEquals(decimal("25.5"), config.buyRsiThreshold()),
                () -> assertEquals(decimal("75.5"), config.sellRsiThreshold()),
                () -> assertEquals(decimal("0.25"), config.orderQuantity()),
                () -> assertEquals(PriceMetric.VOLUME_WEIGHTED_MID_PRICE, config.sourceMetric()),
                () -> assertEquals("ETHUSDT", config.symbol()),
                () -> assertEquals(Path.of("custom", "orders.txt"), config.ordersOutputFile()),
                () -> assertEquals(32, config.writerQueueCapacity()));
    }

    @Test
    void rejectsThresholdsOutsideTheOpenRsiRange() {
        assertAll(
                () -> assertThrows(IllegalArgumentException.class,
                        () -> config("0", "70", "1")),
                () -> assertThrows(IllegalArgumentException.class,
                        () -> config("30", "100", "1")));
    }

    @Test
    void rejectsBuyThresholdThatIsNotBelowSellThreshold() {
        assertAll(
                () -> assertThrows(IllegalArgumentException.class,
                        () -> config("70", "70", "1")),
                () -> assertThrows(IllegalArgumentException.class,
                        () -> config("80", "70", "1")));
    }

    @Test
    void rejectsNonPositiveOrderQuantity() {
        assertThrows(IllegalArgumentException.class, () -> config("30", "70", "0"));
    }

    @Test
    void rejectsInvalidOrIdenticalAssetCodes() {
        assertAll(
                () -> assertThrows(IllegalArgumentException.class,
                        () -> new StrategyConfig(decimal("30"), decimal("70"), BigDecimal.ONE,
                                PriceMetric.MID_PRICE, "BT C", "USDT", Path.of("orders.txt"), 8)),
                () -> assertThrows(IllegalArgumentException.class,
                        () -> new StrategyConfig(decimal("30"), decimal("70"), BigDecimal.ONE,
                                PriceMetric.MID_PRICE, "BTC", "btc", Path.of("orders.txt"), 8)));
    }

    @Test
    void rejectsInvalidDecimalAndMetricConfiguration() {
        assertAll(
                () -> assertThrows(IllegalArgumentException.class,
                        () -> StrategyConfig.from(
                                new String[]{"--buy-rsi-threshold=thirty"}, Map.of())),
                () -> assertThrows(IllegalArgumentException.class,
                        () -> StrategyConfig.from(
                                new String[]{"--strategy-source-metric=last-traded-price"}, Map.of())));
    }

    @Test
    void rejectsNonPositiveOrNonIntegerQueueCapacity() {
        assertAll(
                () -> assertThrows(IllegalArgumentException.class,
                        () -> StrategyConfig.from(
                                new String[]{"--order-writer-queue-capacity=0"}, Map.of())),
                () -> assertThrows(IllegalArgumentException.class,
                        () -> StrategyConfig.from(
                                new String[]{"--order-writer-queue-capacity=many"}, Map.of())));
    }

    private static StrategyConfig config(String buyThreshold, String sellThreshold, String quantity) {
        return new StrategyConfig(
                decimal(buyThreshold),
                decimal(sellThreshold),
                decimal(quantity),
                PriceMetric.MID_PRICE,
                "BTC",
                "USDT",
                Path.of("orders.txt"),
                8);
    }

    private static BigDecimal decimal(String value) {
        return new BigDecimal(value);
    }
}
