package com.orijua.mitofus.feature.board;

import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.world.level.Level;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The board records survive a server restart, and the first saves of the feature still load (#426). */
class CommissionBoardsTest {
    private static final GlobalPos AT = GlobalPos.of(Level.OVERWORLD, new BlockPos(10, 64, -3));

    private static CompoundTag village(String state, int generation, Long waitingSince) {
        CompoundTag saved = new CompoundTag();
        saved.put("pos", GlobalPos.CODEC.encodeStart(NbtOps.INSTANCE, AT).getOrThrow());
        saved.putString("state", state);
        saved.putInt("generation", generation);
        if (waitingSince != null) {
            saved.putLong("waiting_since", waitingSince);
        }
        return saved;
    }

    private static CompoundTag roundTrip(CompoundTag tag) {
        return CommissionBoards.load(tag, null).save(new CompoundTag(), null);
    }

    @Test
    void aWaitingBoardKeepsItsPlaceGenerationAndClockAcrossARestart() {
        CompoundTag villages = new CompoundTag();
        villages.put(BoardVillages.COVADONGA, village("waiting", 3, 1200L));
        CompoundTag tag = new CompoundTag();
        tag.putBoolean("settled", true);
        tag.put("villages", villages);

        CompoundTag again = roundTrip(roundTrip(tag));
        assertTrue(again.getBoolean("settled"));
        CompoundTag saved = again.getCompound("villages").getCompound(BoardVillages.COVADONGA);
        assertEquals("waiting", saved.getString("state"));
        assertEquals(3, saved.getInt("generation"));
        assertEquals(1200L, saved.getLong("waiting_since"), "the fallback clock goes on from where it was");
        assertEquals(AT, GlobalPos.CODEC.parse(NbtOps.INSTANCE, saved.get("pos")).getOrThrow());
    }

    @Test
    void aDestroyedBoardStaysGoneAcrossARestart() {
        CompoundTag villages = new CompoundTag();
        villages.put(BoardVillages.COVADONGA, village("gone", 2, null));
        CompoundTag tag = new CompoundTag();
        tag.put("villages", villages);

        CompoundTag saved = roundTrip(tag).getCompound("villages").getCompound(BoardVillages.COVADONGA);
        assertEquals("gone", saved.getString("state"));
        assertEquals(2, saved.getInt("generation"));
        assertFalse(saved.contains("waiting_since"));
    }

    @Test
    void theFirstSavesWithOneBoardLoadAsCovadongas() {
        CompoundTag tag = new CompoundTag();
        tag.putBoolean("settled", true);
        tag.put("board", GlobalPos.CODEC.encodeStart(NbtOps.INSTANCE, AT).getOrThrow());
        tag.putLong("waiting_since", 400L);

        CompoundTag again = roundTrip(tag);
        assertFalse(again.contains("board"), "written in the new shape");
        CompoundTag saved = again.getCompound("villages").getCompound(BoardVillages.COVADONGA);
        assertEquals("waiting", saved.getString("state"));
        assertEquals(1, saved.getInt("generation"));
        assertEquals(400L, saved.getLong("waiting_since"));
    }

    @Test
    void aBrokenRecordIsDropped() {
        CompoundTag broken = new CompoundTag();
        broken.putString("state", "standing");
        CompoundTag villages = new CompoundTag();
        villages.put(BoardVillages.COVADONGA, broken);
        CompoundTag tag = new CompoundTag();
        tag.put("villages", villages);
        assertTrue(roundTrip(tag).getCompound("villages").isEmpty(), "no position: no board on record");
    }
}
