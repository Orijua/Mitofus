package com.orijua.mitofus.feature.farming;

import com.mojang.serialization.MapCodec;
import com.orijua.mitofus.core.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.BushBlock;
import net.minecraft.world.level.block.state.BlockState;

/**
 * The wild mountain thyme. It is not a crop on purpose: it never grows, and picking it is no farmer's work and no harvest for a quest.
 * It has no item of its own and nothing places it in the world yet.
 */
public final class WildHerbBlock extends BushBlock {
    public static final MapCodec<WildHerbBlock> CODEC = simpleCodec(WildHerbBlock::new);

    public WildHerbBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected MapCodec<WildHerbBlock> codec() {
        return CODEC;
    }

    @Override
    public ItemStack getCloneItemStack(LevelReader level, BlockPos pos, BlockState state) {
        return new ItemStack(ModItems.MOUNTAIN_THYME_CUTTING.get());
    }
}
