package com.orijua.mitofus.feature.combination;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.resources.ResourceLocation;

/** A quest's {@code talent_reward}: talent {@code talent} of final class {@code combination} (see {@link LegendService#grantTalent}). */
public record TalentReward(ResourceLocation combination, String talent) {
    public static final Codec<TalentReward> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            ResourceLocation.CODEC.fieldOf("combination").forGetter(TalentReward::combination),
            Codec.STRING.fieldOf("talent").forGetter(TalentReward::talent)
    ).apply(instance, TalentReward::new));
}
