package com.b2c2.challenge;

import com.b2c2.challenge.config.IndicatorConfig;
import com.b2c2.challenge.config.MarketDataConfig;
import com.b2c2.challenge.config.MarketDataSourceType;
import com.b2c2.challenge.config.PricingConfig;
import com.b2c2.challenge.config.RecordingConfig;
import com.b2c2.challenge.config.SourceSelectionConfig;
import com.b2c2.challenge.config.StrategyConfig;
import com.b2c2.challenge.domain.OrderBookUpdate;
import com.b2c2.challenge.logging.CalculatedPriceLogger;
import com.b2c2.challenge.logging.OrderBookUpdateLogger;
import com.b2c2.challenge.logging.RsiLogger;
import com.b2c2.challenge.logging.TradingOrderLogger;
import com.b2c2.challenge.marketdata.MarketDataSource;
import com.b2c2.challenge.marketdata.MarketDataSourceFactory;
import com.b2c2.challenge.persistence.OrderBookFileRecorder;
import com.b2c2.challenge.persistence.OrderFileRecorder;
import com.b2c2.challenge.pricing.MidPriceCalculator;
import com.b2c2.challenge.pricing.VolumeWeightedMidPriceCalculator;
import com.b2c2.challenge.processing.CompositeOrderBookUpdateConsumer;
import com.b2c2.challenge.processing.OrderBookPriceProcessor;
import com.b2c2.challenge.processing.RsiProcessor;
import com.b2c2.challenge.processing.TradingStrategyProcessor;
import com.b2c2.challenge.strategy.RsiThresholdStrategy;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.net.http.HttpClient;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletionException;
import java.util.function.Consumer;
import java.util.logging.Level;
import java.util.logging.Logger;

/** Composition root for Tasks 1 through 7. */
public final class TradingApplication {
    private static final Logger LOGGER = Logger.getLogger(TradingApplication.class.getName());
    private static final Duration CONNECTION_TIMEOUT = Duration.ofSeconds(10);

    private TradingApplication() {
    }

    public static void main(String[] args) {
        try {
            MarketDataConfig marketDataConfig = MarketDataConfig.from(args, System.getenv());
            RecordingConfig recordingConfig = RecordingConfig.from(args, System.getenv());
            SourceSelectionConfig sourceSelection = SourceSelectionConfig.from(args, System.getenv());
            PricingConfig pricingConfig = PricingConfig.from(args, System.getenv());
            IndicatorConfig indicatorConfig = IndicatorConfig.from(args, System.getenv());
            StrategyConfig strategyConfig = StrategyConfig.from(args, System.getenv());
            validateConfiguration(sourceSelection, marketDataConfig, pricingConfig, strategyConfig);
            ObjectMapper objectMapper = new ObjectMapper();
            HttpClient httpClient = createHttpClient(sourceSelection);

            OrderBookFileRecorder recorder = createRecorder(sourceSelection, recordingConfig, objectMapper);
            try (recorder;
                 OrderFileRecorder orderRecorder = new OrderFileRecorder(strategyConfig);
                 MarketDataSource source = MarketDataSourceFactory.create(
                         sourceSelection, marketDataConfig, httpClient, objectMapper)) {
                Thread shutdownHook = new Thread(
                        () -> closeOnShutdown(source, recorder, orderRecorder),
                        "application-shutdown");
                Runtime.getRuntime().addShutdownHook(shutdownHook);
                try {
                    source.start(createPipeline(
                                    recorder,
                                    orderRecorder,
                                    pricingConfig,
                                    indicatorConfig,
                                    strategyConfig))
                            .toCompletableFuture().join();
                    source.completion().toCompletableFuture().join();
                } finally {
                    removeShutdownHook(shutdownHook);
                }
            }
        } catch (IllegalArgumentException exception) {
            LOGGER.log(Level.SEVERE, "Invalid configuration: " + exception.getMessage());
            System.exit(2);
        } catch (CompletionException exception) {
            LOGGER.log(Level.SEVERE, "Market data feed terminated unexpectedly", exception.getCause());
            System.exit(1);
        } catch (IOException exception) {
            LOGGER.log(Level.SEVERE, "File recording failed", exception);
            System.exit(1);
        }
    }

    private static HttpClient createHttpClient(SourceSelectionConfig sourceSelection) {
        if (sourceSelection.sourceType() == MarketDataSourceType.FILE) {
            return null;
        }
        return HttpClient.newBuilder()
                .connectTimeout(CONNECTION_TIMEOUT)
                .build();
    }

    private static OrderBookFileRecorder createRecorder(
            SourceSelectionConfig sourceSelection,
            RecordingConfig recordingConfig,
            ObjectMapper objectMapper) throws IOException {
        if (sourceSelection.sourceType() == MarketDataSourceType.FILE) {
            return null;
        }
        return new OrderBookFileRecorder(recordingConfig, objectMapper);
    }

    private static Consumer<OrderBookUpdate> createPipeline(
            OrderBookFileRecorder recorder,
            OrderFileRecorder orderRecorder,
            PricingConfig pricingConfig,
            IndicatorConfig indicatorConfig,
            StrategyConfig strategyConfig) {
        List<Consumer<OrderBookUpdate>> consumers = new ArrayList<>();
        consumers.add(new OrderBookUpdateLogger());

        TradingStrategyProcessor strategyProcessor = new TradingStrategyProcessor(
                new RsiThresholdStrategy(strategyConfig),
                List.of(new TradingOrderLogger(), orderRecorder));
        RsiProcessor rsiProcessor = new RsiProcessor(
                indicatorConfig.rsiPeriod(),
                List.of(new RsiLogger(), strategyProcessor));
        consumers.add(new OrderBookPriceProcessor(
                List.of(
                        new MidPriceCalculator(),
                        new VolumeWeightedMidPriceCalculator(pricingConfig.volumeWeightedLevels())),
                List.of(new CalculatedPriceLogger(), rsiProcessor)));
        if (recorder != null) {
            consumers.add(recorder);
        }
        return new CompositeOrderBookUpdateConsumer(consumers);
    }

    private static void validateConfiguration(
            SourceSelectionConfig sourceSelection,
            MarketDataConfig marketDataConfig,
            PricingConfig pricingConfig,
            StrategyConfig strategyConfig) {
        if (sourceSelection.sourceType() == MarketDataSourceType.BINANCE) {
            pricingConfig.validateAvailableDepth(marketDataConfig.depth());
        }
        if (!marketDataConfig.symbol().equals(strategyConfig.symbol())) {
            throw new IllegalArgumentException(
                    "market-data symbol must equal configured baseAsset + quoteAsset");
        }
    }

    private static void closeOnShutdown(
            MarketDataSource source,
            OrderBookFileRecorder recorder,
            OrderFileRecorder orderRecorder) {
        source.close();
        closeOrderRecorder(orderRecorder);
        closeMarketDataRecorder(recorder);
    }

    private static void closeOrderRecorder(OrderFileRecorder recorder) {
        try {
            recorder.close();
        } catch (IOException exception) {
            LOGGER.log(Level.SEVERE, "Failed to flush generated orders during shutdown", exception);
        }
    }

    private static void closeMarketDataRecorder(OrderBookFileRecorder recorder) {
        if (recorder == null) {
            return;
        }
        try {
            recorder.close();
        } catch (IOException exception) {
            LOGGER.log(Level.SEVERE, "Failed to flush the order-book recording during shutdown", exception);
        }
    }

    private static void removeShutdownHook(Thread shutdownHook) {
        try {
            Runtime.getRuntime().removeShutdownHook(shutdownHook);
        } catch (IllegalStateException ignored) {
            // JVM shutdown is already in progress, so the registered hook owns cleanup.
        }
    }
}
