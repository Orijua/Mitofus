package com.orijua.mitofus.feature.combination;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.orijua.mitofus.feature.talent.TalentEffect;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;

import java.util.List;

/**
 * A talent of a final class (a combination of three branches), written inside its combination file: {@code id} names it within
 * that combination, {@code effects} are the same effects a talent node has. A quest's {@code talent_reward} or the Golden Orb
 * gives it (see {@link LegendService}); it works only while the player holds the combination's branches, in any slot order.
 */
public record CombinationTalent(String id, Component name, Component description, List<TalentEffect> effects) {
    public static final Codec<CombinationTalent> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.STRING.fieldOf("id").forGetter(CombinationTalent::id),
            ComponentSerialization.CODEC.fieldOf("name").forGetter(CombinationTalent::name),
            ComponentSerialization.CODEC.optionalFieldOf("description", Component.empty()).forGetter(CombinationTalent::description),
            TalentEffect.CODEC.listOf().fieldOf("effects").forGetter(CombinationTalent::effects)
    ).apply(instance, CombinationTalent::new));
}
