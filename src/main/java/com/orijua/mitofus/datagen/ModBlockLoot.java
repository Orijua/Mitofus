package com.orijua.mitofus.datagen;

import com.orijua.mitofus.core.registry.ModBlocks;
import com.orijua.mitofus.core.registry.ModItems;
import com.orijua.mitofus.feature.board.CommissionBoardBlock;
import com.orijua.mitofus.feature.farming.HerbCropBlock;
import net.minecraft.advancements.critereon.StatePropertiesPredicate;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup;
import net.minecraft.data.loot.BlockLootSubProvider;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.storage.loot.LootPool;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.entries.LootItem;
import net.minecraft.world.level.storage.loot.functions.SetItemCountFunction;
import net.minecraft.world.level.storage.loot.predicates.LootItemBlockStatePropertyCondition;
import net.minecraft.world.level.storage.loot.providers.number.ConstantValue;
import net.minecraft.world.level.storage.loot.providers.number.UniformGenerator;

import java.util.Set;

/** What each block drops. Every block in ModBlocks needs an entry, or datagen fails. */
final class ModBlockLoot extends BlockLootSubProvider {
    ModBlockLoot(HolderLookup.Provider registries) {
        super(Set.of(), FeatureFlags.REGISTRY.allFlags(), registries);
    }

    @Override
    protected void generate() {
        dropSelf(ModBlocks.SMITHING_ANVIL.get());
        dropSelf(ModBlocks.SMELTER.get());
        dropSelf(ModBlocks.CUTTING_BLOCK.get());
        dropSelf(ModBlocks.COOKING_POT.get());
        // The 3x2 board gives back one board, from its lower centre block: the others go with it.
        add(ModBlocks.COMMISSION_BOARD.get(), block -> LootTable.lootTable().withPool(applyExplosionCondition(block, LootPool.lootPool()
                .setRolls(ConstantValue.exactly(1))
                .add(LootItem.lootTableItem(block).when(LootItemBlockStatePropertyCondition.hasBlockStateProperties(block)
                        .setProperties(StatePropertiesPredicate.Builder.properties()
                                .hasProperty(CommissionBoardBlock.COLUMN, CommissionBoardBlock.Column.CENTER)
                                .hasProperty(CommissionBoardBlock.HALF, DoubleBlockHalf.LOWER)))))));
        // The herb: always its cutting, and one or two leaves once ripe. Fortune does nothing. The wild plant gives one of each.
        LootPool.Builder cutting = LootPool.lootPool().add(LootItem.lootTableItem(ModItems.MOUNTAIN_THYME_CUTTING));
        add(ModBlocks.MOUNTAIN_THYME.get(), block -> applyExplosionDecay(block, LootTable.lootTable().withPool(cutting)
                .withPool(LootPool.lootPool().add(LootItem.lootTableItem(ModItems.MOUNTAIN_THYME_LEAVES)
                        .apply(SetItemCountFunction.setCount(UniformGenerator.between(1, 2))))
                        .when(LootItemBlockStatePropertyCondition.hasBlockStateProperties(block).setProperties(
                                StatePropertiesPredicate.Builder.properties().hasProperty(HerbCropBlock.AGE, HerbCropBlock.MAX_AGE))))));
        add(ModBlocks.WILD_MOUNTAIN_THYME.get(), block -> applyExplosionDecay(block, LootTable.lootTable().withPool(cutting)
                .withPool(LootPool.lootPool().add(LootItem.lootTableItem(ModItems.MOUNTAIN_THYME_LEAVES)))));
        dropOther(ModBlocks.MOUNTAIN_THYME_CAULDRON.get(), Items.CAULDRON);
        // Like iron ore: the raw material (more with Fortune), the ore itself with Silk Touch.
        add(ModBlocks.WOLFRAM_ORE.get(), block -> createOreDrop(block, ModItems.RAW_WOLFRAM.get()));
        add(ModBlocks.DEEPSLATE_WOLFRAM_ORE.get(), block -> createOreDrop(block, ModItems.RAW_WOLFRAM.get()));
        add(ModBlocks.AZURITE_ORE.get(), block -> createOreDrop(block, ModItems.RAW_AZURITE.get()));
        add(ModBlocks.DEEPSLATE_AZURITE_ORE.get(), block -> createOreDrop(block, ModItems.RAW_AZURITE.get()));
        add(ModBlocks.MITHRIL_ORE.get(), block -> createOreDrop(block, ModItems.RAW_MITHRIL.get()));
        add(ModBlocks.DEEPSLATE_MITHRIL_ORE.get(), block -> createOreDrop(block, ModItems.RAW_MITHRIL.get()));
    }

    @Override
    protected Iterable<Block> getKnownBlocks() {
        return ModBlocks.BLOCKS.getEntries().stream().map(Holder::value).map(Block.class::cast)::iterator;
    }
}
