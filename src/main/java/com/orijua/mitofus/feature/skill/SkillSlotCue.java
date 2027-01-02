package com.orijua.mitofus.feature.skill;

import com.orijua.mitofus.core.registry.Definitions;
import com.orijua.mitofus.core.registry.ModAttachments;
import com.orijua.mitofus.core.registry.ModDatapackRegistries;
import com.orijua.mitofus.feature.talent.TalentEffects;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;

/**
 * What a skill slot tells before its key is pressed: the seconds of cooldown left, a low-mana mark or nothing. It only
 * reads what the player already has; no cue never promises that the cast will work, since {@link SkillService} checks more.
 */
public record SkillSlotCue(Kind kind, String text) {
    public enum Kind { NONE, SECONDS, LOW_MANA }

    public static final SkillSlotCue NONE = new SkillSlotCue(Kind.NONE, "");
    private static final SkillSlotCue LOW_MANA = new SkillSlotCue(Kind.LOW_MANA, "");
    /** The highest number shown as it is; anything longer shows it with a "+". */
    private static final int MAX_SECONDS = 99;

    /**
     * The cue of one slot. A running cooldown always wins over the mana, also with its number turned off.
     *
     * @param remaining ticks of cooldown left
     * @param paused    whether the cooldown is frozen (a form skill out of reach): its slot says nothing
     * @param mana      the exact mana, not the rounded one of the texts
     * @param cost      the exact cost after talents
     */
    public static SkillSlotCue of(long remaining, boolean paused, float mana, float cost, boolean showSeconds, boolean showLowMana) {
        if (paused) {
            return NONE;
        }
        if (remaining > 0) {
            return showSeconds ? new SkillSlotCue(Kind.SECONDS, seconds(remaining)) : NONE;
        }
        // The same comparison as the cast: equal mana is enough.
        boolean low = Float.isFinite(mana) && Float.isFinite(cost) && mana < cost;
        return low && showLowMana ? LOW_MANA : NONE;
    }

    /**
     * The cue of {@code skill} for {@code player}, on either side. {@code skill} is the base skill, as in the cast: a chosen
     * variant changes the icon, never the cost or the cooldown.
     */
    public static SkillSlotCue of(Player player, ResourceLocation skill, boolean showSeconds, boolean showLowMana) {
        if (!player.isAlive() || !showSeconds && !showLowMana) {
            return NONE;
        }
        PlayerSkills skills = player.getData(ModAttachments.PLAYER_SKILLS);
        return Definitions.get(player.level(), ModDatapackRegistries.SKILL, skill)
                .map(definition -> of(skills.cooldownRemaining(skill, player.level().getGameTime()),
                        skills.pausedCooldowns().containsKey(skill), player.getData(ModAttachments.MANA),
                        TalentEffects.tuning(player, skill).mana(definition.manaCost()), showSeconds, showLowMana))
                .orElse(NONE);
    }

    /** {@code ticks} (above 0) in whole seconds, rounded up, so a running cooldown never shows 0. */
    private static String seconds(long ticks) {
        long seconds = (ticks + SkillCostRules.TICKS_PER_SECOND - 1) / SkillCostRules.TICKS_PER_SECOND;
        return seconds > MAX_SECONDS ? MAX_SECONDS + "+" : Long.toString(seconds);
    }
}
