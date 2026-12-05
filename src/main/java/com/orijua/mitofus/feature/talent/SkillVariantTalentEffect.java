package com.orijua.mitofus.feature.talent;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.resources.ResourceLocation;

/**
 * Lets the player use {@code variant} in place of {@code skill} when this node is the class's chosen variant, e.g. the
 * frontal sweep of Heavy Strike: {"type": "skill_variant", "skill": "mitofus:heavy_strike", "variant": "mitofus:heavy_strike_sweep"}.
 * Both are skill JSONs. The base skill keeps its slot, cost, cooldown, wear, talent boosts and mastery (see SkillVariants).
 */
public record SkillVariantTalentEffect(ResourceLocation skill, ResourceLocation variant) implements TalentEffect {
    public static final MapCodec<SkillVariantTalentEffect> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
            ResourceLocation.CODEC.fieldOf("skill").forGetter(SkillVariantTalentEffect::skill),
            ResourceLocation.CODEC.fieldOf("variant").forGetter(SkillVariantTalentEffect::variant)
    ).apply(instance, SkillVariantTalentEffect::new));

    @Override
    public TalentEffectType type() {
        return TalentEffectType.SKILL_VARIANT;
    }
}
