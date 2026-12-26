package com.orijua.mitofus.feature.danger;

import com.orijua.mitofus.core.config.DangerNoticeBalance;
import com.orijua.mitofus.core.config.OutsideBalance.LevelRange;
import com.orijua.mitofus.feature.progression.ClassSlot;
import com.orijua.mitofus.feature.progression.PlayerClasses;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** The level table of the approved design, at each boundary. */
class LandDangerTest {
    private static LandDanger at(int min, int max, int level) {
        return LandDanger.of(new LevelRange(min, max), level, DangerNoticeBalance.DEFAULT);
    }

    private static void assertLevels(LandDanger expected, int min, int max, int from, int to) {
        for (int level = from; level <= to; level++) {
            assertEquals(expected, at(min, max, level), "land " + min + "-" + max + " at level " + level);
        }
    }

    @Test
    void starterLandNeverWarns() {
        assertLevels(LandDanger.NONE, 1, 5, 1, 500);
    }

    @Test
    void ordinaryLand() {
        assertLevels(LandDanger.RED, 6, 12, 1, 2);
        assertLevels(LandDanger.AMBER, 6, 12, 3, 5);
        assertLevels(LandDanger.NONE, 6, 12, 6, 500);
    }

    @Test
    void roughLand() {
        assertLevels(LandDanger.RED, 13, 20, 1, 9);
        assertLevels(LandDanger.AMBER, 13, 20, 10, 12);
        assertLevels(LandDanger.NONE, 13, 20, 13, 500);
    }

    /** At level 200 the margins are 5 % (10 levels) and 20 % (40 levels). */
    @Test
    void theMarginsGrowWithTheLevel() {
        assertEquals(LandDanger.NONE, at(210, 210, 200));
        assertEquals(LandDanger.AMBER, at(211, 211, 200));
        assertEquals(LandDanger.AMBER, at(240, 240, 200));
        assertEquals(LandDanger.RED, at(241, 241, 200));
    }

    @Test
    void theHighestBranchCountsEvenAsleepAndNoClassIsLevelOne() {
        assertEquals(1, DangerNotices.highestClassLevel(PlayerClasses.DEFAULT));
        ClassSlot awake = ClassSlot.fresh(0, ResourceLocation.parse("mitofus:mage")).withProgress(4, 0);
        ClassSlot asleep = ClassSlot.fresh(1, ResourceLocation.parse("mitofus:archer")).withProgress(12, 0);
        assertEquals(4, DangerNotices.highestClassLevel(new PlayerClasses(List.of(awake), Optional.empty(), List.of(), List.of(), false)));
        assertEquals(12, DangerNotices.highestClassLevel(new PlayerClasses(List.of(awake), Optional.empty(), List.of(asleep), List.of(), false)));
    }
}
