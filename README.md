# B2C2 Graduate Quantitative Developer Take-Home Test

This repository currently implements Tasks 1 through 8 of the trading framework:

- Task 1 subscribes to Binance partial order-book updates at depth 5 and 1000 ms,
  then logs every update.
- Task 2 saves every normalized live update to an append-only text file.
- Task 3 allows the same feed pipeline to use either live Binance data or a local
  Task 2 recording.
- Task 4 calculates and logs the mid price for every normalized order-book update.
- Task 5 calculates a configurable N-level volume-weighted mid price (VWMP).
- Task 6 calculates independent rolling RSI values for mid price and VWMP.
- Task 7 converts configured RSI threshold signals into append-only order instructions.
- Task 8 parses the order history and calculates total realized profit and loss (PnL).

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

## Task 7 interpretation

Task 7 consumes a fully warmed-up `RsiCalculation`; it does not recalculate RSI. The
RSI result now carries the exact `sourcePrice` that was added to the rolling window and
produced that result. This prevents an order from accidentally using a later price or a
price from the other metric stream.

For the configured symbol and price metric, the strategy is:

```text
if RSI < buyThreshold:   BUY  configured quantity at sourcePrice
if RSI > sellThreshold:  SELL configured quantity at sourcePrice
otherwise:               no order
```

The defaults are the task values `buyThreshold = 30`, `sellThreshold = 70`, and
`quantity = 1`. Comparisons use `BigDecimal.compareTo`, so the inequalities are strict:
RSI exactly equal to 30 or 70 produces no order. All conditions are checked before the
immutable `TradingOrder` is constructed or sent to downstream consumers.

Task 6 produces separate RSI streams for `MID_PRICE` and
`VOLUME_WEIGHTED_MID_PRICE`. Acting on both by default would create two independent
orders for one order-book update, so Task 7 selects one configurable source metric;
`MID_PRICE` is the documented default. Signals for any other metric or symbol are
ignored.

Each qualifying RSI calculation independently produces one instruction. The task does
not specify threshold-crossing, cooldown, position, or risk-management rules, so none
are added implicitly. The application does not place a Binance order. It logs and
appends the canonical UTF-8 instruction to a text file:

```text
buy qty=1 BTC for price=1000 USDT
sell qty=1 BTC for price=1200 USDT
```

Quantity, thresholds, source metric, asset codes, output path, and writer queue capacity
are validated configuration rather than hard-coded strategy state. The order writer
shares the same bounded, single-writer design as market-data recording, preserving
instruction order without performing disk I/O on the market-data callback.

## Task 8 interpretation

Task 8 is an independent utility that streams the canonical Task 7 text file one line at
a time. Blank lines are ignored; malformed instructions fail with their exact line
number. The full history is never loaded into memory.

The task specifies the simple long example:

```text
buy  qty=1 at 1000
sell qty=1 at 1200
realized PnL = (1200 - 1000) * 1 = 200
```

For multiple and partial quantities, the assignment does not define a cost-basis method.
This implementation uses first-in, first-out (FIFO) open lots. For each matched quantity
`q`, the exact formulas are:

```text
close a long:  realized PnL = (sellPrice - buyPrice) * q
close a short: realized PnL = (shortSalePrice - buybackPrice) * q

total realized PnL = sum(realized PnL for every matched quantity)
```

An opposite-side order first closes the oldest open lots. If its quantity is larger than
the open position, the remainder opens a lot in the new direction. Unmatched long or
short lots remain open and contribute zero realized PnL; unrealized PnL is outside Task
8.

All quantity, price, multiplication, and addition operations use `BigDecimal` without a
rounding context, so finite decimal inputs are preserved exactly. Following the task
example, instruction prices are treated as fill prices. Fees, slippage, funding, and
mark-to-market valuation are not specified and are therefore excluded.

A single numeric result cannot meaningfully add different quote currencies. The
calculator therefore validates the asset pair before changing position state and rejects
a mixed-pair history. The CLI writes only the normalized number to standard output;
diagnostics go to standard error with a non-zero exit code.

Task 8 is deliberately separate from `TradingApplication`. It reads the completed Task 7
history and does not modify or add branches to the live market-data, pricing, RSI, or
order-generation pipeline.

## Architecture

```text
TradingApplication (composition only)
  -> SourceSelectionConfig / PricingConfig / IndicatorConfig / StrategyConfig
  -> MarketDataSourceFactory
       -> BINANCE: BinanceWebSocketMarketDataSource
       |               -> BinanceOrderBookParser
       |
       -> FILE:    FileMarketDataSource
                       -> RecordedOrderBookUpdate parser
  -> OrderBookUpdate / PriceLevel
  -> CompositeOrderBookUpdateConsumer
       -> OrderBookUpdateLogger         (both sources)
       -> OrderBookPriceProcessor       (both sources)
            -> MidPriceCalculator
            -> VolumeWeightedMidPriceCalculator
            -> CalculatedPriceLogger
            -> RsiProcessor             (keyed by symbol and price metric)
                 -> RsiCalculator
                 -> RsiLogger
                 -> TradingStrategyProcessor
                      -> RsiThresholdStrategy
                      -> TradingOrderLogger
                      -> OrderFileRecorder        (both sources)
                           -> AsyncTextFileWriter
       -> OrderBookFileRecorder         (live source only)
            -> AsyncTextFileWriter
                 -> bounded queue
                 -> single file-writer thread

RealizedPnlApplication                 (independent Task 8 utility)
  -> PnlConfig
  -> OrderHistoryReader                (streaming, line-numbered failures)
       -> OrderInstructionParser
       -> OrderInstruction
       -> RealizedPnlCalculator
            -> FIFO open lots
            -> exact total realized PnL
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
  a contextual `CalculatedPrice`. Task 5 adds another calculator, Task 6 subscribes
  to both calculated-price streams, and Task 7 consumes the resulting RSI without
  changing either market-data source.
- `RsiProcessor` keys state by `(symbol, PriceMetric)`, preventing MID_PRICE and VWMP (or
  different symbols) from contaminating each other's rolling changes.
- `RsiCalculator` stores only the configured number of changes and updates running gain
  and loss totals, giving O(1) work per price and O(period) memory.
- `RsiCalculation` carries the same source price that produced the RSI. The strategy
  never looks up a mutable latest price, eliminating cross-stream and timing races.
- `RsiThresholdStrategy` is a pure decision component. It filters by configured
  symbol/metric, checks strict thresholds with decimal comparison, and only then creates
  an immutable `TradingOrder`.
- `TradingStrategyProcessor` evaluates the strategy once and fans any order out to
  logging and persistence, keeping decision logic independent of side effects.
- VWMP level count is configuration rather than a magic number. The calculator performs
  one bounded pass over N bid/ask pairs, giving O(N) time and O(1) extra space.
- Empty bid/ask validation happens before applying the formula; undefined prices never
  enter downstream indicator or strategy state.
- Domain records are immutable and defensively copy lists, making them safe to pass
  between components and threads.
- File replay has a dedicated worker thread and streams one line at a time, so memory
  usage does not grow with recording size.
- `OrderBookFileRecorder` and `OrderFileRecorder` delegate to one reusable
  `AsyncTextFileWriter` policy: a bounded queue, one ordered writer thread, and no
  disk I/O on the WebSocket callback.
- If disk cannot keep up, bounded backpressure is applied instead of silently dropping
  required market updates or generated orders.
- Each completed line is flushed. This improves observability and limits loss on abnormal
  termination; it does not claim filesystem-level `fsync` durability.
- Storage and replay failures are terminal. Continuing with missing market data, corrupt
  input, or unwritten orders would violate the task contracts.
- Task 8 remains a separate utility, so PnL parsing failures cannot affect the live
  Task 1-7 pipeline.
- `OrderHistoryReader` streams records and adds the exact line number to parser or
  calculator errors. Memory usage grows with open FIFO lots, not total file size.
- `RealizedPnlCalculator` validates the asset pair before mutating lots and uses exact
  decimal subtraction, multiplication, and addition with no hidden rounding.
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
RSI sourceMetric=MID_PRICE period=14 symbol=BTCUSDT lastUpdateId=123 sourcePrice=64562.605 value=61.25
RSI sourceMetric=VOLUME_WEIGHTED_MID_PRICE period=14 symbol=BTCUSDT lastUpdateId=123 sourcePrice=64562.601 value=58.75
```

With the default period, the first 14 prices warm the window and the 15th price produces
the first RSI. Replay a recording with the required period explicitly shown:

```powershell
java -jar target/trading-framework-1.0.0-SNAPSHOT.jar `
  --source=file `
  --input-file=data/task2-verification.ndjson `
  --rsi-period=14
```

## Run Task 7: RSI threshold strategy

Task 7 runs automatically after Task 6 for both live data and file replay. By default it
uses only the `MID_PRICE` RSI stream and appends instructions to
`data/orders.txt`. A deterministic replay command with every strategy default shown is:

```powershell
java -jar target/trading-framework-1.0.0-SNAPSHOT.jar `
  --source=file `
  --input-file=data/task2-verification.ndjson `
  --rsi-period=14 `
  --strategy-source-metric=mid-price `
  --buy-rsi-threshold=30 `
  --sell-rsi-threshold=70 `
  --order-quantity=1 `
  --base-asset=BTC `
  --quote-asset=USDT `
  --orders-output-file=data/orders.txt
```

After warm-up, an RSI below 30 produces:

```text
buy qty=1 BTC for price=<current source price> USDT
```

An RSI above 70 produces the corresponding `sell` instruction. RSI exactly 30 or
70 produces nothing. The output file is append-only and is closed only after its bounded
queue has drained. The configured market-data symbol must equal
`baseAsset + quoteAsset`; for example, `BTC + USDT = BTCUSDT`.

## Run Task 8: total realized PnL

Build the project, then run the independent utility against the Task 7 output:

```powershell
java -cp target/trading-framework-1.0.0-SNAPSHOT.jar `
  com.b2c2.challenge.RealizedPnlApplication `
  --orders-input-file=data/orders.txt
```

For the assignment example:

```text
buy qty=1 BTC for price=1000 USDT
sell qty=1 BTC for price=1200 USDT
```

standard output contains exactly:

```text
200
```

The default input is `data/orders.txt`, so the option may be omitted. An empty history or
a history containing only unmatched open lots prints `0`. Invalid syntax, a mixed asset
pair, or an unreadable file produces no numeric standard output, writes a diagnostic to
standard error, and exits non-zero.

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

Task 7 strategy and order recording:

- `--strategy-source-metric=mid-price|volume-weighted-mid-price` /
  `STRATEGY_SOURCE_METRIC` (default: `mid-price`)
- `--buy-rsi-threshold=<decimal>` / `BUY_RSI_THRESHOLD` (default: `30`)
- `--sell-rsi-threshold=<decimal>` / `SELL_RSI_THRESHOLD` (default: `70`)
- `--order-quantity=<positive decimal>` / `ORDER_QUANTITY` (default: `1`)
- `--base-asset=<asset>` / `BASE_ASSET` (default: `BTC`)
- `--quote-asset=<asset>` / `QUOTE_ASSET` (default: `USDT`)
- `--orders-output-file=<path>` / `ORDERS_OUTPUT_FILE`
  (default: `data/orders.txt`)
- `--order-writer-queue-capacity=<positive integer>` /
  `ORDER_WRITER_QUEUE_CAPACITY` (default: `1024`)

Task 8 PnL utility:

- `--orders-input-file=<path>` / `ORDERS_INPUT_FILE`
  (default: `data/orders.txt`)

## Testing strategy

The test suite is designed as an executable specification of the business rules, not
as an exercise in maximizing a coverage percentage. Tests are placed at the narrowest
stable boundary that can prove the required behaviour. Pure calculations are tested
without I/O, transport code is tested through normalized messages and temporary files,
and orchestration is tested with small in-memory consumers. Consequently, the regular
build is deterministic, works offline, and does not depend on Binance availability.

The current suite contains **136 passing tests in 28 test classes**:

| Area | Tests | Behaviour protected |
| --- | ---: | --- |
| Configuration | 32 | Defaults, CLI-over-environment precedence, supported Binance/strategy/PnL parameters, and rejection of invalid values before startup |
| Domain invariants | 15 | Symbol/asset normalization, positive quantities/prices, RSI bounds, decimal preservation, and canonical instruction formatting |
| Market-data boundary | 9 | Exact decimal parsing, required Binance fields, malformed levels, source selection, ordered file replay, missing/corrupt input, and single-subscription lifecycle |
| Persistence | 6 | Complete NDJSON and order lines, append semantics, nested output creation, ordered queue draining during close, and rejection after closure |
| Price calculations | 15 | Metric identity, best bid/ask selection, decimal precision, VWMP weighting and truncation, insufficient depth, and zero-quantity validation |
| RSI calculation | 10 | Exact warm-up boundary, all-gain/all-loss/flat/mixed windows, rolling expiry, continued output, precision, and invalid inputs |
| Task 7 strategy | 9 | Strict buy/sell boundaries, neutral band, exact source price, configurable quantity/thresholds, stream filtering, and independent qualifying signals |
| Task 8 utility | 26 | Task 7 format compatibility, line-numbered parsing, FIFO partial lots, long/short realized PnL, position flips, open lots, mixed-pair rejection, precision, and CLI output |
| Processing pipeline | 14 | Consumer order, exactly-once evaluation, fan-out, required collaborators, state isolation, and end-to-end RSI-to-order context propagation |
| **Total** | **136** | **Tasks 1-8 business rules and component contracts** |

### Risk-based test design

The most important failure modes receive explicit positive, boundary, and negative
tests:

- **Validate before acting:** invalid depth, level count, period, file path, book depth,
  or total quantity is rejected before a connection, division, or state update can
  occur.
- **Preserve financial precision:** parser, price, indicator, and PnL tests use
  `BigDecimal` values that expose binary floating-point and premature-rounding errors,
  including repeating-decimal VWMP and sub-unit realized-PnL results.
- **Protect rolling state:** RSI tests assert the first output occurs after exactly N
  changes, the oldest change expires at the correct time, and symbols and price metrics
  cannot contaminate one another.
- **Protect record integrity:** recorder tests close the component before assertions so
  the bounded queue must drain; market replay and order-history tests verify file order
  and report the precise line containing corrupt input.
- **Protect trading decisions:** strategy tests cover values immediately below/at/above
  both thresholds, neutral values, symbol/metric filtering, decimal quantity and price
  preservation, and the decision to evaluate every qualifying RSI independently.
- **Protect source-price integrity:** a cross-component test rolls prices from RSI 0 to
  RSI 100 and proves that the generated buy/sell orders retain the exact prices and
  update IDs that produced those RSI results.
- **Protect PnL correctness:** calculator tests cover the assignment example, profitable
  and losing long/short closes, quantity multiplication, FIFO partial lots, position
  reversal, open-lot exclusion, mixed-pair rejection before mutation, and exact decimals.
- **Protect CLI output:** utility tests prove successful standard output is one normalized
  number, while malformed or missing input writes only to standard error and exits
  non-zero.
- **Protect orchestration semantics:** processor tests assert calculator/consumer order,
  exactly-once calculation and strategy evaluation, delivery to every configured
  consumer, and constructor rejection when required collaborators are absent.

Test names describe observable behaviour, and each test follows a focused
arrange/act/assert structure. Temporary filesystem locations are used for file tests;
the repository is never used as mutable test state. Tests assert outcomes and component
contracts rather than private implementation details, which allows internal refactoring
without rewriting the suite.

### Unit and integration boundary

`mvn test` deliberately performs no real network call. Live Binance connectivity is
environment-dependent and is checked manually as an integration smoke test. The Binance
parser uses representative payloads, while recorders, order-history parsing, FIFO PnL,
and CLI output are tested against temporary files and in-memory streams. A captured live
feed can then be replayed through the same downstream pipeline for a deterministic
component-level integration check, including the rolling RSI-to-order transition without
any real Binance order request.

No line-coverage percentage is claimed because a coverage tool has not been configured.
The reported number is the actual JUnit test count, and behavioural assertions remain
the acceptance criterion. Production extensions should add WebSocket reconnection
tests with a controllable local server, sustained-load/backpressure tests, crash-level
durability tests, and a process-level command-line smoke test.

Useful commands:

```powershell
# Run the complete deterministic suite
mvn test

# Run one business-rule suite while developing
mvn -Dtest=RsiCalculatorTest test

# Compile, test, and build the executable JAR
mvn package
```

## Assumptions and known limitations

- The task does not specify a symbol, so `BTCUSDT` is the default.
- File replay is immediate because the assignment does not define replay speed.
- File mode logs but does not re-record its input, preventing a read/append loop.
- A 14-change RSI requires 15 prices; no partially warmed value is emitted.
- A window with zero total gain and zero total loss is defined as neutral RSI 50.
- VWMP weights each selected level price by its own displayed quantity; it does not use
  opposite-side quantity weighting associated with microprice variants.
- Task 7 defaults to the `MID_PRICE` RSI stream. Selecting both streams is intentionally
  unsupported because it would make one book update eligible for two separate orders.
- Every fully warmed RSI result strictly below/above the configured threshold creates an
  instruction. Threshold-crossing, cooldown, position limits, and order matching are not
  specified by Task 7 and are therefore not invented.
- The order price is the exact current source price already included in the RSI window,
  not a later market price. The program generates instructions only and never sends a
  Binance order request.
- Order output is append-only so Task 8 can parse the complete strategy history.
- FIFO is the documented Task 8 cost-basis assumption because the assignment does not
  specify how to match multiple or partial quantities.
- Task 7 instruction prices are treated as fill prices, following the assignment example.
  Fees, slippage, funding, and unrealized mark-to-market PnL are excluded.
- Both long closes and short buybacks are supported. Unmatched open lots contribute zero
  realized PnL, and a mixed asset-pair history is rejected rather than summing unlike
  base assets or quote currencies.
- An empty valid order history prints `0`.
- Reconnection is not explicitly required by Tasks 1 through 7. A production feed would
  use bounded exponential-backoff reconnection and account for Binance connection
  limits.
- Per-record flushing for market data and orders favors correctness and observability at
  the required one-update-per-second rate. Higher-rate production feeds would make
  batching and durability policy configurable.
- `java.util.logging` is adequate for console output here. Production deployment would
  use a structured asynchronous logging backend.

## AI tool usage

AI tools were used as a development assistant for requirement interpretation,
architecture discussion, implementation, test-case generation, code review, Java and
Maven setup, and network troubleshooting. The candidate reviewed the resulting code,
ran the tests, inspected live output, and remains responsible for every design choice.
AI output was never treated as evidence of correctness: deterministic tests and manual
integration checks provide that evidence.

### Requirement and environment prompts

1. > Inspect the assignment files in this directory and give me a concise explanation
   > of the tasks and expected deliverables.

2. > Check whether this computer has a JDK that satisfies the project requirements.
   > Explain how to configure and develop a Java project in Cursor, then verify the Java
   > and Maven installations from its integrated terminal.

3. > Explain Maven in practical terms: what problem it solves, what `pom.xml` controls,
   > how the standard source layout works, and why it is useful for a take-home Java
   > project with repeatable tests and builds.

4. > Review the recruiter guidance. Ensure architectural decisions are justified in the
   > README, constants and configuration replace magic values, validation happens before
   > side effects, responsibilities remain separated, and the design demonstrates Clean
   > Code, SOLID principles, scalability awareness, and standard trading terminology.

### Implementation and test prompts

5. > Explain Task 1 in detail and then implement it in Java. Subscribe to the Binance
   > partial order-book stream with the required depth and cadence, normalize bid/ask
   > levels without losing decimal precision, keep transport, parsing, domain, and
   > logging responsibilities separate, and add deterministic tests for URI construction,
   > configuration validation, successful parsing, missing fields, and malformed levels.

6. > Implement Task 2 and explain the reasoning clearly. Persist every normalized update
   > as a readable append-only record without blocking the WebSocket callback or allowing
   > unbounded memory growth. Test record completeness, append behaviour, ordered queue
   > draining on shutdown, and rejection of writes after closure.

7. > Implement Task 3 with the same level of explanation. Make live Binance and local
   > file replay interchangeable behind one interface and reuse the downstream pipeline.
   > Test source selection, ordered replay, blank lines, missing files, corrupt records
   > with line numbers, duplicate subscriptions, and the rule that replay must not append
   > back into its own input file.

8. > Does the assignment require the application itself to poll once every 1000 ms, or
   > does Binance publish at that cadence? Confirm the intended event-driven model and
   > ensure the code does not introduce unnecessary sleeps or polling latency.

9. > Explain the unit tests currently present. For each group, identify the production
   > risk it protects, the important boundary values, and any behaviour that is still
   > covered only by a manual integration check.

10. > Implement Task 4 with readable code and appropriate unit tests. Validate both book
    > sides before calculating, use only the best bid and ask, retain exact decimal
    > precision, and keep calculation separate from logging and orchestration. Test the
    > formula, sub-tick results, deeper-level exclusion, empty sides, metric identity,
    > exactly-once calculation, and fan-out to multiple consumers.

11. > Implement Task 5 while preserving the existing architecture. State and justify the
    > selected VWMP formula, make N configurable, validate sufficient depth before doing
    > arithmetic, and define the rounding policy. Test exact quantity weighting,
    > high-quantity influence, N-level truncation, repeating decimals, invalid N,
    > insufficient bid/ask depth, zero total quantity, and publication of both metrics.

12. > Implement Task 6 with high-quality tests and a clear explanation. Use a bounded
    > rolling window with O(1) updates, specify the warm-up rule and flat-market result,
    > and isolate state by symbol and source metric. Test warm-up boundaries, all gains,
    > all losses, flat and mixed windows, expiry of the oldest change, continued output,
    > precision, invalid input, multiple consumers, and state isolation.

13. > Implement Task 7 and confirm the exact algorithm in both code and README. Generate
    > a configurable constant-quantity buy instruction only when RSI is strictly below
    > 30 and a sell instruction only when it is strictly above 70; equality must not
    > trigger. Bind each order to the same source price that produced the RSI, select one
    > configured RSI metric to avoid duplicate orders, perform no Binance order request,
    > and append canonical text instructions through a bounded asynchronous writer. Add
    > tests for threshold boundaries, precision, metric/symbol filtering, configuration,
    > persistence lifecycle, and the complete rolling-RSI-to-order flow.

14. > Continue with Task 8 while maintaining the same standard of unit-test quality and
    > code clarity, and ensure the implementation does not adversely affect Tasks 1-7.
    > Parse the exact Task 7 text contract as a streaming file and calculate total realized
    > PnL with exact decimal arithmetic. State and justify a FIFO rule for multiple and
    > partial quantities, support profitable and losing long closes and short buybacks,
    > close an existing position before opening a reversed position, exclude unmatched
    > open lots, and reject mixed asset pairs before mutating calculator state. Keep Task 8
    > behind an independent CLI that prints one normalized number only on success. Add
    > deterministic tests for Task 7 format compatibility, configuration precedence,
    > precise parser line numbers, empty and missing files, quantity multiplication, FIFO
    > partial matching, position reversal, arbitrary decimal precision, invalid histories,
    > standard-output isolation, and full Tasks 1-8 regression safety.

### Final review prompt

15. > Audit the Tasks 1-8 tests as a risk-based specification rather than relying on a
    > coverage percentage. Reconcile the documented test count with the Maven results,
    > distinguish deterministic unit/component tests from manual network checks, document
    > untested production concerns honestly, and rewrite the AI prompt record in clear
    > English without presenting edited translations as verbatim quotes.
