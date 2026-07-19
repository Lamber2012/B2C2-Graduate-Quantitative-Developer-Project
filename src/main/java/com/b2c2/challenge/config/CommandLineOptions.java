package com.b2c2.challenge.config;

import java.util.Arrays;
import java.util.Map;
import java.util.stream.Collectors;

final class CommandLineOptions {
    private CommandLineOptions() {
    }

    static Map<String, String> parse(String[] arguments) {
        return Arrays.stream(arguments)
                .map(CommandLineOptions::parseArgument)
                .collect(Collectors.toUnmodifiableMap(Map.Entry::getKey, Map.Entry::getValue));
    }

    private static Map.Entry<String, String> parseArgument(String argument) {
        if (!argument.startsWith("--") || !argument.contains("=")) {
            throw new IllegalArgumentException("Expected argument in --name=value form: " + argument);
        }
        int separator = argument.indexOf('=');
        String name = argument.substring(2, separator);
        String value = argument.substring(separator + 1);
        if (name.isBlank() || value.isBlank()) {
            throw new IllegalArgumentException("Argument name and value must not be blank: " + argument);
        }
        return Map.entry(name, value);
    }
}
