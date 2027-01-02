package com.orijua.mitofus.feature.board;

import java.util.Optional;

/** The client's copy of the world's commission board state (see {@link BoardStatePayload}). No client classes. */
public final class ClientBoardState {
    private static volatile Optional<BoardState> received = Optional.empty();

    private ClientBoardState() {
    }

    /** What the server last said, {@code NONE} until then (see {@link #known}). */
    public static BoardState state() {
        return received.orElse(BoardState.NONE);
    }

    /** Empty until the server of this world has said it, so "not known yet" is not taken for "no board". */
    public static Optional<BoardState> known() {
        return received;
    }

    public static void update(BoardState value) {
        received = Optional.of(value);
    }

    /** On leaving a world: the next one has its own board. */
    public static void clear() {
        received = Optional.empty();
    }
}
