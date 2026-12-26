package com.orijua.mitofus.feature.farming;

import com.mojang.serialization.MapCodec;
import com.orijua.mitofus.core.registry.ModItems;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.block.BeetrootBlock;

/**
 * The cultivated mountain thyme. It grows like the game's own four-stage crop, the beetroot: same farmland, light, pace and bone meal.
 * What it drops is in its loot table, and it pays the farmer because it is in {@code #mitofus:farmer_crops}.
 */
public final class HerbCropBlock extends BeetrootBlock {
    public static final MapCodec<BeetrootBlock> CODEC = simpleCodec(HerbCropBlock::new);

    public HerbCropBlock(Properties properties) {
        super(properties);
    }

    @Override
    public MapCodec<BeetrootBlock> codec() {
        return CODEC;
    }

    @Override
    protected ItemLike getBaseSeedId() {
        return ModItems.MOUNTAIN_THYME_CUTTING;
    }
}
