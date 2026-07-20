package com.b2c2.challenge.pnl;

import com.b2c2.challenge.domain.OrderInstruction;
import com.b2c2.challenge.domain.OrderSide;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class OrderHistoryReaderTest {
    @TempDir
    Path tempDirectory;

    private final OrderHistoryReader reader = new OrderHistoryReader();

    @Test
    void streamsNonBlankInstructionsInFileOrder() throws Exception {
        Path inputFile = write(
                "buy qty=1 BTC for price=1000 USDT",
                "",
                "   ",
                "sell qty=1 BTC for price=1200 USDT");
        List<OrderInstruction> orders = new ArrayList<>();

        reader.read(inputFile, orders::add);

        assertEquals(List.of(OrderSide.BUY, OrderSide.SELL),
                orders.stream().map(OrderInstruction::side).toList());
    }

    @Test
    void reportsTheExactLineNumberOfMalformedText() throws Exception {
        Path inputFile = write(
                "buy qty=1 BTC for price=1000 USDT",
                "not an order",
                "sell qty=1 BTC for price=1200 USDT");

        IllegalArgumentException exception = assertThrows(
                IllegalArgumentException.class,
                () -> reader.read(inputFile, ignored -> { }));

        assertTrue(exception.getMessage().contains("line 2"));
    }

    @Test
    void reportsTheLineNumberWhenAParsedOrderViolatesCalculatorRules() throws Exception {
        Path inputFile = write(
                "buy qty=1 BTC for price=1000 USDT",
                "sell qty=1 ETH for price=1200 USDT");
        RealizedPnlCalculator calculator = new RealizedPnlCalculator();

        IllegalArgumentException exception = assertThrows(
                IllegalArgumentException.class,
                () -> reader.read(inputFile, calculator));

        assertTrue(exception.getMessage().contains("line 2"));
    }

    @Test
    void rejectsMissingOrNonRegularInput() {
        assertThrows(IOException.class,
                () -> reader.read(tempDirectory.resolve("missing.txt"), ignored -> { }));
        assertThrows(IOException.class,
                () -> reader.read(tempDirectory, ignored -> { }));
    }

    private Path write(String... lines) throws IOException {
        Path file = tempDirectory.resolve("orders.txt");
        Files.write(file, List.of(lines));
        return file;
    }
}
