package com.orijua.mitofus.core.config;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.TagKey;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.level.block.Block;

import java.util.List;
import java.util.Map;

/**
 * How a job earns its own level, as written in {@code data/<namespace>/mitofus/job_xp/<job id>.json}. A job without this file has no
 * earned level. The blacksmith has none here on purpose: its level comes from the smithing XP every player has
 * ({@code progression.BlacksmithLevel}).
 *
 * @param xpPerLevelSquared total XP of level L is this times L squared (the smithing curve uses 10)
 * @param milestones        the levels the Profile marks, in ascending order; they give nothing by themselves
 * @param activities        the finished work that gives XP and how much each piece of it gives
 */
public record JobXpBalance(int xpPerLevelSquared, List<Integer> milestones, Map<Activity, Reward> activities) {
    /** With the highest {@code max_level} a job may have (1000), the XP of the last level still fits an int. */
    public static final int MAX_XP_PER_LEVEL_SQUARED = 2000;

    /** The kinds of finished work the mod can recognise (see {@code quest.goal.JobActivity}). */
    public enum Activity implements StringRepresentable {
        /** A ripe crop harvested by a player: one per plant, whatever it drops. */
        MATURE_CROP("mature_crop");

        public static final Codec<Activity> CODEC = StringRepresentable.fromEnum(Activity::values);

        private final String name;

        Activity(String name) {
            this.name = name;
        }

        @Override
        public String getSerializedName() {
            return name;
        }
    }

    /** The XP one piece of work gives, and the blocks it counts for: another mod's crop joins by being added to the tag, if it is a {@code CropBlock}. */
    public record Reward(TagKey<Block> blocks, int xp) {
        static final Codec<Reward> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                TagKey.hashedCodec(Registries.BLOCK).fieldOf("blocks").forGetter(Reward::blocks),
                BalanceData.whole(0, 100_000).fieldOf("xp").forGetter(Reward::xp)
        ).apply(instance, Reward::new));
    }

    public JobXpBalance {
        milestones = List.copyOf(milestones);
        activities = Map.copyOf(activities);
        int previous = 0;
        for (int milestone : milestones) {
            if (milestone <= previous) {
                throw new IllegalArgumentException("milestones must be positive and in ascending order: " + milestones);
            }
            previous = milestone;
        }
    }

    public static final Codec<JobXpBalance> CODEC = BalanceData.checked(RecordCodecBuilder.create(instance -> instance.group(
            BalanceData.whole(1, MAX_XP_PER_LEVEL_SQUARED).fieldOf("xp_per_level_squared").forGetter(JobXpBalance::xpPerLevelSquared),
            BalanceData.WHOLE.listOf().optionalFieldOf("milestones", List.of()).forGetter(JobXpBalance::milestones),
            Codec.unboundedMap(Activity.CODEC, Reward.CODEC).fieldOf("activities").forGetter(JobXpBalance::activities)
    ).apply(instance, JobXpBalance::new)));
}
