package com.b2c2.challenge.marketdata;

import com.b2c2.challenge.config.MarketDataConfig;
import com.b2c2.challenge.domain.OrderBookUpdate;

import java.net.http.HttpClient;
import java.net.http.WebSocket;
import java.util.Objects;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionStage;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Consumer;
import java.util.logging.Level;
import java.util.logging.Logger;

/** Binance partial-depth implementation using the JDK asynchronous WebSocket client. */
public final class BinanceWebSocketMarketDataSource implements MarketDataSource {
    private static final Logger LOGGER = Logger.getLogger(BinanceWebSocketMarketDataSource.class.getName());
    private static final int NORMAL_CLOSURE_STATUS = WebSocket.NORMAL_CLOSURE;

    private final HttpClient httpClient;
    private final MarketDataConfig config;
    private final BinanceOrderBookParser parser;
    private final AtomicBoolean started = new AtomicBoolean();
    private final AtomicReference<WebSocket> webSocket = new AtomicReference<>();
    private final CompletableFuture<Void> completion = new CompletableFuture<>();

    public BinanceWebSocketMarketDataSource(
            HttpClient httpClient,
            MarketDataConfig config,
            BinanceOrderBookParser parser) {
        this.httpClient = Objects.requireNonNull(httpClient);
        this.config = Objects.requireNonNull(config);
        this.parser = Objects.requireNonNull(parser);
    }

    @Override
    public CompletionStage<Void> start(Consumer<OrderBookUpdate> updateConsumer) {
        Objects.requireNonNull(updateConsumer);
        if (!started.compareAndSet(false, true)) {
            return CompletableFuture.failedStage(new IllegalStateException("Market data source already started"));
        }

        LOGGER.info(() -> "Connecting to Binance stream " + config.streamUri());
        return httpClient.newWebSocketBuilder()
                .buildAsync(config.streamUri(), new Listener(updateConsumer))
                .thenAccept(socket -> {
                    webSocket.set(socket);
                    LOGGER.info(() -> "Connected to Binance partial-depth stream for " + config.symbol());
                })
                .whenComplete((ignored, error) -> {
                    if (error != null) {
                        completion.completeExceptionally(error);
                    }
                });
    }

    @Override
    public CompletionStage<Void> completion() {
        return completion;
    }

    @Override
    public void close() {
        WebSocket socket = webSocket.getAndSet(null);
        if (socket == null) {
            completion.complete(null);
            return;
        }
        socket.sendClose(NORMAL_CLOSURE_STATUS, "Application shutdown")
                .whenComplete((ignored, error) -> {
                    if (error == null) {
                        completion.complete(null);
                    } else {
                        completion.completeExceptionally(error);
                    }
                });
    }

    private final class Listener implements WebSocket.Listener {
        private final Consumer<OrderBookUpdate> updateConsumer;
        private final StringBuilder messageBuffer = new StringBuilder();

        private Listener(Consumer<OrderBookUpdate> updateConsumer) {
            this.updateConsumer = updateConsumer;
        }

        @Override
        public void onOpen(WebSocket socket) {
            socket.request(1);
        }

        @Override
        public CompletionStage<?> onText(WebSocket socket, CharSequence data, boolean last) {
            messageBuffer.append(data);
            if (last) {
                String message = messageBuffer.toString();
                messageBuffer.setLength(0);
                OrderBookUpdate update;
                try {
                    update = parser.parse(config.symbol(), message);
                } catch (RuntimeException exception) {
                    LOGGER.log(Level.WARNING, "Discarding invalid Binance message", exception);
                    socket.request(1);
                    return null;
                }
                try {
                    updateConsumer.accept(update);
                } catch (RuntimeException exception) {
                    LOGGER.log(Level.SEVERE, "Order-book update processing failed", exception);
                    completion.completeExceptionally(exception);
                    socket.abort();
                    return null;
                }
            }
            socket.request(1);
            return null;
        }

        @Override
        public CompletionStage<?> onClose(WebSocket socket, int statusCode, String reason) {
            LOGGER.info(() -> "Binance WebSocket closed: status=" + statusCode + ", reason=" + reason);
            completion.complete(null);
            return null;
        }

        @Override
        public void onError(WebSocket socket, Throwable error) {
            LOGGER.log(Level.SEVERE, "Binance WebSocket failed", error);
            completion.completeExceptionally(error);
        }
    }
}
