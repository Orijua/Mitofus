package com.orijua.mitofus.core.config;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.orijua.mitofus.Mitofus;
import com.orijua.mitofus.core.registry.ModDatapackRegistries;
import net.minecraft.resources.ResourceLocation;

import java.util.List;
import java.util.Optional;

/**
 * The milestone perks of a job, one file per job: {@code data/mitofus/mitofus/job_perk/<job>.json}. Only the blacksmith has one.
 * The game rule and the texts read the same tiers.
 *
 * @param slowerWear the tiers of slower combat gear wear, by rising level; the highest one reached replaces the others
 */
public record JobPerkBalance(List<Tier> slowerWear) {
    public static final ResourceLocation BLACKSMITH = Mitofus.id("blacksmith");
    public static final int MAX_LEVEL = 1000;
    /** Gear must always wear in the end. */
    public static final int MAX_PERCENT = 90;

    /** The blacksmith's pilot values. */
    public static final JobPerkBalance DEFAULT = new JobPerkBalance(List.of(new Tier(25, 15), new Tier(50, 25), new Tier(100, 35)));

    /**
     * One milestone.
     *
     * @param level   the job level, earned with XP, that unlocks it
     * @param percent how much slower the gear wears in total, not on top of the tier before
     */
    public record Tier(int level, int percent) {
        public Tier {
            if (level < 1 || level > MAX_LEVEL) {
                throw new IllegalArgumentException("slower_wear.level must be between 1 and " + MAX_LEVEL + ": " + level);
            }
            if (percent < 1 || percent > MAX_PERCENT) {
                throw new IllegalArgumentException("slower_wear.percent must be between 1 and " + MAX_PERCENT + ": " + percent);
            }
        }

        static final Codec<Tier> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                BalanceData.WHOLE.fieldOf("level").forGetter(Tier::level),
                BalanceData.WHOLE.fieldOf("percent").forGetter(Tier::percent)
        ).apply(instance, Tier::new));
    }

    public JobPerkBalance {
        slowerWear = List.copyOf(slowerWear);
        if (slowerWear.isEmpty()) {
            throw new IllegalArgumentException("slower_wear needs at least one tier");
        }
        for (int i = 1; i < slowerWear.size(); i++) {
            if (slowerWear.get(i).level() <= slowerWear.get(i - 1).level() || slowerWear.get(i).percent() <= slowerWear.get(i - 1).percent()) {
                throw new IllegalArgumentException("slower_wear tiers must rise in level and percent: " + slowerWear);
            }
        }
    }

    public static final Codec<JobPerkBalance> CODEC = BalanceData.checked(RecordCodecBuilder.create(instance -> instance.group(
            Tier.CODEC.listOf().fieldOf("slower_wear").forGetter(JobPerkBalance::slowerWear)
    ).apply(instance, JobPerkBalance::new)));

    /** The blacksmith's perks in force, or the defaults before a world is loaded. */
    public static JobPerkBalance blacksmith() {
        return BalanceData.current(ModDatapackRegistries.JOB_PERK, BLACKSMITH, DEFAULT);
    }

    /** How many tiers {@code level} has reached. */
    public int earned(int level) {
        return (int) slowerWear.stream().filter(tier -> tier.level() <= level).count();
    }

    /** The one tier that counts at {@code level}: the highest reached. */
    public Optional<Tier> active(int level) {
        int earned = earned(level);
        return earned == 0 ? Optional.empty() : Optional.of(slowerWear.get(earned - 1));
    }

    /** The next tier to reach from {@code level}. */
    public Optional<Tier> next(int level) {
        int earned = earned(level);
        return earned == slowerWear.size() ? Optional.empty() : Optional.of(slowerWear.get(earned));
    }
}
