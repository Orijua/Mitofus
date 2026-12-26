package com.orijua.mitofus.feature.equipment;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;

/**
 * Who can have made a piece, from data/<namespace>/mitofus/maker/<id>.json: the name its tooltip shows and the trait of
 * their work. {@code durability_bonus} is the share added to the maximum durability (0.1 is +10%); a maker without it has no trait.
 */
public record MakerDefinition(Component name, double durabilityBonus) {
    public static final double MAX_DURABILITY_BONUS = 10.0;

    public static final Codec<MakerDefinition> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            ComponentSerialization.CODEC.fieldOf("name").forGetter(MakerDefinition::name),
            Codec.doubleRange(0.0, MAX_DURABILITY_BONUS).optionalFieldOf("durability_bonus", 0.0).forGetter(MakerDefinition::durabilityBonus)
    ).apply(instance, MakerDefinition::new));

    /** The maximum durability of this maker's version of a piece that has {@code base}, rounded down. */
    public int durability(int base) {
        // The margin keeps a product that should be whole (such as 100 * 1.1) from falling just under it.
        return (int) Math.floor(base * (1.0 + durabilityBonus) + 1.0E-6);
    }
}
