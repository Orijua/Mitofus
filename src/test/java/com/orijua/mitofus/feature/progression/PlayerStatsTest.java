package com.orijua.mitofus.feature.progression;

import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The saved shape of the player's stats: it must read back what it wrote, whatever the values (a save can hold odd ones). */
class PlayerStatsTest {
    private static PlayerStats roundTrip(PlayerStats stats) {
        Tag saved = PlayerStats.CODEC.encodeStart(NbtOps.INSTANCE, stats).getOrThrow();
        return PlayerStats.CODEC.parse(NbtOps.INSTANCE, saved).getOrThrow();
    }

    @Test
    void theDefaultRoundTrips() {
        assertEquals(PlayerStats.DEFAULT, roundTrip(PlayerStats.DEFAULT));
    }

    @Test
    void aFilledInValueRoundTrips() {
        PlayerStats stats = new PlayerStats(12, 340, 5, 7, 6, 4, 3, 9, 1500, 5);
        assertEquals(stats, roundTrip(stats));
    }

    @Test
    void levelZeroAndNegativeValuesAreKeptAsSaved() {
        PlayerStats zero = PlayerStats.DEFAULT.withProgress(0, 0, 0);
        PlayerStats negative = new PlayerStats(-3, -10, -1, -1, -1, -1, -1, -1, -5, -1);
        assertEquals(zero, roundTrip(zero));
        assertEquals(negative, roundTrip(negative));
    }

    @Test
    void theMaximumValuesRoundTrip() {
        int max = Integer.MAX_VALUE;
        PlayerStats stats = new PlayerStats(max, max, max, max, max, max, max, max, max, max);
        assertEquals(stats, roundTrip(stats));
    }

    @Test
    void theFreeRespecFlagRoundTripsAndSurvivesOtherChanges() {
        PlayerStats used = new PlayerStats(12, 340, 5, 7, 6, 4, 3, 9, 1500, 2).withFreeRespecUsed();
        assertEquals(used, roundTrip(used));
        assertTrue(ProgressionRules.refundAll(used).freeRespecUsed(), "a paid respec keeps it spent");
        assertTrue(used.withProgress(13, 0, 7).withSmithingXp(5).with(StatType.STRENGTH, 1).freeRespecUsed());
    }

    @Test
    void anOlderSaveWithoutTheFlagStillHasItsFreeRespec() {
        net.minecraft.nbt.CompoundTag saved = (net.minecraft.nbt.CompoundTag) PlayerStats.CODEC
                .encodeStart(NbtOps.INSTANCE, new PlayerStats(12, 340, 5, 7, 6, 4, 3, 9, 1500, 2)).getOrThrow();
        saved.remove("free_respec_used");
        PlayerStats loaded = PlayerStats.CODEC.parse(NbtOps.INSTANCE, saved).getOrThrow();
        assertEquals(new PlayerStats(12, 340, 5, 7, 6, 4, 3, 9, 1500, 2), loaded);
        assertTrue(!loaded.freeRespecUsed());
        assertEquals(29, loaded.investedPoints());
    }
}
