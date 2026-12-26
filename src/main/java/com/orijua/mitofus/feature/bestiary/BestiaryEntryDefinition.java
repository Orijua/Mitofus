package com.orijua.mitofus.feature.bestiary;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.world.entity.EntityType;

import java.util.Optional;

/**
 * What the bestiary tells about a studied species, from data/&lt;namespace&gt;/mitofus/bestiary_entry/&lt;id&gt;.json. Every
 * fact is optional; a species with no file shows only its name and what was observed.
 */
public record BestiaryEntryDefinition(EntityType<?> species, Optional<Component> habitat, Optional<Component> resources, Optional<Component> breeding) {
    public static final Codec<BestiaryEntryDefinition> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            BuiltInRegistries.ENTITY_TYPE.byNameCodec().fieldOf("species").forGetter(BestiaryEntryDefinition::species),
            ComponentSerialization.CODEC.optionalFieldOf("habitat").forGetter(BestiaryEntryDefinition::habitat),
            ComponentSerialization.CODEC.optionalFieldOf("resources").forGetter(BestiaryEntryDefinition::resources),
            ComponentSerialization.CODEC.optionalFieldOf("breeding").forGetter(BestiaryEntryDefinition::breeding)
    ).apply(instance, BestiaryEntryDefinition::new));
}
