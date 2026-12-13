package com.orijua.mitofus.feature.board;

/** The client's copy of the world's commission board state (see {@link BoardStatePayload}). No client classes. */
public final class ClientBoardState {
    private static volatile BoardState state = BoardState.NONE;

    private ClientBoardState() {
    }

    public static BoardState state() {
        return state;
    }

    public static void update(BoardState value) {
        state = value;
    }
}
