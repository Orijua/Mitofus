package com.orijua.mitofus.feature.world;

import com.orijua.mitofus.feature.mob.CampMobs;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.level.ChunkPos;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CovadongaCampsTest {
    @Test
    void theBanditsArePillagersAndAVindicatorNamedBandit() {
        TemplateBuilder camp = CovadongaCamps.banditCamp();
        assertEquals(List.of("minecraft:pillager", "minecraft:pillager", "minecraft:pillager", "minecraft:vindicator"), camp.entityIds());
        for (CompoundTag bandit : entities(camp)) {
            assertEquals(CovadongaCamps.BANDIT_NAME, bandit.getString("CustomName"));
            assertTrue(isCamper(bandit));
        }
        assertTrue(camp.blockAt(2, 1, 9).startsWith("minecraft:chest"), "stolen goods");
    }

    @Test
    void theDenHasFourDenWolvesAndAChest() {
        TemplateBuilder den = CovadongaCamps.wolfDen();
        assertEquals(4, den.entityIds().stream().filter("minecraft:wolf"::equals).count());
        for (CompoundTag wolf : entities(den)) {
            assertTrue(isCamper(wolf));
            assertTrue(wolf.getList("Tags", Tag.TAG_STRING).toString().contains(CampMobs.DEN_WOLF));
        }
        assertTrue(den.blockAt(6, 1, 1).startsWith("minecraft:chest"));
        assertEquals("minecraft:air", den.blockAt(5, 1, 7), "the den is open to the south");
    }

    @Test
    void theUndeadWearHelmetsAndTheCryptHasASpawner() {
        TemplateBuilder camp = CovadongaCamps.undeadCamp();
        assertEquals(List.of("minecraft:zombie", "minecraft:zombie", "minecraft:skeleton"), camp.entityIds());
        for (CompoundTag undead : entities(camp)) {
            assertTrue(isCamper(undead));
            ListTag armor = undead.getList("ArmorItems", Tag.TAG_COMPOUND);
            assertTrue(armor.getCompound(3).getString("id").endsWith("_helmet"), "a helmet against the sun");
        }
        assertEquals("minecraft:spawner", camp.blockAt(6, 1, 3));
        assertTrue(camp.blockAt(6, 1, 6).startsWith("minecraft:spruce_door"), "the crypt is closed, so dark inside");
    }

    @Test
    void campsAreOnlyInTheRingAroundCovadongaAndAwayFromOtherSites() {
        ChunkPos covadonga = new ChunkPos(0, 0);
        ChunkPos manor = new ChunkPos(10, -12);
        Set<ChunkPos> sites = Set.of(covadonga, manor);
        assertFalse(SiteRing.allowed(new ChunkPos(2, 2), covadonga, sites, 5, 24, 3), "too close to the village");
        assertTrue(SiteRing.allowed(new ChunkPos(8, 8), covadonga, sites, 5, 24, 3), "in the ring");
        assertFalse(SiteRing.allowed(new ChunkPos(30, 0), covadonga, sites, 5, 24, 3), "too far");
        assertFalse(SiteRing.allowed(new ChunkPos(11, -10), covadonga, sites, 5, 24, 3), "next to another site");
    }

    @Test
    void piecesAreListedForDatagen() {
        assertTrue(StructurePieces.all().keySet().containsAll(CovadongaCamps.pieces().keySet()));
    }

    private static List<CompoundTag> entities(TemplateBuilder piece) {
        ListTag list = piece.build(1).getList("entities", Tag.TAG_COMPOUND);
        return list.stream().map(tag -> ((CompoundTag) tag).getCompound("nbt")).toList();
    }

    private static boolean isCamper(CompoundTag mob) {
        return mob.getBoolean("PersistenceRequired") && mob.getList("Tags", Tag.TAG_STRING).toString().contains(CampMobs.CAMP);
    }
}
