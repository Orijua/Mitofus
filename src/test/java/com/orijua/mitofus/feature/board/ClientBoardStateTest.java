package com.orijua.mitofus.feature.board;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;

class ClientBoardStateTest {
    @AfterEach
    void leave() {
        ClientBoardState.clear();
    }

    @Test
    void noBoardIsKnownOnlyOnceTheServerSaysSo() {
        ClientBoardState.clear();
        assertEquals(Optional.empty(), ClientBoardState.known());
        assertEquals(BoardState.NONE, ClientBoardState.state());

        ClientBoardState.update(BoardState.NONE);
        assertEquals(Optional.of(BoardState.NONE), ClientBoardState.known());
    }

    @Test
    void leavingAWorldForgetsItsBoard() {
        ClientBoardState.update(BoardState.STANDING);
        assertEquals(BoardState.STANDING, ClientBoardState.state());
        ClientBoardState.clear();
        assertEquals(Optional.empty(), ClientBoardState.known());
    }
}
