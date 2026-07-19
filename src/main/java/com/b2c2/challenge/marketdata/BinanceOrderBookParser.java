package com.b2c2.challenge.marketdata;

import com.b2c2.challenge.domain.OrderBookUpdate;
import com.b2c2.challenge.domain.PriceLevel;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/** Converts Binance-specific JSON into the transport-independent domain model. */
public final class BinanceOrderBookParser {
    private static final String LAST_UPDATE_ID_FIELD = "lastUpdateId";
    private static final String BIDS_FIELD = "bids";
    private static final String ASKS_FIELD = "asks";

    private final ObjectMapper objectMapper;

    public BinanceOrderBookParser(ObjectMapper objectMapper) {
        this.objectMapper = Objects.requireNonNull(objectMapper);
    }

    public OrderBookUpdate parse(String symbol, String json) {
        try {
            JsonNode root = objectMapper.readTree(json);
            long lastUpdateId = required(root, LAST_UPDATE_ID_FIELD).longValue();
            return new OrderBookUpdate(
                    symbol,
                    lastUpdateId,
                    parseLevels(required(root, BIDS_FIELD), BIDS_FIELD),
                    parseLevels(required(root, ASKS_FIELD), ASKS_FIELD));
        } catch (JsonProcessingException exception) {
            throw new IllegalArgumentException("Invalid Binance order-book JSON", exception);
        }
    }

    private static List<PriceLevel> parseLevels(JsonNode node, String fieldName) {
        if (!node.isArray()) {
            throw new IllegalArgumentException(fieldName + " must be an array");
        }
        List<PriceLevel> levels = new ArrayList<>(node.size());
        for (JsonNode level : node) {
            if (!level.isArray() || level.size() != 2) {
                throw new IllegalArgumentException(fieldName + " entries must be [price, quantity] pairs");
            }
            try {
                levels.add(new PriceLevel(new BigDecimal(level.get(0).asText()),
                        new BigDecimal(level.get(1).asText())));
            } catch (NumberFormatException exception) {
                throw new IllegalArgumentException(fieldName + " contains a non-decimal value", exception);
            }
        }
        return levels;
    }

    private static JsonNode required(JsonNode root, String fieldName) {
        JsonNode value = root.get(fieldName);
        if (value == null || value.isNull()) {
            throw new IllegalArgumentException("Missing required field: " + fieldName);
        }
        return value;
    }
}
