package com.orijua.mitofus.feature.skill;

import com.orijua.mitofus.feature.skill.SkillSlotCue.Kind;
import com.orijua.mitofus.feature.talent.SkillBoostTalentEffect;
import com.orijua.mitofus.feature.talent.TalentEffects.SkillTuning;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class SkillSlotCueTest {
    private static final ResourceLocation STRIKE = ResourceLocation.fromNamespaceAndPath("test", "strike");

    private static SkillSlotCue cue(long remaining, float mana, float cost) {
        return SkillSlotCue.of(remaining, false, mana, cost, true, true);
    }

    private static void assertSeconds(String expected, long ticks) {
        assertEquals(new SkillSlotCue(Kind.SECONDS, expected), cue(ticks, 100, 0), ticks + " ticks");
    }

    @Test
    void secondsRoundUpAndStopWithTheCooldown() {
        assertEquals(SkillSlotCue.NONE, cue(0, 100, 0));
        assertSeconds("1", 1);
        assertSeconds("1", 19);
        assertSeconds("1", 20);
        assertSeconds("2", 21);
        assertSeconds("99", 98 * 20 + 1);
        assertSeconds("99", 99 * 20);
        assertSeconds("99+", 99 * 20 + 1);
        assertSeconds("99+", 72000);
    }

    @Test
    void secondsFollowTheStoredEndOfTheCooldown() {
        PlayerSkills skills = PlayerSkills.EMPTY.withCooldown(STRIKE, 1054);
        assertSeconds("3", skills.cooldownRemaining(STRIKE, 1000));
        assertSeconds("1", skills.cooldownRemaining(STRIKE, 1053));
        assertEquals(SkillSlotCue.NONE, cue(skills.cooldownRemaining(STRIKE, 1054), 100, 0));
    }

    @Test
    void dropOnlyWhenTheExactCostIsHigher() {
        assertEquals(Kind.LOW_MANA, cue(0, 7.99f, 8f).kind());
        assertEquals(Kind.NONE, cue(0, 8f, 8f).kind(), "equal mana is enough");
        assertEquals(Kind.NONE, cue(0, 8.01f, 8f).kind());
        assertEquals(Kind.LOW_MANA, cue(0, Math.nextDown(6.8f), 6.8f).kind(), "both read 6 in the texts");
        assertEquals(Kind.NONE, cue(0, 0f, 0f).kind(), "a free skill");
    }

    @Test
    void dropUsesTheCostAfterTalents() {
        float cost = SkillTuning.of(List.of(new SkillBoostTalentEffect(STRIKE, 1.0, 0.85, 1.0)), STRIKE).mana(8f);
        assertEquals(Kind.NONE, cue(0, cost, cost).kind());
        assertEquals(Kind.NONE, cue(0, 7f, cost).kind(), "below the plain cost, enough with the talent");
        assertEquals(Kind.LOW_MANA, cue(0, Math.nextDown(cost), cost).kind());
    }

    @Test
    void cooldownWinsOverTheManaAlsoWithItsNumberOff() {
        assertEquals(Kind.SECONDS, cue(40, 0, 8).kind());
        assertEquals(SkillSlotCue.NONE, SkillSlotCue.of(40, false, 0, 8, false, true));
        assertEquals(Kind.LOW_MANA, SkillSlotCue.of(0, false, 0, 8, false, true).kind(), "the drop shows once it ends");
    }

    @Test
    void eachSettingTurnsOffItsOwnCue() {
        assertEquals(Kind.SECONDS, SkillSlotCue.of(40, false, 0, 8, true, false).kind());
        assertEquals(SkillSlotCue.NONE, SkillSlotCue.of(0, false, 0, 8, true, false));
        assertEquals(SkillSlotCue.NONE, SkillSlotCue.of(40, false, 0, 8, false, false));
        assertEquals(SkillSlotCue.NONE, SkillSlotCue.of(0, false, 0, 8, false, false));
    }

    @Test
    void pausedOrUnreadableStatesShowNothing() {
        assertEquals(SkillSlotCue.NONE, SkillSlotCue.of(0, true, 0, 8, true, true));
        assertEquals(SkillSlotCue.NONE, SkillSlotCue.of(40, true, 0, 8, true, true));
        assertEquals(SkillSlotCue.NONE, cue(0, Float.NaN, 8));
        assertEquals(SkillSlotCue.NONE, cue(0, Float.NEGATIVE_INFINITY, 8));
        assertEquals(SkillSlotCue.NONE, cue(0, 5, Float.POSITIVE_INFINITY));
    }
}
