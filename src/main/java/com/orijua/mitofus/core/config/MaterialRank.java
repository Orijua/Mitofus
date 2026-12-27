package com.orijua.mitofus.core.config;

import com.mojang.serialization.Codec;
import net.minecraft.util.StringRepresentable;

/**
 * The ranks of a material that stacks, from worst to best; an ordinary one is the game's own item and has none. A profession gives one
 * rank at a time, that of the last milestone reached (see {@link RankBand}). Only the name and the color live here: what each rank is worth
 * is data. On screen each rank has the name and the color of an equipment rating, Rare to Unique, so there is one ladder to learn; it is not
 * a rating, and the saved names stay as they are. The icon tells the ranks apart by its marks too.
 */
public enum MaterialRank implements StringRepresentable {
    FINE("fine", 0x5FB4F5),
    SELECT("select", 0xE05AD0),
    SUPERIOR("superior", 0xF28C28),
    MASTERWORK("masterwork", 0xE0484A);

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
