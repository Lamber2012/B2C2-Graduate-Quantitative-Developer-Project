package com.b2c2.challenge.pnl;

import com.b2c2.challenge.domain.OrderInstruction;
import com.b2c2.challenge.domain.OrderSide;

import java.math.BigDecimal;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Objects;
import java.util.function.Consumer;

/**
 * Calculates exact realized PnL by matching opposite-side quantities against FIFO lots.
 * Unmatched lots remain open and do not contribute to realized PnL.
 */
public final class RealizedPnlCalculator implements Consumer<OrderInstruction> {
    private final Deque<OpenLot> openLots = new ArrayDeque<>();

    private AssetPair assetPair;
    private BigDecimal totalRealizedPnl = BigDecimal.ZERO;

    @Override
    public void accept(OrderInstruction order) {
        Objects.requireNonNull(order, "order must not be null");
        validateAssetPairBeforeMutation(order);

        BigDecimal remainingQuantity = order.quantity();
        while (remainingQuantity.signum() > 0
                && !openLots.isEmpty()
                && openLots.getFirst().side() != order.side()) {
            OpenLot openLot = openLots.removeFirst();
            BigDecimal matchedQuantity = remainingQuantity.min(openLot.quantity());
            totalRealizedPnl = totalRealizedPnl.add(
                    realizedPnl(openLot, order, matchedQuantity));

            remainingQuantity = remainingQuantity.subtract(matchedQuantity);
            BigDecimal openQuantityRemaining = openLot.quantity().subtract(matchedQuantity);
            if (openQuantityRemaining.signum() > 0) {
                openLots.addFirst(new OpenLot(
                        openLot.side(), openQuantityRemaining, openLot.price()));
            }
        }

        if (remainingQuantity.signum() > 0) {
            openLots.addLast(new OpenLot(order.side(), remainingQuantity, order.price()));
        }
    }

    public BigDecimal totalRealizedPnl() {
        return totalRealizedPnl;
    }

    private void validateAssetPairBeforeMutation(OrderInstruction order) {
        AssetPair incomingPair = new AssetPair(order.baseAsset(), order.quoteAsset());
        if (assetPair == null) {
            assetPair = incomingPair;
            return;
        }
        if (!assetPair.equals(incomingPair)) {
            throw new IllegalArgumentException(
                    "Cannot combine realized PnL from different asset pairs or quote currencies");
        }
    }

    private static BigDecimal realizedPnl(
            OpenLot openLot,
            OrderInstruction closingOrder,
            BigDecimal matchedQuantity) {
        BigDecimal pnlPerUnit;
        if (openLot.side() == OrderSide.BUY) {
            pnlPerUnit = closingOrder.price().subtract(openLot.price());
        } else {
            pnlPerUnit = openLot.price().subtract(closingOrder.price());
        }
        return pnlPerUnit.multiply(matchedQuantity);
    }

    private record AssetPair(String baseAsset, String quoteAsset) {
    }

    private record OpenLot(OrderSide side, BigDecimal quantity, BigDecimal price) {
    }
}
