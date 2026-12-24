package com.orijua.mitofus.feature.progression;

import com.orijua.mitofus.core.config.JobXpBalance;
import com.orijua.mitofus.feature.economy.Money;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

/**
 * The earned level of a profession, worked out from its XP and its {@code job_xp} data; nothing here is saved.
 *
 * @param level      the level the XP has reached, never above {@code cap}
 * @param cap        the most the profession can reach now
 * @param xp         all the XP earned; what goes past the cap is kept
 * @param curve      total XP of level L is this times L squared
 * @param milestones the milestones the profession can reach now, in ascending order
 * @param mastery    whether the profession is a mastery; if not, {@code cap} is only where it waits to become one
 */
public record ProfessionLevel(int level, int cap, int xp, int curve, List<Integer> milestones, boolean mastery) {
    public static ProfessionLevel of(int xp, int cap, boolean mastery, JobXpBalance balance) {
        int curve = balance.xpPerLevelSquared();
        return new ProfessionLevel(Math.min(ProgressionRules.quadraticLevel(xp, curve), Math.max(0, cap)), cap, xp, curve,
                balance.milestones().stream().filter(milestone -> milestone <= cap).toList(), mastery);
    }

    public boolean maxed() {
        return level >= cap;
    }

    /** The XP gained inside the current level and the XP that level needs; both 0 once the cap is reached. */
    public int xpInLevel() {
        return maxed() ? 0 : xp - ProgressionRules.quadraticXpFor(level, curve);
    }

    public int xpForLevel() {
        return maxed() ? 0 : ProgressionRules.quadraticXpFor(level + 1, curve) - ProgressionRules.quadraticXpFor(level, curve);
    }

    public List<Integer> reachedMilestones() {
        return milestones.stream().filter(milestone -> milestone <= level).toList();
    }

    /** The next milestone's level, or 0 when none is left. */
    public int nextMilestone() {
        return milestones.stream().filter(milestone -> milestone > level).findFirst().orElse(0);
    }

    /** One line for the Profile: the job's level, its XP and where its milestones stand. */
    public Component summary(Component job) {
        Component line = Component.translatable("screen.mitofus.profession.summary", job, level, progress());
        return milestones.isEmpty() ? line : Component.translatable("screen.mitofus.profession.with_milestone", line, milestoneLine());
    }

    public List<Component> tooltip(Component job) {
        List<Component> lines = new ArrayList<>();
        lines.add(Component.translatable("screen.mitofus.profession.level", job, level, cap));
        lines.add(progress());
        if (!reachedMilestones().isEmpty()) {
            lines.add(Component.translatable("screen.mitofus.profession.milestones_reached",
                    reachedMilestones().stream().map(String::valueOf).collect(Collectors.joining(", "))));
        }
        if (nextMilestone() > 0) {
            lines.add(Component.translatable("screen.mitofus.profession.milestone_next", nextMilestone()));
        }
        return lines;
    }

    private Component progress() {
        return progress(maxed(), mastery, xpInLevel(), xpForLevel());
    }

    /** The XP of the level, or what "no more XP" means: the end, or only the limit of a profession that is no mastery. */
    static Component progress(boolean maxed, boolean mastery, int xpInLevel, int xpForLevel) {
        if (maxed) {
            return Component.translatable(mastery ? "screen.mitofus.blacksmith.max" : "screen.mitofus.profession.limit");
        }
        return Component.translatable("screen.mitofus.blacksmith.xp", Money.format(xpInLevel), Money.format(xpForLevel));
    }

    private Component milestoneLine() {
        List<Integer> reached = reachedMilestones();
        if (reached.isEmpty()) {
            return Component.translatable("screen.mitofus.profession.milestone_next", nextMilestone());
        }
        return nextMilestone() == 0 ? Component.translatable("screen.mitofus.profession.milestone_reached", reached.getLast())
                : Component.translatable("screen.mitofus.profession.milestone_reached_next", reached.getLast(), nextMilestone());
    }
}
