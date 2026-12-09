package com.orijua.mitofus.feature.progression;

import com.orijua.mitofus.feature.economy.Money;
import com.orijua.mitofus.feature.npc.MasteryStage;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.List;

/**
 * The blacksmith job level, the one number the forge, the smelter, the Profile, the Workshop and the commands show. Its XP is
 * the smithing XP every player earns at the forge and the smelter, whatever their job; {@code base} is that level, stopped at
 * the blacksmith job's {@code max_level}, and {@code bonus} is the {@code smithing_bonus} of the player's current job.
 *
 * @param base  the level the XP has reached, never above {@code cap}
 * @param bonus levels the current job adds (0 for a job that adds none)
 * @param cap   the blacksmith job's maximum level
 * @param xp    the smithing XP
 */
public record BlacksmithLevel(int base, int bonus, int cap, int xp) {
    /** The level for {@code xp} smithing XP, capped at {@code cap}, plus the job's {@code bonus}. */
    public static BlacksmithLevel of(int xp, int bonus, int cap) {
        return new BlacksmithLevel(ProgressionRules.blacksmithLevel(xp, cap), Math.max(0, bonus), cap, xp);
    }

    /** The level every rule uses: the base plus the job's bonus. */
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
        Component progress = maxed() ? Component.translatable("screen.mitofus.blacksmith.max")
                : Component.translatable("screen.mitofus.blacksmith.xp", Money.format(xpInLevel()), Money.format(xpForLevel()));
        return Component.translatable("screen.mitofus.blacksmith.summary", line(), stageName(stage()), progress);
    }

    /** What makes up the level: base and job bonus, the XP to the next level and the next stage. */
    public List<Component> tooltip() {
        List<Component> lines = new ArrayList<>();
        lines.add(line());
        lines.add(Component.translatable("screen.mitofus.blacksmith.base", base, cap));
        if (bonus > 0) {
            lines.add(Component.translatable("screen.mitofus.blacksmith.bonus", bonus));
        }
        lines.add(maxed() ? Component.translatable("screen.mitofus.blacksmith.max")
                : Component.translatable("screen.mitofus.blacksmith.xp", Money.format(xpInLevel()), Money.format(xpForLevel())));
        MasteryStage stage = stage();
        lines.add(Component.translatable("screen.mitofus.blacksmith.stage", stageName(stage)));
        if (stage.ordinal() + 1 < MasteryStage.values().length) {
            MasteryStage next = MasteryStage.values()[stage.ordinal() + 1];
            lines.add(Component.translatable("screen.mitofus.blacksmith.next_stage", stageName(next), next.fromLevel()));
        }
        return lines;
    }

    public static Component stageName(MasteryStage stage) {
        return Component.translatable("npc.mitofus.stage." + stage.key());
    }
}
