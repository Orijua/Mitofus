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
    void theBasicHelmetConnectsOnlyFromTheOverworldAndTheAttunedOneFromAnywhere() {
        assertAll(
                () -> assertTrue(VrHelmetRules.connectsFrom(true, false)),
                () -> assertFalse(VrHelmetRules.connectsFrom(false, false)),
                () -> assertTrue(VrHelmetRules.connectsFrom(false, true)),
                () -> assertTrue(VrHelmetRules.connectsFrom(true, true)));
    }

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
    void stateRoundTripsThroughItsCodec() {
        GlobalPos exit = GlobalPos.of(Level.OVERWORLD, new BlockPos(1, 64, 3));
        VrHelmetState inside = VrHelmetState.EMPTY.entered(exit);
        assertEquals(inside, roundTrip(inside));
        assertEquals(inside.left(SAVED), roundTrip(inside.left(SAVED)));
        assertEquals(VrHelmetState.EMPTY, roundTrip(VrHelmetState.EMPTY));
    }

    @Test
    void leavingSavesTheSpotAndForgetsTheExit() {
        GlobalPos exit = GlobalPos.of(Level.OVERWORLD, new BlockPos(1, 64, 3));
        VrHelmetState back = VrHelmetState.EMPTY.entered(exit).left(SAVED);
        assertEquals(Optional.of(SAVED), back.lastSave());
        assertTrue(back.exit().isEmpty());
    }

    @Test
    void enteringKeepsTheLastSave() {
        VrHelmetState state = VrHelmetState.EMPTY.left(SAVED).entered(GlobalPos.of(Level.OVERWORLD, BlockPos.ZERO));
        assertEquals(Optional.of(SAVED), state.lastSave());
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
}
