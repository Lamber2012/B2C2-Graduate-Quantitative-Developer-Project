# B2C2 Graduate Quantitative Developer Take-Home Test

This repository currently implements Tasks 1 through 6 of the trading framework:

- Task 1 subscribes to Binance partial order-book updates at depth 5 and 1000 ms,
  then logs every update.
- Task 2 saves every normalized live update to an append-only text file.
- Task 3 allows the same feed pipeline to use either live Binance data or a local
  Task 2 recording.
- Task 4 calculates and logs the mid price for every normalized order-book update.
- Task 5 calculates a configurable N-level volume-weighted mid price (VWMP).
- Task 6 calculates independent rolling RSI values for mid price and VWMP.

## Task 1 interpretation

The Binance partial book-depth stream publishes the current top N bid and ask levels.
It is not the diff-depth stream used to reconstruct a complete local order book. The
default raw stream is:

```text
wss://stream.binance.com:443/ws/btcusdt@depth5
```

The 1000 ms frequency is implicit; Binance only requires the `@100ms` suffix for the
faster option. Each message contains `lastUpdateId`, `bids`, and `asks`. Each price
level is represented as a `[price, quantity]` pair.

## Task 2 interpretation and file format

Each normalized `OrderBookUpdate` is stored as one UTF-8 JSON object per line (NDJSON).
NDJSON is a text format that:

- remains readable while the process is running;
- can be streamed without loading the entire history into memory;
- gives every update an unambiguous record boundary;
- provides a stable input format for Task 3 file replay.

Example:

```json
{"receivedAtEpochMillis":1752930000000,"symbol":"BTCUSDT","lastUpdateId":123,"bids":[{"price":64562.60,"quantity":1.25}],"asks":[{"price":64562.70,"quantity":0.75}]}
```

`receivedAtEpochMillis` captures local ingestion time so a later enhancement can
reproduce recorded pacing. Live recording is append-only by default, so restarting the
application does not destroy previously captured market data.

## Task 3 interpretation

The application supports two interchangeable upstream transports:

- `binance`: connect to the live Binance WebSocket, normalize, log, and record updates;
- `file`: stream a local Task 2 NDJSON recording, normalize it back to
  `OrderBookUpdate`, and log it through the same downstream pipeline.

The file source reads line by line instead of loading the whole file, preserves file
order, skips blank lines, and completes normally at end-of-file. A malformed record is
terminal and reports its exact line number; silently skipping corrupt market data would
make later calculations misleading.

The assignment does not specify replay timing. File mode therefore replays as fast as
the downstream consumer can process it. The recorded timestamp is retained so original
cadence or a speed multiplier can be added later without changing the file format.

File mode does not write updates back to the Task 2 input file. Reading and appending to
the same file could create an infinite replay loop. Console logging remains identical
for both sources.

## Task 4 interpretation

For every normalized order-book update, the mid price is calculated as:

```text
mid price = (best bid price + best ask price) / 2
```

Binance partial-depth snapshots are ordered best-to-worst, so the first bid and first
ask are the top-of-book levels. The calculation is constant time and intentionally uses
only those two prices; quantities and deeper levels do not affect the Task 4 formula.

Prices use `BigDecimal`. Division by two is exact in decimal arithmetic, so the result
is not rounded or forced to a presentation scale. For example, bid `100.00` and ask
`100.01` produce `100.005`, retaining information required by later indicators. An
update with an empty bid or ask side is rejected before calculation because its mid
price is undefined.

## Task 5 interpretation

The assignment leaves the precise multi-level VWMP formula open. This implementation
treats each selected bid and ask level as a displayed `(price, quantity)` observation:

```text
VWMP(N) = sum(bidPrice[i] * bidQty[i] + askPrice[i] * askQty[i])
          ---------------------------------------------------------
                    sum(bidQty[i] + askQty[i])
```

The sums include exactly the first N levels on both sides. A larger displayed quantity
therefore gives its own level price greater influence. This is deliberately not the
opposite-side weighting used by a predictive microprice. With equal bid and ask quantity
at N=1, VWMP reduces to the Task 4 mid price.

N defaults to 5 and is configurable. Live mode rejects N greater than the subscribed
Binance depth before connecting; every update is also checked for enough bid and ask
levels before any weighted arithmetic. Zero total quantity is rejected before division.
Non-terminating decimal results use the standard `MathContext.DECIMAL128` precision and
half-even rounding policy.

## Task 6 interpretation

RSI is calculated over an exact rolling window of price changes:

```text
change = currentPrice - previousPrice
gain   = max(change, 0)
loss   = max(-change, 0)
RS     = averageGain / averageLoss
RSI    = 100 - (100 / (1 + RS))
```

The default period is 14 changes, so 15 prices are required before the first result.
This follows the task wording strictly even though each example lists only 14 prices
(13 changes). The examples are treated as demonstrations of the all-gain and all-loss
boundary results. A flat window has no gain and no loss and is defined as neutral RSI 50.

The task asks for a rolling window, so this implementation uses simple rolling averages
rather than Wilder's recursively smoothed averages. Running gain/loss totals and a
bounded deque make each update O(1). `MID_PRICE` and `VOLUME_WEIGHTED_MID_PRICE` maintain
separate state per symbol; mixing them would create artificial changes.

## Architecture

```text
TradingApplication (composition only)
  -> SourceSelectionConfig
  -> PricingConfig
  -> IndicatorConfig
  -> MarketDataSourceFactory
       -> BINANCE: BinanceWebSocketMarketDataSource
       |               -> BinanceOrderBookParser
       |
       -> FILE:    FileMarketDataSource
                       -> RecordedOrderBookUpdate parser
  -> OrderBookUpdate / PriceLevel
  -> CompositeOrderBookUpdateConsumer
       -> OrderBookUpdateLogger        (both sources)
       -> OrderBookPriceProcessor       (both sources)
            -> MidPriceCalculator
            -> VolumeWeightedMidPriceCalculator
            -> CalculatedPriceLogger
            -> RsiProcessor             (keyed by symbol and price metric)
                 -> RsiCalculator
                 -> RsiLogger
       -> OrderBookFileRecorder        (live source only)
            -> bounded queue
            -> single file-writer thread
```

### Decisions and rationale

- Both transports implement `MarketDataSource` and emit the same immutable
  `OrderBookUpdate`. Downstream code is source-agnostic (Liskov Substitution and
  Dependency Inversion).
- `MarketDataSourceFactory` owns transport selection, keeping conditionals out of
  indicators and strategy code (Open/Closed).
- WebSocket transport, file replay, Binance parsing, console logging, persistence, and
  composition have separate responsibilities (Single Responsibility).
- The JDK `HttpClient`/`WebSocket` is asynchronous and avoids another network library.
- Prices and quantities use `BigDecimal` to avoid binary floating-point error.
- `MidPriceCalculator` is a pure calculation component: it performs no logging, file
  access, networking, or shared-state mutation, making the business formula deterministic
  and independently testable.
- `OrderBookPriceProcessor` calculates each configured price metric once and distributes
  a contextual `CalculatedPrice`. Task 5 adds another calculator, and Task 6 subscribes
  to both calculated-price streams without changing the market-data sources.
- `RsiProcessor` keys state by `(symbol, PriceMetric)`, preventing MID_PRICE and VWMP (or
  different symbols) from contaminating each other's rolling changes.
- `RsiCalculator` stores only the configured number of changes and updates running gain
  and loss totals, giving O(1) work per price and O(period) memory.
- VWMP level count is configuration rather than a magic number. The calculator performs
  one bounded pass over N bid/ask pairs, giving O(N) time and O(1) extra space.
- Empty bid/ask validation happens before applying the formula; undefined prices never
  enter downstream indicator or strategy state.
- Domain records are immutable and defensively copy lists, making them safe to pass
  between components and threads.
- File replay has a dedicated worker thread and streams one line at a time, so memory
  usage does not grow with recording size.
- `OrderBookFileRecorder` has one writer thread, preserving update order and keeping
  disk I/O off the WebSocket callback.
- Its queue is bounded to prevent unbounded heap growth. If disk cannot keep up,
  backpressure is applied instead of silently dropping required updates.
- Each completed JSON line is flushed. This improves observability and limits loss on
  abnormal termination; it does not claim filesystem-level `fsync` durability.
- Storage and replay failures are terminal. Continuing with missing or corrupt data
  would violate Tasks 2 and 3.
- Command-line values override environment variables, which override validated defaults.

## Requirements

- JDK 21
- Maven 3.9+
- Network access to `stream.binance.com:443` for live mode

## Build and test

```powershell
mvn test
mvn package
```

## Run Task 1 and Task 2: live Binance

Live Binance is the default source:

```powershell
java -jar target/trading-framework-1.0.0-SNAPSHOT.jar
```

Equivalent explicit command:

```powershell
java -jar target/trading-framework-1.0.0-SNAPSHOT.jar `
  --source=binance `
  --symbol=BTCUSDT `
  --depth=5 `
  --update-interval-ms=1000 `
  --output-file=data/order-book-updates.ndjson `
  --writer-queue-capacity=1024
```

Stop with `Ctrl+C`. The shutdown hook closes the WebSocket, drains the writer queue,
and closes the file.

## Run Task 3: local file replay

Replay the default Task 2 file:

```powershell
java -jar target/trading-framework-1.0.0-SNAPSHOT.jar --source=file
```

Replay a specified file:

```powershell
java -jar target/trading-framework-1.0.0-SNAPSHOT.jar `
  --source=file `
  --input-file=data/task2-verification.ndjson
```

The program logs every record using the same `ORDER_BOOK_UPDATE` format as live mode,
then exits normally when it reaches end-of-file.

## Run Task 4: mid price

Mid-price calculation is part of the shared downstream pipeline, so it runs for both
live Binance data and file replay without an additional option. Each valid update emits:

```text
CALCULATED_PRICE metric=MID_PRICE symbol=BTCUSDT lastUpdateId=123 value=64562.60500000
```

For a deterministic demonstration, replay a Task 2 recording:

```powershell
java -jar target/trading-framework-1.0.0-SNAPSHOT.jar `
  --source=file `
  --input-file=data/task2-verification.ndjson
```

## Run Task 5: volume-weighted mid price

Both price calculators run for every update. In addition to `MID_PRICE`, the default
five-level configuration emits:

```text
CALCULATED_PRICE metric=VOLUME_WEIGHTED_MID_PRICE symbol=BTCUSDT lastUpdateId=123 value=64562.60123456789
```

N defaults to 5. Choose a smaller value for a file with fewer recorded levels:

```powershell
java -jar target/trading-framework-1.0.0-SNAPSHOT.jar `
  --source=file `
  --input-file=data/task2-verification.ndjson `
  --vwmp-levels=3
```

For live Binance mode, `--vwmp-levels` must not exceed the configured `--depth`; this is
validated before establishing the WebSocket connection.

## Run Task 6: RSI

RSI consumes both calculated-price streams. After each stream has accumulated its own
14 changes, every subsequent price emits an independent result such as:

```text
RSI sourceMetric=MID_PRICE period=14 symbol=BTCUSDT lastUpdateId=123 value=61.25
RSI sourceMetric=VOLUME_WEIGHTED_MID_PRICE period=14 symbol=BTCUSDT lastUpdateId=123 value=58.75
```

With the default period, the first 14 prices warm the window and the 15th price produces
the first RSI. Replay a recording with the required period explicitly shown:

```powershell
java -jar target/trading-framework-1.0.0-SNAPSHOT.jar `
  --source=file `
  --input-file=data/task2-verification.ndjson `
  --rsi-period=14
```

## Configuration

Source selection:

- `--source=binance|file` / `MARKET_DATA_SOURCE`
- `--input-file=<path>` / `ORDER_BOOK_INPUT_FILE`

Live Binance:

- `--symbol=<symbol>` / `BINANCE_SYMBOL`
- `--depth=5|10|20` / `BINANCE_DEPTH`
- `--update-interval-ms=100|1000` / `BINANCE_UPDATE_INTERVAL_MS`
- `--websocket-base-uri=<wss-uri>` / `BINANCE_WEBSOCKET_BASE_URI`

Task 2 recording:

- `--output-file=<path>` / `ORDER_BOOK_OUTPUT_FILE`
- `--writer-queue-capacity=<positive integer>` /
  `ORDER_BOOK_WRITER_QUEUE_CAPACITY`

Task 4 and Task 5 pricing:

- `--vwmp-levels=<positive integer>` / `VWMP_LEVELS` (default: `5`)

Task 6 indicator:

- `--rsi-period=<positive integer>` / `RSI_PERIOD` (default: `14`)

## Testing scope

Tests cover source selection and precedence, factory selection, live stream URI
construction, Binance parameter validation, decimal precision, required JSON fields,
malformed price levels, ordered file replay, blank lines, missing input, corrupt input
with line numbers, duplicate subscriptions, downstream consumer ordering, NDJSON
content, append semantics, nested directory creation, bounded-queue draining on close,
rejection of writes after closure, mid-price metric identity, arithmetic correctness,
sub-tick decimal precision, top-level selection, empty-side validation, and single
calculation with delivery to multiple price consumers.

Task 5 tests additionally cover configuration precedence, live-depth validation, exact
quantity weighting, larger-quantity influence, N-level truncation, repeating-decimal
precision, insufficient bid/ask depth, zero total quantity, and two-metric publication.

Task 6 tests additionally cover warm-up timing, all-gain/all-loss boundaries, flat and
mixed windows, DECIMAL128 precision, expired-change removal, continuous output, result
invariants, configuration, multiple consumers, and symbol/price-metric state isolation.

Live Binance connectivity is kept out of deterministic unit tests and checked manually
as an integration test. File integration is checked using captured live Binance data.

## Assumptions and known limitations

- The task does not specify a symbol, so `BTCUSDT` is the default.
- File replay is immediate because the assignment does not define replay speed.
- File mode logs but does not re-record its input, preventing a read/append loop.
- A 14-change RSI requires 15 prices; no partially warmed value is emitted.
- A window with zero total gain and zero total loss is defined as neutral RSI 50.
- VWMP weights each selected level price by its own displayed quantity; it does not use
  opposite-side quantity weighting associated with microprice variants.
- Reconnection is not explicitly required by Tasks 1 through 6. A production feed would
  use bounded exponential-backoff reconnection and account for Binance connection
  limits.
- Per-record flushing favors correctness and observability at the required one-update-
  per-second rate. Higher-rate production feeds would make batching and durability
  policy configurable.
- `java.util.logging` is adequate for console output here. Production deployment would
  use a structured asynchronous logging backend.

## AI tool usage

AI tools were used to discuss architecture, review edge cases, explain Java and Maven,
troubleshoot connectivity, and generate an initial implementation. Every design and code
decision must be reviewed, understood, and tested by the candidate before submission.

### Prompts used

1. `请你检查文件夹目录下的题目文件，并向我简述。`
2. `帮我检查一下我有无符合该项目标准的JDK，如何在cursor里做java？`
3. `什么是Maven？它有什么作用，为什么要用这个？`
4. `就task1，详细和我解释，题目本身和解题思路。然后直接开始创建java文件实现。`
5. `进一步实现task2，将题目本身和实现思路详述。`
6. `目前继续进行task3，保持现在的解释清晰度。`
7. `继续进行task4的实现，并加入合理的单元测试。注意保证代码的可读性和解释流程与方法。`
8. `很好，请你继续task5。`
9. `继续做task6，保持test的高质量以及整个流程的清晰度，代码的可读性。`
