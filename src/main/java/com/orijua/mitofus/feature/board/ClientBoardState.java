package com.orijua.mitofus.feature.board;

/** The client's copy of whether the world's commission board stands (see {@link BoardStatePayload}). No client classes. */
public final class ClientBoardState {
    private static volatile boolean standing;

    private ClientBoardState() {
    }

    public static boolean standing() {
        return standing;
    }

    public static void update(boolean value) {
        standing = value;
    }
}
