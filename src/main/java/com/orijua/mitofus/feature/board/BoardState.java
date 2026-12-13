package com.orijua.mitofus.feature.board;

/**
 * The world's commission board (#426): it stands; it stood and was destroyed; or the world never had one (an old square with
 * no room for it). Board commissions are dealt with at the board while it stands. Once it is gone the chief only takes the
 * turn-in of active ones and nobody offers new ones until a board stands again; a world that never had a board keeps the
 * whole commission with the chief. A board put up again waits, empty, until the chief has posted the commissions he holds
 * ({@code WAITING}); until then it is treated as gone. (New values go at the end: clients get the ordinal.)
 */
public enum BoardState {
    STANDING, GONE, NONE, WAITING
}
