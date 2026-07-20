package com.b2c2.challenge.persistence;

import com.b2c2.challenge.config.StrategyConfig;
import com.b2c2.challenge.domain.OrderSide;
import com.b2c2.challenge.domain.PriceMetric;
import com.b2c2.challenge.domain.TradingOrder;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class OrderFileRecorderTest {
    @TempDir
    Path tempDirectory;

    @Test
    void writesCanonicalInstructionsInOrderAndDrainsOnClose() throws Exception {
        Path outputFile = tempDirectory.resolve("nested").resolve("orders.txt");

        try (OrderFileRecorder recorder = new OrderFileRecorder(config(outputFile))) {
            recorder.accept(order(OrderSide.BUY, "1000", "20", 1L));
            recorder.accept(order(OrderSide.SELL, "1200", "80", 2L));
        }

        assertEquals(
                List.of(
                        "buy qty=1 BTC for price=1000 USDT",
                        "sell qty=1 BTC for price=1200 USDT"),
                Files.readAllLines(outputFile));
    }

    @Test
    void appendsAcrossApplicationSessions() throws Exception {
        Path outputFile = tempDirectory.resolve("orders.txt");

        try (OrderFileRecorder recorder = new OrderFileRecorder(config(outputFile))) {
            recorder.accept(order(OrderSide.BUY, "1000", "20", 1L));
        }
        try (OrderFileRecorder recorder = new OrderFileRecorder(config(outputFile))) {
            recorder.accept(order(OrderSide.SELL, "1200", "80", 2L));
        }

        assertEquals(2, Files.readAllLines(outputFile).size());
    }

    @Test
    void rejectsOrdersAfterClose() throws Exception {
        OrderFileRecorder recorder = new OrderFileRecorder(
                config(tempDirectory.resolve("orders.txt")));
        recorder.close();

        assertThrows(IllegalStateException.class,
                () -> recorder.accept(order(OrderSide.BUY, "1000", "20", 1L)));
    }

    private static StrategyConfig config(Path outputFile) {
        return new StrategyConfig(
                decimal("30"),
                decimal("70"),
                BigDecimal.ONE,
                PriceMetric.MID_PRICE,
                "BTC",
                "USDT",
                outputFile,
                8);
    }

    private static TradingOrder order(
            OrderSide side,
            String price,
            String rsi,
            long updateId) {
        return new TradingOrder(
                "BTCUSDT",
                updateId,
                side,
                BigDecimal.ONE,
                "BTC",
                decimal(price),
                "USDT",
                PriceMetric.MID_PRICE,
                decimal(rsi));
    }

    private static BigDecimal decimal(String value) {
        return new BigDecimal(value);
    }
}
