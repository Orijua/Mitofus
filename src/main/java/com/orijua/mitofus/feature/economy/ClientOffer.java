package com.orijua.mitofus.feature.economy;

import java.util.Optional;

/**
 * The client's side of the shop tab: the last state the server sent. No client classes, so the network handler can
 * use it on a dedicated server; the tab that draws it is in {@code economy.client}.
 */
public final class ClientOffer {
    private static volatile OfferState state;

    private ClientOffer() {
    }

    public static void update(OfferState newState) {
        state = newState;
    }

    public static Optional<OfferState> state() {
        return Optional.ofNullable(state);
    }

    public static void clear() {
        state = null;
    }
}
