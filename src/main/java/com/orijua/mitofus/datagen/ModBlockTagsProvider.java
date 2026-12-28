package com.orijua.mitofus.datagen;

import com.orijua.mitofus.Mitofus;
import com.orijua.mitofus.core.registry.ModBlocks;
import net.minecraft.core.HolderLookup;
import net.minecraft.data.PackOutput;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.common.data.BlockTagsProvider;
import net.neoforged.neoforge.common.data.ExistingFileHelper;

import java.util.concurrent.CompletableFuture;

final class ModBlockTagsProvider extends BlockTagsProvider {
    ModBlockTagsProvider(PackOutput output, CompletableFuture<HolderLookup.Provider> lookup, ExistingFileHelper files) {
        super(output, lookup, Mitofus.MODID, files);
    }

    @Override
    protected void addTags(HolderLookup.Provider provider) {
        tag(BlockTags.MINEABLE_WITH_PICKAXE).add(ModBlocks.SMITHING_ANVIL.get(), ModBlocks.SMELTER.get(), ModBlocks.MOUNTAIN_THYME_CAULDRON.get(), ModBlocks.COOKING_POT.get(),
                ModBlocks.MITHRIL_ORE.get(), ModBlocks.DEEPSLATE_MITHRIL_ORE.get(),
                ModBlocks.WOLFRAM_ORE.get(), ModBlocks.DEEPSLATE_WOLFRAM_ORE.get(), ModBlocks.AZURITE_ORE.get(),
                ModBlocks.DEEPSLATE_AZURITE_ORE.get());
        tag(BlockTags.MINEABLE_WITH_AXE).add(ModBlocks.COMMISSION_BOARD.get(), ModBlocks.CUTTING_BLOCK.get());
        tag(BlockTags.NEEDS_DIAMOND_TOOL).add(ModBlocks.AZURITE_ORE.get(), ModBlocks.DEEPSLATE_AZURITE_ORE.get());
        tag(BlockTags.NEEDS_STONE_TOOL).add(ModBlocks.WOLFRAM_ORE.get(), ModBlocks.DEEPSLATE_WOLFRAM_ORE.get());
        tag(BlockTags.NEEDS_IRON_TOOL).add(ModBlocks.MITHRIL_ORE.get(), ModBlocks.DEEPSLATE_MITHRIL_ORE.get());
        // As every crop: bees help it, and the farmland under it does not turn back into dirt when it dries.
        tag(BlockTags.CROPS).add(ModBlocks.MOUNTAIN_THYME.get());
        tag(BlockTags.MAINTAINS_FARMLAND).add(ModBlocks.MOUNTAIN_THYME.get());
        tag(BlockTags.CAULDRONS).add(ModBlocks.MOUNTAIN_THYME_CAULDRON.get());
        // What an arch to Mitofus may be built with.
        tag(com.orijua.mitofus.feature.portal.PortalService.FRAME).add(Blocks.STONE_BRICKS, Blocks.MOSSY_STONE_BRICKS, Blocks.CRACKED_STONE_BRICKS,
                Blocks.CHISELED_STONE_BRICKS);
        // No snow on the Cuélebre's heap, even if somebody opens the roof.
        tag(BlockTags.SNOW_LAYER_CANNOT_SURVIVE_ON).add(ModBlocks.CUELEBRE_GOLD.get());
        // c:ores, shared with other mods.
        tag(Tags.Blocks.ORES).add(ModBlocks.MITHRIL_ORE.get(), ModBlocks.DEEPSLATE_MITHRIL_ORE.get(), ModBlocks.WOLFRAM_ORE.get(),
                ModBlocks.DEEPSLATE_WOLFRAM_ORE.get(), ModBlocks.AZURITE_ORE.get(),
                ModBlocks.DEEPSLATE_AZURITE_ORE.get());
    }
}
