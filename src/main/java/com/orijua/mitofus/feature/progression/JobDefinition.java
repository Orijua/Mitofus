package com.orijua.mitofus.feature.progression;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.resources.ResourceLocation;

import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * A job (profession) as written in data/<namespace>/mitofus/job/<id>.json: how the player earns a living.
 * Like classes, the basic ones are {@code selectable}; the others can only be a quest's {@code job_reward}.
 * {@code smithing_bonus} is added to the blacksmith level while this is the player's job. {@code max_level} caps the job's own
 * level: the blacksmith's comes from the smithing XP every player earns at the forge and the smelter, any other job's from its
 * {@code job_xp} file ({@link ProfessionService}), and a job without one has no level.
 * {@code earned_level} says that the job has that file, so taking the job teaches it even while the file is missing or broken.
 * {@code learn_quest} is the artisan's trial: until the player has completed that quest, the job cannot be chosen or changed to
 * (the completed trial is the artisan's invitation, see {@link JobInvitations}); a job without one is open to everyone.
 */
public record JobDefinition(
        Component name,
        Component description,
        boolean legendary,
        boolean selectable,
        Map<StatType, Integer> bonusStats,
        int smithingBonus,
        List<ResourceLocation> skills,
        int changeCost,
        int maxLevel,
        boolean earnedLevel,
        Optional<ResourceLocation> learnQuest) {
    /** Gold coins asked to change to this job once the free change is used. */
    public static final int DEFAULT_CHANGE_COST = 1;
    /** The level a job stops at when its JSON gives none (the jobs design caps them at 100). */
    public static final int DEFAULT_MAX_LEVEL = 100;
    /** The highest {@code max_level} a job may have. */
    public static final int MAX_LEVEL_LIMIT = 1000;

    public static final Codec<JobDefinition> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            ComponentSerialization.CODEC.fieldOf("name").forGetter(JobDefinition::name),
            ComponentSerialization.CODEC.optionalFieldOf("description", Component.empty()).forGetter(JobDefinition::description),
            Codec.BOOL.optionalFieldOf("legendary", false).forGetter(JobDefinition::legendary),
            Codec.BOOL.optionalFieldOf("selectable", true).forGetter(JobDefinition::selectable),
            Codec.unboundedMap(StatType.CODEC, Codec.INT).optionalFieldOf("bonus_stats", Map.of()).forGetter(JobDefinition::bonusStats),
            Codec.intRange(0, 100).optionalFieldOf("smithing_bonus", 0).forGetter(JobDefinition::smithingBonus),
            ResourceLocation.CODEC.listOf().optionalFieldOf("skills", List.of()).forGetter(JobDefinition::skills),
            Codec.intRange(0, 100_000).optionalFieldOf("change_cost", DEFAULT_CHANGE_COST).forGetter(JobDefinition::changeCost),
            Codec.intRange(1, MAX_LEVEL_LIMIT).optionalFieldOf("max_level", DEFAULT_MAX_LEVEL).forGetter(JobDefinition::maxLevel),
            Codec.BOOL.optionalFieldOf("earned_level", false).forGetter(JobDefinition::earnedLevel),
            ResourceLocation.CODEC.optionalFieldOf("learn_quest").forGetter(JobDefinition::learnQuest)
    ).apply(instance, JobDefinition::new));
}
