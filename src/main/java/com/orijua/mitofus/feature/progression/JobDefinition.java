package com.orijua.mitofus.feature.progression;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.resources.ResourceLocation;

import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * A profession as written in data/<namespace>/mitofus/job/<id>.json. Everybody can work in every one; what this gives belongs to those the
 * player has made a mastery ({@link ProfessionService}).
 * {@code max_level} is how far it rises as a mastery: the blacksmith's level comes from the smithing XP every player earns at the forge and
 * the smelter, any other's from its {@code job_xp} file, and one without that file has no level.
 * {@code smithing_bonus} is added to the blacksmith level and {@code skills} are known while it is a mastery.
 * {@code legendary_form_of} names the profession this is the legendary form of: earned only with a quest's {@code job_reward}, it replaces
 * what that profession gives as a mastery. Only a legendary form may have {@code bonus_stats}: ordinary professions give no attributes.
 */
public record JobDefinition(
        Component name,
        Component description,
        Optional<ResourceLocation> legendaryFormOf,
        Map<StatType, Integer> bonusStats,
        int smithingBonus,
        List<ResourceLocation> skills,
        int maxLevel) {
    /** The level a mastery stops at when its JSON gives none. */
    public static final int DEFAULT_MAX_LEVEL = 100;
    /** The highest {@code max_level} a profession may have. */
    public static final int MAX_LEVEL_LIMIT = 1000;

    public static final Codec<JobDefinition> CODEC = RecordCodecBuilder.<JobDefinition>create(instance -> instance.group(
            ComponentSerialization.CODEC.fieldOf("name").forGetter(JobDefinition::name),
            ComponentSerialization.CODEC.optionalFieldOf("description", Component.empty()).forGetter(JobDefinition::description),
            ResourceLocation.CODEC.optionalFieldOf("legendary_form_of").forGetter(JobDefinition::legendaryFormOf),
            Codec.unboundedMap(StatType.CODEC, Codec.INT).optionalFieldOf("bonus_stats", Map.of()).forGetter(JobDefinition::bonusStats),
            Codec.intRange(0, 100).optionalFieldOf("smithing_bonus", 0).forGetter(JobDefinition::smithingBonus),
            ResourceLocation.CODEC.listOf().optionalFieldOf("skills", List.of()).forGetter(JobDefinition::skills),
            Codec.intRange(1, MAX_LEVEL_LIMIT).optionalFieldOf("max_level", DEFAULT_MAX_LEVEL).forGetter(JobDefinition::maxLevel)
    ).apply(instance, JobDefinition::new)).validate(job -> job.legendary() || job.bonusStats().isEmpty() ? DataResult.success(job)
            : DataResult.error(() -> "an ordinary profession gives no bonus_stats"));

    public boolean legendary() {
        return legendaryFormOf.isPresent();
    }
}
