package com.orijua.mitofus.feature.farming;

import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemNameBlockItem;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.block.Block;
import net.neoforged.neoforge.common.util.FakePlayer;

/** A cutting that any player plants on farmland, like a seed. Only a machine is refused, before anything is placed or used up. */
public final class HerbCuttingItem extends ItemNameBlockItem {
    public HerbCuttingItem(Block crop, Properties properties) {
        super(crop, properties);
    }

    @Override
    public InteractionResult place(BlockPlaceContext context) {
        return context.getPlayer() == null || context.getPlayer() instanceof FakePlayer ? InteractionResult.FAIL : super.place(context);
    }
}
