package com.orijua.mitofus.feature.equipment;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.orijua.mitofus.core.registry.Definitions;
import com.orijua.mitofus.core.registry.ModDatapackRegistries;
import com.orijua.mitofus.feature.equipment.option.RolledOption;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import java.util.List;
import java.util.Optional;

/**
 * What a named weapon or armor piece always does, from data/<namespace>/mitofus/signature/<item path>.json; the file's id
 * is the item's id (data/mitofus/mitofus/signature/dry_amber_sword.json is mitofus:dry_amber_sword).
 * {@code options} are item options with a set value that every copy of the item has, on top of any rolled ones, so a
 * change in the JSON reaches the copies players already own. {@code piercing} and {@code extra_charge_ticks} tune
 * crossbows: enemies a bolt passes through, and ticks added to (or, negative, taken from) the vanilla charge time.
 */
public record SignatureDefinition(List<RolledOption> options, int piercing, int extraChargeTicks) {
    public static final Codec<SignatureDefinition> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            RolledOption.CODEC.listOf().optionalFieldOf("options", List.of()).forGetter(SignatureDefinition::options),
            Codec.intRange(0, 5).optionalFieldOf("piercing", 0).forGetter(SignatureDefinition::piercing),
            Codec.intRange(-20, 40).optionalFieldOf("extra_charge_ticks", 0).forGetter(SignatureDefinition::extraChargeTicks)
    ).apply(instance, SignatureDefinition::new));

    public static Optional<SignatureDefinition> of(Item item) {
        return Definitions.get(ModDatapackRegistries.SIGNATURE, BuiltInRegistries.ITEM.getKey(item));
    }

    /** The fixed options of the stack's item; empty for items with no signature. */
    public static List<RolledOption> optionsOf(ItemStack stack) {
        return stack.isEmpty() ? List.of() : of(stack.getItem()).map(SignatureDefinition::options).orElse(List.of());
    }
}
