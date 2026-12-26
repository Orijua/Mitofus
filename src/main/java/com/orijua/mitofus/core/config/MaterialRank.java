package com.orijua.mitofus.core.config;

import com.mojang.serialization.Codec;
import net.minecraft.util.StringRepresentable;

/**
 * The ranks of a material that stacks, from worst to best; an ordinary one is the game's own item and has none. A profession gives one
 * rank at a time, that of the last milestone reached (see {@link RankBand}). Only the name and the color live here: what each rank is worth
 * is data. No color is that of an equipment rating, and the icon tells the ranks apart by its marks too.
 */
public enum MaterialRank implements StringRepresentable {
    FINE("fine", 0xC6D9A6),
    SELECT("select", 0x8FE04A),
    SUPERIOR("superior", 0x1F9D55),
    MASTERWORK("masterwork", 0x7C5CFF);

    public static final Codec<MaterialRank> CODEC = StringRepresentable.fromEnum(MaterialRank::values);

    private final String name;
    private final int color;

    MaterialRank(String name, int color) {
        this.name = name;
        this.color = color;
    }

    @Override
    public String getSerializedName() {
        return name;
    }

    /** RGB, with no alpha. */
    public int color() {
        return color;
    }
}
