package com.orijua.mitofus.core.config;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.orijua.mitofus.core.registry.ModDatapackRegistries;

/**
 * What the ordinary cloth garments give when worn. The XP of making and mending them is not here but in {@code job_xp/tailor.json}
 * ({@link JobXpBalance}), and the level to wear a rated one is the {@code cloth} material of {@link EquipLevelBalance}.
 */
public record TailoringBalance(Garment clothTunic) {
    /**
     * @param armor          armor points while worn
     * @param durability     how much wear it takes before it breaks
     * @param enchantability how well it takes enchantments at the table (leather has 15)
     */
    public record Garment(int armor, int durability, int enchantability) {
        static final Codec<Garment> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                BalanceData.whole(0, 30).fieldOf("armor").forGetter(Garment::armor),
                BalanceData.whole(1, 10_000).fieldOf("durability").forGetter(Garment::durability),
                BalanceData.whole(0, 100).fieldOf("enchantability").forGetter(Garment::enchantability)
        ).apply(instance, Garment::new));
    }

    public static final TailoringBalance DEFAULT = new TailoringBalance(new Garment(1, 80, 15));

    /** The shape of {@code data/mitofus/mitofus/tailoring/default.json}. */
    public static final Codec<TailoringBalance> CODEC = BalanceData.checked(RecordCodecBuilder.create(instance -> instance.group(
            Garment.CODEC.fieldOf("cloth_tunic").forGetter(TailoringBalance::clothTunic)
    ).apply(instance, TailoringBalance::new)));

    /** The numbers in force (see {@link BalanceData}). */
    public static TailoringBalance current() {
        return BalanceData.current(ModDatapackRegistries.TAILORING, DEFAULT);
    }
}
