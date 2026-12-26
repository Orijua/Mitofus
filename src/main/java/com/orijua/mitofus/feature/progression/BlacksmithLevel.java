package com.orijua.mitofus.feature.progression;

import com.orijua.mitofus.feature.npc.MasteryStage;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.List;

/**
 * The blacksmith level, the one number the forge, the smelter, the Profile, the Workshop and the commands show. Its XP is the smithing XP
 * every player earns at the forge and the smelter.
 *
 * @param base    the level the XP has reached, never above {@code cap}
 * @param bonus   levels the blacksmith mastery adds (0 without it)
 * @param cap     the most the profession can reach now
 * @param xp      the smithing XP
 * @param mastery whether the blacksmith is a mastery; if not, {@code cap} is only where it waits to become one
 */
public record BlacksmithLevel(int base, int bonus, int cap, int xp, boolean mastery) {
    /** The level for {@code xp} smithing XP, capped at {@code cap}, plus the mastery's {@code bonus}. */
    public static BlacksmithLevel of(int xp, int bonus, int cap, boolean mastery) {
        return new BlacksmithLevel(ProgressionRules.blacksmithLevel(xp, cap), Math.max(0, bonus), cap, xp, mastery);
    }

    /** The level every rule uses: the base plus the mastery's bonus. */
    public int total() {
        return base + bonus;
    }

    public boolean maxed() {
        return base >= cap;
    }

    public MasteryStage stage() {
        return MasteryStage.of(total());
    }

    /** The XP gained inside the current level and the XP that level needs; both 0 once the cap is reached. */
    public int xpInLevel() {
        return maxed() ? 0 : xp - ProgressionRules.smithingXpFor(base);
    }

    public int xpForLevel() {
        return maxed() ? 0 : ProgressionRules.smithingXpFor(base + 1) - ProgressionRules.smithingXpFor(base);
    }

    /** "Blacksmith lv. N": the same short line on every screen. */
    public Component line() {
        return Component.translatable("screen.mitofus.smithing", total());
    }

    /** The line with the stage and the XP of the level, for the Profile. */
    public Component summary() {
        return Component.translatable("screen.mitofus.blacksmith.summary", line(), stageName(stage()), progress());
    }

    /** What makes up the level: base and mastery bonus, the XP to the next level and the next stage. */
    public List<Component> tooltip() {
        List<Component> lines = new ArrayList<>();
        lines.add(line());
        lines.add(Component.translatable("screen.mitofus.blacksmith.base", base, cap));
        if (bonus > 0) {
            lines.add(Component.translatable("screen.mitofus.blacksmith.bonus", bonus));
        }
        lines.add(progress());
        MasteryStage stage = stage();
        lines.add(Component.translatable("screen.mitofus.blacksmith.stage", stageName(stage)));
        if (stage.ordinal() + 1 < MasteryStage.values().length) {
            MasteryStage next = MasteryStage.values()[stage.ordinal() + 1];
            lines.add(Component.translatable("screen.mitofus.blacksmith.next_stage", stageName(next), next.fromLevel()));
        }
        return lines;
    }

    private Component progress() {
        return ProfessionLevel.progress(maxed(), mastery, xpInLevel(), xpForLevel());
    }

    public static Component stageName(MasteryStage stage) {
        return Component.translatable("npc.mitofus.stage." + stage.key());
    }
}
