package com.orijua.mitofus.feature.combination;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.resources.ResourceLocation;

import java.util.List;
import java.util.Optional;

/**
 * The name of a combination of branches, as written in data/&lt;namespace&gt;/mitofus/combination/&lt;id&gt;.json: {@code branches} lists one to
 * three different classes (in any order) and {@code name} is what the player's class is called while they hold exactly those. A set with
 * no entry gets a name made of its branches ({@link CombinationText}), so this list can grow without ever blocking anything.
 * <p>
 * A final class may also have {@code talents} of its own ({@link CombinationTalent}) and a {@code legendary}: the name its holders get
 * once they become legendary, and which of its talents comes with that status (the exclusive skill).
 */
public record CombinationDefinition(List<ResourceLocation> branches, Component name, List<CombinationTalent> talents,
                                    Optional<Legendary> legendary) {
    public static final Codec<CombinationDefinition> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            ResourceLocation.CODEC.listOf().fieldOf("branches").forGetter(CombinationDefinition::branches),
            ComponentSerialization.CODEC.fieldOf("name").forGetter(CombinationDefinition::name),
            CombinationTalent.CODEC.listOf().optionalFieldOf("talents", List.of()).forGetter(CombinationDefinition::talents),
            Legendary.CODEC.optionalFieldOf("legendary").forGetter(CombinationDefinition::legendary)
    ).apply(instance, CombinationDefinition::new));

    public CombinationDefinition(List<ResourceLocation> branches, Component name) {
        this(branches, name, List.of(), Optional.empty());
    }

    public Optional<CombinationTalent> talent(String id) {
        return talents.stream().filter(talent -> talent.id().equals(id)).findFirst();
    }

    /** The legendary version of a final class: its name and the id of the talent that comes with the status. */
    public record Legendary(Component name, String talent) {
        public static final Codec<Legendary> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                ComponentSerialization.CODEC.fieldOf("name").forGetter(Legendary::name),
                Codec.STRING.fieldOf("talent").forGetter(Legendary::talent)
        ).apply(instance, Legendary::new));
    }
}
