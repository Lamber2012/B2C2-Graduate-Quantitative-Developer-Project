package com.b2c2.challenge;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RealizedPnlApplicationTest {
    @TempDir
    Path tempDirectory;

    @Test
    void printsOnlyTheAssignmentResultToStandardOutput() throws Exception {
        Path inputFile = write(
                "buy qty=1 BTC for price=1000 USDT",
                "sell qty=1 BTC for price=1200 USDT");
        CapturedOutput output = new CapturedOutput();

        int exitCode = output.run(inputFile);

        assertEquals(0, exitCode);
        assertEquals("200" + System.lineSeparator(), output.standardOutput());
        assertEquals("", output.errorOutput());
    }

    @Test
    void printsZeroForAnEmptyOrderHistory() throws Exception {
        Path inputFile = write();
        CapturedOutput output = new CapturedOutput();

        int exitCode = output.run(inputFile);

        assertEquals(0, exitCode);
        assertEquals("0" + System.lineSeparator(), output.standardOutput());
    }

    @Test
    void removesPresentationOnlyTrailingZerosFromTheSingleNumber() throws Exception {
        Path inputFile = write(
                "buy qty=0.5 BTC for price=10.0 USDT",
                "sell qty=0.5 BTC for price=20.0 USDT");
        CapturedOutput output = new CapturedOutput();

        int exitCode = output.run(inputFile);

        assertEquals(0, exitCode);
        assertEquals("5" + System.lineSeparator(), output.standardOutput());
    }

    @Test
    void sendsMalformedHistoryErrorsToStandardErrorOnly() throws Exception {
        Path inputFile = write(
                "buy qty=1 BTC for price=1000 USDT",
                "malformed");
        CapturedOutput output = new CapturedOutput();

        int exitCode = output.run(inputFile);

        assertEquals(2, exitCode);
        assertEquals("", output.standardOutput());
        assertTrue(output.errorOutput().contains("line 2"));
    }

    @Test
    void reportsMissingFilesWithoutWritingANumericResult() {
        CapturedOutput output = new CapturedOutput();

        int exitCode = output.run(tempDirectory.resolve("missing.txt"));

        assertEquals(1, exitCode);
        assertEquals("", output.standardOutput());
        assertTrue(output.errorOutput().contains("Unable to read order history"));
    }

    private Path write(String... lines) throws Exception {
        Path inputFile = tempDirectory.resolve("orders.txt");
        Files.write(inputFile, List.of(lines), StandardCharsets.UTF_8);
        return inputFile;
    }

    private static final class CapturedOutput {
        private final ByteArrayOutputStream standardOutput = new ByteArrayOutputStream();
        private final ByteArrayOutputStream errorOutput = new ByteArrayOutputStream();
        private final PrintStream standardPrintStream =
                new PrintStream(standardOutput, true, StandardCharsets.UTF_8);
        private final PrintStream errorPrintStream =
                new PrintStream(errorOutput, true, StandardCharsets.UTF_8);

        int run(Path inputFile) {
            return RealizedPnlApplication.run(
                    new String[]{"--orders-input-file=" + inputFile},
                    Map.of(),
                    standardPrintStream,
                    errorPrintStream);
        }

        String standardOutput() {
            return standardOutput.toString(StandardCharsets.UTF_8);
        }

        String errorOutput() {
            return errorOutput.toString(StandardCharsets.UTF_8);
        }
    }
}
