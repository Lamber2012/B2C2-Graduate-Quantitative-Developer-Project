package com.b2c2.challenge.pnl;

import com.b2c2.challenge.domain.OrderInstruction;

import java.io.BufferedReader;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Objects;
import java.util.function.Consumer;

/** Streams a Task 7 order file and reports invalid data with an exact line number. */
public final class OrderHistoryReader {
    private final OrderInstructionParser parser;

    public OrderHistoryReader() {
        this(new OrderInstructionParser());
    }

    OrderHistoryReader(OrderInstructionParser parser) {
        this.parser = Objects.requireNonNull(parser, "parser must not be null");
    }

    public void read(Path inputFile, Consumer<OrderInstruction> consumer) throws IOException {
        Objects.requireNonNull(inputFile, "inputFile must not be null");
        Objects.requireNonNull(consumer, "consumer must not be null");
        Path normalizedInputFile = inputFile.toAbsolutePath().normalize();
        if (!Files.isRegularFile(normalizedInputFile)) {
            throw new IOException("Order history is not a regular file: " + normalizedInputFile);
        }

        try (BufferedReader reader = Files.newBufferedReader(
                normalizedInputFile, StandardCharsets.UTF_8)) {
            String line;
            long lineNumber = 0;
            while ((line = reader.readLine()) != null) {
                lineNumber++;
                if (line.isBlank()) {
                    continue;
                }
                processLine(line, lineNumber, consumer);
            }
        }
    }

    private void processLine(
            String line,
            long lineNumber,
            Consumer<OrderInstruction> consumer) {
        try {
            consumer.accept(parser.parse(line));
        } catch (IllegalArgumentException exception) {
            throw new IllegalArgumentException(
                    "Invalid order history at line " + lineNumber + ": " + exception.getMessage(),
                    exception);
        }
    }
}
