package com.orijua.mitofus.feature.vrhelmet;

import com.mojang.serialization.JsonOps;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.world.level.Level;
import org.junit.jupiter.api.Test;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class VrHelmetRulesTest {
    private static final BlockPos COVADONGA = new BlockPos(10, 70, 20);
    private static final BlockPos SAVED = new BlockPos(-300, 80, 512);

    @Test
    void theFirstConnectionLandsInCovadonga() {
        VrHelmetRules.Spawn spawn = VrHelmetRules.spawn(Optional.empty(), Optional.of(COVADONGA)).orElseThrow();
        assertEquals(COVADONGA, spawn.pos());
        assertEquals(VrHelmetRules.Source.COVADONGA, spawn.source());
    }

    @Test
    void laterConnectionsStartWhereYouLastDisconnected() {
        VrHelmetRules.Spawn spawn = VrHelmetRules.spawn(Optional.of(SAVED), Optional.of(COVADONGA)).orElseThrow();
        assertEquals(SAVED, spawn.pos());
        assertEquals(VrHelmetRules.Source.LAST_SAVE, spawn.source());
    }

    @Test
    void aSavedSpotWorksEvenWithoutCovadonga() {
        assertEquals(VrHelmetRules.Source.LAST_SAVE, VrHelmetRules.spawn(Optional.of(SAVED), Optional.empty()).orElseThrow().source());
    }

    @Test
    void withNeitherThereIsNowhereToAppear() {
        assertTrue(VrHelmetRules.spawn(Optional.empty(), Optional.empty()).isEmpty());
    }

    @Test
    void inReachStopsAtMaxDistance() {
        assertTrue(VrHelmetRules.inReach(VrHelmetRules.MAX_DISTANCE * VrHelmetRules.MAX_DISTANCE));
        assertFalse(VrHelmetRules.inReach(VrHelmetRules.MAX_DISTANCE * VrHelmetRules.MAX_DISTANCE + 0.01));
    }

    @Test
    void stayedStillAllowsTheToleranceAndNothingMore() {
        assertTrue(VrHelmetRules.stayedStill(0.0));
        double limit = VrHelmetRules.STILL_TOLERANCE * VrHelmetRules.STILL_TOLERANCE;
        assertTrue(VrHelmetRules.stayedStill(limit));
        assertFalse(VrHelmetRules.stayedStill(Math.nextUp(limit)));
        assertFalse(VrHelmetRules.stayedStill(0.36));
        assertFalse(VrHelmetRules.stayedStill(Double.NaN));
        assertFalse(VrHelmetRules.stayedStill(Double.POSITIVE_INFINITY));
    }

    @Test
    void stillToleranceIsSmallerThanTheReach() {
        assertTrue(VrHelmetRules.STILL_TOLERANCE < VrHelmetRules.MAX_DISTANCE);
    }

    @Test
    void stateRoundTripsThroughItsCodec() {
        GlobalPos vrhelmet = GlobalPos.of(Level.OVERWORLD, new BlockPos(1, 64, 2));
        GlobalPos exit = GlobalPos.of(Level.OVERWORLD, new BlockPos(1, 64, 3));
        VrHelmetState connected = VrHelmetState.EMPTY.connected(vrhelmet, exit);
        assertEquals(connected, roundTrip(connected));
        assertEquals(connected.disconnected(SAVED), roundTrip(connected.disconnected(SAVED)));
        assertEquals(VrHelmetState.EMPTY, roundTrip(VrHelmetState.EMPTY));
    }

    @Test
    void disconnectingSavesTheSpotAndBringsTheBodyBack() {
        GlobalPos vrhelmet = GlobalPos.of(Level.OVERWORLD, new BlockPos(1, 64, 2));
        GlobalPos exit = GlobalPos.of(Level.OVERWORLD, new BlockPos(1, 64, 3));
        VrHelmetState back = VrHelmetState.EMPTY.connected(vrhelmet, exit).disconnected(SAVED);
        assertEquals(Optional.of(SAVED), back.lastSave());
        assertTrue(back.vrhelmet().isEmpty() && back.exit().isEmpty(), "the body is back in the real world");
    }

    @Test
    void connectingKeepsTheLastSave() {
        VrHelmetState state = VrHelmetState.EMPTY.disconnected(SAVED)
                .connected(GlobalPos.of(Level.OVERWORLD, BlockPos.ZERO), GlobalPos.of(Level.OVERWORLD, BlockPos.ZERO.above()));
        assertEquals(Optional.of(SAVED), state.lastSave());
    }

    @Test
    void withoutBodyKeepsTheLastSave() {
        GlobalPos vrhelmet = GlobalPos.of(Level.OVERWORLD, BlockPos.ZERO);
        GlobalPos exit = GlobalPos.of(Level.OVERWORLD, BlockPos.ZERO.above());
        VrHelmetState freed = VrHelmetState.EMPTY.disconnected(SAVED).connected(vrhelmet, exit).withoutBody();
        assertTrue(freed.vrhelmet().isEmpty() && freed.exit().isEmpty());
        assertEquals(Optional.of(SAVED), freed.lastSave());
        assertEquals(VrHelmetState.EMPTY, VrHelmetState.EMPTY.connected(vrhelmet, exit).withoutBody());
    }

    @Test
    void withoutBodyRoundTripsThroughItsCodec() {
        VrHelmetState freed = VrHelmetState.EMPTY.disconnected(SAVED)
                .connected(GlobalPos.of(Level.OVERWORLD, BlockPos.ZERO), GlobalPos.of(Level.OVERWORLD, BlockPos.ZERO.above()))
                .withoutBody();
        assertEquals(freed, roundTrip(freed));
    }

    @Test
    void isConnectedFollowsTheVrHelmet() {
        GlobalPos spot = GlobalPos.of(Level.OVERWORLD, BlockPos.ZERO);
        assertFalse(VrHelmetState.EMPTY.isConnected());
        assertFalse(VrHelmetState.EMPTY.disconnected(SAVED).isConnected());
        assertTrue(VrHelmetState.EMPTY.connected(spot, spot).isConnected());
    }

    @Test
    void coherenceCoversTheFourCases() {
        GlobalPos spot = GlobalPos.of(Level.OVERWORLD, BlockPos.ZERO);
        VrHelmetState connected = VrHelmetState.EMPTY.connected(spot, spot);
        assertEquals(VrHelmetRules.Coherence.OK, VrHelmetRules.coherence(connected, true));
        assertEquals(VrHelmetRules.Coherence.CONNECTED_OUTSIDE, VrHelmetRules.coherence(connected, false));
        assertEquals(VrHelmetRules.Coherence.DISCONNECTED_INSIDE, VrHelmetRules.coherence(VrHelmetState.EMPTY, true));
        assertEquals(VrHelmetRules.Coherence.OK, VrHelmetRules.coherence(VrHelmetState.EMPTY, false));
    }

    @Test
    void theClientScreenFollowsTheServerWait() {
        try {
            ClientVrHelmet.connecting(0, 1_000);
            assertEquals(-1.0f, ClientVrHelmet.fraction(1_000), "nothing connecting");
            ClientVrHelmet.connecting(-5, 1_000);
            assertEquals(-1.0f, ClientVrHelmet.fraction(1_000), "negative ticks mean nothing connecting");
            long duration = VrHelmetRules.CONNECT_TICKS * 50L;
            ClientVrHelmet.connecting(VrHelmetRules.CONNECT_TICKS, 10_000);
            assertEquals(0.0f, ClientVrHelmet.fraction(9_000), 1e-6, "before the start: 0");
            assertEquals(0.0f, ClientVrHelmet.fraction(10_000), 1e-6);
            assertEquals(0.5f, ClientVrHelmet.fraction(10_000 + duration / 2), 1e-3);
            assertEquals(1.0f, ClientVrHelmet.fraction(10_000 + duration + 100), 1e-6);
            assertEquals(1.0f, ClientVrHelmet.fraction(10_000 + duration + 1_000), 1e-6, "last moment the screen stays at 1");
            assertEquals(-1.0f, ClientVrHelmet.fraction(10_000 + duration + 1_001), "a lost packet must not leave the screen up");
        } finally {
            ClientVrHelmet.connecting(0, 0);
        }
    }

    @Test
    void onlyTheTwoCrossingsWithoutPermissionAreBlocked() {
        assertFalse(VrHelmetRules.crossingBlocked(false, false, false), "real to real");
        assertFalse(VrHelmetRules.crossingBlocked(true, true, false), "Mitofus to Mitofus");
        assertTrue(VrHelmetRules.crossingBlocked(false, true, false), "real to Mitofus");
        assertTrue(VrHelmetRules.crossingBlocked(true, false, false), "Mitofus to real");
        assertFalse(VrHelmetRules.crossingBlocked(false, false, true));
        assertFalse(VrHelmetRules.crossingBlocked(true, true, true));
        assertFalse(VrHelmetRules.crossingBlocked(false, true, true), "allowed: the vrhelmet");
        assertFalse(VrHelmetRules.crossingBlocked(true, false, true), "allowed: the vrhelmet");
    }

    private static VrHelmetState roundTrip(VrHelmetState state) {
        var json = VrHelmetState.CODEC.encodeStart(JsonOps.INSTANCE, state).getOrThrow();
        return VrHelmetState.CODEC.parse(JsonOps.INSTANCE, json).getOrThrow();
    }

    @Test
    void afterDyingTheResidenceWinsOverTheLastSaveAndCovadonga() {
        VrHelmetRules.Spawn spawn = VrHelmetRules.deathSpawn(Optional.of(SAVED.above(5)), Optional.of(SAVED), Optional.of(COVADONGA)).orElseThrow();
        assertEquals(VrHelmetRules.Source.RESIDENCE, spawn.source());
        assertEquals(SAVED.above(5), spawn.pos());
    }

    @Test
    void withoutAResidenceDyingReappearsAsAConnectionDoes() {
        assertEquals(VrHelmetRules.spawn(Optional.of(SAVED), Optional.of(COVADONGA)),
                VrHelmetRules.deathSpawn(Optional.empty(), Optional.of(SAVED), Optional.of(COVADONGA)));
        assertEquals(VrHelmetRules.spawn(Optional.empty(), Optional.empty()),
                VrHelmetRules.deathSpawn(Optional.empty(), Optional.empty(), Optional.empty()));
    }
}
