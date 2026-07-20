package com.b2c2.challenge.config;

import org.junit.jupiter.api.Test;

import java.nio.file.Path;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class PnlConfigTest {
    @Test
    void defaultsToTheTaskSevenOrderOutputFile() {
        PnlConfig config = PnlConfig.from(new String[0], Map.of());

        assertEquals(Path.of("data", "orders.txt"), config.ordersInputFile());
    }

    @Test
    void readsTheEnvironmentWhenNoCommandLineValueExists() {
        PnlConfig config = PnlConfig.from(
                new String[0], Map.of("ORDERS_INPUT_FILE", "history/orders.txt"));

        assertEquals(Path.of("history", "orders.txt"), config.ordersInputFile());
    }

    @Test
    void commandLineOverridesTheEnvironment() {
        PnlConfig config = PnlConfig.from(
                new String[]{"--orders-input-file=cli/orders.txt"},
                Map.of("ORDERS_INPUT_FILE", "environment/orders.txt"));

        assertEquals(Path.of("cli", "orders.txt"), config.ordersInputFile());
    }

    @Test
    void rejectsBlankOrNullInputPaths() {
        assertThrows(IllegalArgumentException.class, () -> new PnlConfig(Path.of("")));
        assertThrows(NullPointerException.class, () -> new PnlConfig(null));
    }
}
