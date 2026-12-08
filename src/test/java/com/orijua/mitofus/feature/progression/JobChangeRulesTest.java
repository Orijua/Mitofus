package com.orijua.mitofus.feature.progression;

import com.mojang.serialization.JsonOps;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class JobChangeRulesTest {
    private static final ResourceLocation FARMER = ResourceLocation.fromNamespaceAndPath("mitofus", "farmer");
    private static final ResourceLocation FISHER = ResourceLocation.fromNamespaceAndPath("mitofus", "fisher");

    @Test
    void aJobChangeNeedsAJobAndADifferentOne() {
        assertEquals(ClassSlotRules.JobChange.NO_JOB, ClassSlotRules.checkJobChange(PlayerClasses.DEFAULT, FARMER));
        PlayerClasses farmer = PlayerClasses.DEFAULT.withJob(FARMER);
        assertEquals(ClassSlotRules.JobChange.SAME, ClassSlotRules.checkJobChange(farmer, FARMER));
        assertEquals(ClassSlotRules.JobChange.OK, ClassSlotRules.checkJobChange(farmer, FISHER));
    }

    @Test
    void theFirstChangeIsFreeAndTheNextOnesCost() {
        PlayerClasses farmer = PlayerClasses.DEFAULT.withJob(FARMER);
        assertEquals(0, ClassSlotRules.jobChangeCost(farmer, 3), "first change free");
        PlayerClasses fisher = farmer.withChangedJob(FISHER);
        assertTrue(fisher.jobFreeUsed());
        assertEquals(3, ClassSlotRules.jobChangeCost(fisher, 3), "then the job's price");
    }

    @Test
    void anOldSaveReadsWithTheFreeChangeUnused() {
        PlayerClasses old = PlayerClasses.CODEC.parse(JsonOps.INSTANCE,
                com.google.gson.JsonParser.parseString("{\"job\": \"mitofus:farmer\"}")).getOrThrow();
        assertFalse(old.jobFreeUsed());
        assertEquals(FARMER, old.job().orElseThrow());
    }
}
