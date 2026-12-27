package com.orijua.mitofus.feature.equipment;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.orijua.mitofus.core.config.RarityBalance;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.util.ByIdMap;
import net.minecraft.util.StringRepresentable;

/**
 * Item rating tiers, from worst to best: Common, Rare, Epic, Exceptional, Unique, Legendary, Ancestral and Mythic.
 * Only the name and the text color live here; every other per-rank number (attack bonus, options, hammer bonus, roll
 * weight, price...) is data, see {@link RarityBalance}.
 */
public enum ItemRating implements StringRepresentable {
    COMMON("common", 0xFFFFFF),
    RARE("rare", 0x5FB4F5),
    EPIC("epic", 0xE05AD0),
    EXCEPTIONAL("exceptional", 0xF28C28),
    UNIQUE("unique", 0xE0484A),
    LEGENDARY("legendary", 0xF2C134),
    ANCESTRAL("ancestral", 0xB0102A),
    MYTHIC("mythic", 0x3FE0D0);

    /** The lowest and highest ratings, so no rule has to name the ends. */
    public static final ItemRating LOWEST = COMMON;
    public static final ItemRating HIGHEST = MYTHIC;

    /** The name Common had before there were eight ratings: items saved with it still load, as Common. */
    private static final String OLD_COMMON = "normal";

    // Codec = how it is saved to disk (NBT/JSON); StreamCodec = how it travels over the network.
    public static final Codec<ItemRating> CODEC = Codec.STRING.comapFlatMap(ItemRating::parse, ItemRating::getSerializedName);
    public static final StreamCodec<ByteBuf, ItemRating> STREAM_CODEC = ByteBufCodecs.idMapper(
            ByIdMap.continuous(ItemRating::ordinal, values(), ByIdMap.OutOfBoundsStrategy.CLAMP),
            ItemRating::ordinal);

    private final String name;
    private final int color;

    ItemRating(String name, int color) {
        this.name = name;
        this.color = color;
    }

    /** The rating with this saved name; {@code "normal"} reads as Common. */
    public static DataResult<ItemRating> parse(String name) {
        if (OLD_COMMON.equals(name)) {
            return DataResult.success(COMMON);
        }
        for (ItemRating rating : values()) {
            if (rating.name.equals(name)) {
                return DataResult.success(rating);
            }
        }
        return DataResult.error(() -> "Unknown rating: " + name);
    }

    @Override
    public String getSerializedName() {
        return name;
    }

    public int color() {
        return color;
    }

    /** Flat attack damage added on top of the weapon's base damage (data: {@code rarity} attack_bonus). For a given piece, {@link EquipmentRules#attackBonus}. */
    public double attackDamageBonus() {
        return RarityBalance.current().attackBonus(this);
    }

    public Component displayName() {
        return Component.translatable("rating.mitofus." + name).withColor(color);
    }
}
