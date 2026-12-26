package com.orijua.mitofus.feature.equipment.option;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.orijua.mitofus.feature.smithing.SmithingHammers;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import java.util.Map;
import java.util.Optional;

/**
 * An option that forged items can roll, from data/<namespace>/mitofus/item_option/<id>.json.
 * {@code applies_to} (an item tag) limits which items can roll it; without it, any item can. A {@code weight} of 0
 * keeps it out of random rolls: only a recipe's {@code fixed_options} can give it (Guadalete's fixed effects).
 * {@code families} names the gear families it can appear in: gear with a {@link GearFamily} rolls only the options that
 * declare it, and ignores {@code applies_to}. Each family may set its own weight and range ({@link FamilyRoll}).
 */
public record ItemOptionDefinition(Component name, int weight, float min, float max, Optional<TagKey<Item>> appliesTo,
                                   Map<GearFamily, FamilyRoll> families, OptionEffect effect) {

    private static final Codec<Integer> WEIGHT = Codec.intRange(0, 1000);

    public static final Codec<ItemOptionDefinition> CODEC = RecordCodecBuilder.<ItemOptionDefinition>create(instance -> instance.group(
            ComponentSerialization.CODEC.fieldOf("name").forGetter(ItemOptionDefinition::name),
            WEIGHT.optionalFieldOf("weight", 10).forGetter(ItemOptionDefinition::weight),
            Codec.FLOAT.fieldOf("min").forGetter(ItemOptionDefinition::min),
            Codec.FLOAT.fieldOf("max").forGetter(ItemOptionDefinition::max),
            TagKey.codec(Registries.ITEM).optionalFieldOf("applies_to").forGetter(ItemOptionDefinition::appliesTo),
            Codec.unboundedMap(GearFamily.CODEC, FamilyRoll.CODEC).optionalFieldOf("families", Map.of()).forGetter(ItemOptionDefinition::families),
            OptionEffect.CODEC.fieldOf("effect").forGetter(ItemOptionDefinition::effect)
    ).apply(instance, ItemOptionDefinition::new)).validate(ItemOptionDefinition::validate);

    /** How the option rolls in one family; what it leaves out is taken from the option itself. */
    public record FamilyRoll(Optional<Integer> weight, Optional<Float> min, Optional<Float> max) {
        public static final Codec<FamilyRoll> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                WEIGHT.optionalFieldOf("weight").forGetter(FamilyRoll::weight),
                Codec.FLOAT.optionalFieldOf("min").forGetter(FamilyRoll::min),
                Codec.FLOAT.optionalFieldOf("max").forGetter(FamilyRoll::max)
        ).apply(instance, FamilyRoll::new));
    }

    /** The weight and range the option rolls with on one piece. */
    public record Roll(int weight, float min, float max) {
    }

    private static DataResult<ItemOptionDefinition> validate(ItemOptionDefinition option) {
        for (GearFamily family : option.families.keySet()) {
            Roll roll = option.inFamily(family);
            if (!(roll.min() <= roll.max())) {
                return DataResult.error(() -> "min above max in family " + family.getSerializedName() + ": " + roll);
            }
        }
        return DataResult.success(option);
    }

    private Roll inFamily(GearFamily family) {
        FamilyRoll own = families.get(family);
        return new Roll(own.weight().orElse(weight), own.min().orElse(min), own.max().orElse(max));
    }

    /** A smithing hammer only rolls options made for it (generic ones, without applies_to, would do nothing on it). */
    public boolean canRollOn(ItemStack stack) {
        return GearFamily.of(stack).map(families::containsKey)
                .orElseGet(() -> appliesTo.map(stack::is).orElse(!stack.is(SmithingHammers.TAG)));
    }

    /** How the option rolls on {@code stack}; empty if it cannot come out on it. */
    public Optional<Roll> rollOn(ItemStack stack) {
        if (!canRollOn(stack)) {
            return Optional.empty();
        }
        return Optional.of(GearFamily.of(stack).map(this::inFamily).orElseGet(() -> new Roll(weight, min, max)))
                .filter(roll -> roll.weight() > 0);
    }
}
