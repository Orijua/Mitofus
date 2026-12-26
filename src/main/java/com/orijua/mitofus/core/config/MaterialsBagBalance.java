package com.orijua.mitofus.core.config;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.orijua.mitofus.core.registry.ModDatapackRegistries;

/**
 * How big everyone's materials bag is. What it takes is the item tag {@code mitofus:bag_materials}.
 *
 * @param rows rows of 9 slots. With fewer than before, what is in the rows that went can still be taken out
 */
public record MaterialsBagBalance(int rows) {
    /** As many as a chest window can show. */
    public static final int MAX_ROWS = 6;

    public static final MaterialsBagBalance DEFAULT = new MaterialsBagBalance(2);

    /** The shape of {@code data/mitofus/mitofus/materials_bag/default.json}. */
    public static final Codec<MaterialsBagBalance> CODEC = BalanceData.checked(RecordCodecBuilder.create(instance -> instance.group(
            BalanceData.whole(1, MAX_ROWS).fieldOf("rows").forGetter(MaterialsBagBalance::rows)
    ).apply(instance, MaterialsBagBalance::new)));

    /** The numbers in force (see {@link BalanceData}). */
    public static MaterialsBagBalance current() {
        return BalanceData.current(ModDatapackRegistries.MATERIALS_BAG, DEFAULT);
    }
}
