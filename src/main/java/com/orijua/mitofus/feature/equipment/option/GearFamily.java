package com.orijua.mitofus.feature.equipment.option;

import com.mojang.serialization.Codec;
import com.orijua.mitofus.feature.equipment.BowRarity;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.item.ItemStack;

import java.util.Optional;

/**
 * A family of gear that only rolls the options that declare it (the {@code families} field of {@link ItemOptionDefinition}).
 * Gear with no family here, for now everything but the ordinary bow, follows the {@code applies_to} rule.
 */
public enum GearFamily implements StringRepresentable {
    RANGED("ranged");

    public static final Codec<GearFamily> CODEC = StringRepresentable.fromEnum(GearFamily::values);

    private final String name;

    GearFamily(String name) {
        this.name = name;
    }

    public static Optional<GearFamily> of(ItemStack stack) {
        return BowRarity.appliesTo(stack) ? Optional.of(RANGED) : Optional.empty();
    }

    @Override
    public String getSerializedName() {
        return name;
    }
}
