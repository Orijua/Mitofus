package com.orijua.mitofus.core.registry;

import com.orijua.mitofus.Mitofus;
import com.orijua.mitofus.feature.alchemy.InfusionCauldronBlock;
import com.orijua.mitofus.feature.cooking.CookingPotBlock;
import com.orijua.mitofus.feature.farming.HerbCropBlock;
import com.orijua.mitofus.feature.farming.WildHerbBlock;
import com.orijua.mitofus.feature.sancho.GoldenTableBlock;
import com.orijua.mitofus.feature.smelting.SmelterBlock;
import com.orijua.mitofus.feature.smithing.SmithingAnvilBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModBlocks {
    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(Mitofus.MODID);

    public static final DeferredBlock<SmithingAnvilBlock> SMITHING_ANVIL = BLOCKS.registerBlock("smithing_anvil",
            SmithingAnvilBlock::new,
            BlockBehaviour.Properties.of()
                    .mapColor(MapColor.METAL)
                    .strength(5.0f, 1200.0f)
                    .requiresCorrectToolForDrops()
                    .sound(SoundType.ANVIL)
                    .noOcclusion());

    // The smelter: a furnace with a temperature for advanced metals (block entity: SmelterBlockEntity).
    public static final DeferredBlock<SmelterBlock> SMELTER = BLOCKS.registerBlock("smelter",
            SmelterBlock::new,
            BlockBehaviour.Properties.of()
                    .mapColor(MapColor.STONE)
                    .strength(3.5f)
                    .requiresCorrectToolForDrops()
                    .sound(SoundType.STONE)
                    .lightLevel(state -> state.getValue(SmelterBlock.LIT) ? 13 : 0));


    // Wolfram ore. Iron tier: around iron height, a bit rarer, plus
    // guaranteed veins in Covadonga's mine (worldgen/placed_feature/ore_wolfram.json + neoforge/biome_modifier).
    public static final DeferredBlock<Block> WOLFRAM_ORE = BLOCKS.registerSimpleBlock("wolfram_ore",
            BlockBehaviour.Properties.of().mapColor(MapColor.STONE).strength(3.0f, 3.0f).requiresCorrectToolForDrops());

    public static final DeferredBlock<Block> DEEPSLATE_WOLFRAM_ORE = BLOCKS.registerSimpleBlock("deepslate_wolfram_ore",
            BlockBehaviour.Properties.of().mapColor(MapColor.DEEPSLATE).strength(4.5f, 3.0f).requiresCorrectToolForDrops()
                    .sound(SoundType.DEEPSLATE));

    // Blue azurite ore: rare and deep
    // under forests (worldgen/placed_feature/ore_azurite.json + neoforge/biome_modifier). Needs a diamond pickaxe.
    public static final DeferredBlock<Block> AZURITE_ORE = BLOCKS.registerSimpleBlock("azurite_ore",
            BlockBehaviour.Properties.of().mapColor(MapColor.STONE).strength(5.0f, 6.0f).requiresCorrectToolForDrops());

    public static final DeferredBlock<Block> DEEPSLATE_AZURITE_ORE = BLOCKS.registerSimpleBlock("deepslate_azurite_ore",
            BlockBehaviour.Properties.of().mapColor(MapColor.DEEPSLATE).strength(6.5f, 6.0f).requiresCorrectToolForDrops()
                    .sound(SoundType.DEEPSLATE));

    // Mithril ore: generated in the Overworld (worldgen/placed_feature/ore_mithril.json + neoforge/biome_modifier).
    public static final DeferredBlock<Block> MITHRIL_ORE = BLOCKS.registerSimpleBlock("mithril_ore",
            BlockBehaviour.Properties.of().mapColor(MapColor.STONE).strength(3.0f, 3.0f).requiresCorrectToolForDrops());

    public static final DeferredBlock<Block> DEEPSLATE_MITHRIL_ORE = BLOCKS.registerSimpleBlock("deepslate_mithril_ore",
            BlockBehaviour.Properties.of().mapColor(MapColor.DEEPSLATE).strength(4.5f, 3.0f).requiresCorrectToolForDrops()
                    .sound(SoundType.DEEPSLATE));

    // The golden table at the back of the Altamira Cave, with Sancho's book on it. Unbreakable and
    // drops nothing; it glows while the book is still there.
    public static final DeferredBlock<GoldenTableBlock> GOLDEN_TABLE = BLOCKS.registerBlock("golden_table",
            GoldenTableBlock::new,
            BlockBehaviour.Properties.of()
                    .mapColor(MapColor.GOLD)
                    .strength(-1.0f, 3_600_000.0f)
                    .noLootTable()
                    .sound(SoundType.METAL)
                    .noOcclusion()
                    .lightLevel(state -> state.getValue(GoldenTableBlock.BOOK) ? 10 : 4));

    // The Cuélebre's heap: gold that nobody can take away, so robbing it stays the fight and never the reward.
    public static final DeferredBlock<Block> CUELEBRE_GOLD = BLOCKS.registerSimpleBlock("cuelebre_gold",
            BlockBehaviour.Properties.of()
                    .mapColor(MapColor.GOLD)
                    .strength(-1.0f, 3_600_000.0f)
                    .noLootTable()
                    .pushReaction(PushReaction.BLOCK)
                    .sound(SoundType.CHAIN));

    // Covadonga's public commission board, on the square; breakable like the village's other wood (a broken board sends its
    // commissions back to the chief, and placing one again restores them: feature.board.CommissionBoards).
    public static final DeferredBlock<com.orijua.mitofus.feature.board.CommissionBoardBlock> COMMISSION_BOARD = BLOCKS.registerBlock(
            "commission_board", com.orijua.mitofus.feature.board.CommissionBoardBlock::new,
            BlockBehaviour.Properties.of()
                    .mapColor(MapColor.WOOD)
                    .strength(2.0f, 3.0f)
                    .sound(SoundType.WOOD)
                    // A piston would move the village's board off its record.
                    .pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK)
                    .noOcclusion());

    // The woodcutter's cutting block: a log on it is cut into planks by hand (block entity: CuttingBlockEntity).
    public static final DeferredBlock<com.orijua.mitofus.feature.woodcutting.CuttingBlock> CUTTING_BLOCK = BLOCKS.registerBlock("cutting_block",
            com.orijua.mitofus.feature.woodcutting.CuttingBlock::new,
            BlockBehaviour.Properties.of()
                    .mapColor(MapColor.WOOD)
                    .strength(2.0f, 3.0f)
                    .sound(SoundType.WOOD)
                    .noOcclusion());

    // The cook's pot on its hearth: worked in its window (feature.cooking.CookingMenu), and it goes on alone with what is on the fire.
    public static final DeferredBlock<CookingPotBlock> COOKING_POT = BLOCKS.registerBlock("cooking_pot",
            CookingPotBlock::new,
            BlockBehaviour.Properties.of()
                    .mapColor(MapColor.STONE)
                    .lightLevel(state -> state.getValue(CookingPotBlock.LIT) ? 12 : 0)
                    .strength(2.0f, 3.0f)
                    .sound(SoundType.STONE)
                    .noOcclusion());

    // The first herb: the crop grown from a cutting, and the wild plant it comes from.
    public static final DeferredBlock<HerbCropBlock> MOUNTAIN_THYME = BLOCKS.registerBlock("mountain_thyme",
            HerbCropBlock::new,
            BlockBehaviour.Properties.of()
                    .mapColor(MapColor.PLANT)
                    .noCollission()
                    .randomTicks()
                    .instabreak()
                    .sound(SoundType.CROP)
                    .pushReaction(PushReaction.DESTROY));
    public static final DeferredBlock<WildHerbBlock> WILD_MOUNTAIN_THYME = BLOCKS.registerBlock("wild_mountain_thyme",
            WildHerbBlock::new,
            BlockBehaviour.Properties.of()
                    .mapColor(MapColor.PLANT)
                    .noCollission()
                    .instabreak()
                    .sound(SoundType.GRASS)
                    .pushReaction(PushReaction.DESTROY));

    /** The game's cauldron while a thyme leaf infuses in its water. It has no item: it is made by using the leaf and breaks as a cauldron. */
    public static final DeferredBlock<InfusionCauldronBlock> MOUNTAIN_THYME_CAULDRON = BLOCKS.register("mountain_thyme_cauldron",
            () -> new InfusionCauldronBlock(BlockBehaviour.Properties.ofFullCopy(Blocks.CAULDRON)));

    /** The light inside a portal to Mitofus (feature/portal). It has no item: a blaze rod on a closed arch makes it. */
    public static final DeferredBlock<com.orijua.mitofus.feature.portal.PortalBlock> PORTAL = BLOCKS.registerBlock("portal",
            com.orijua.mitofus.feature.portal.PortalBlock::new,
            BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_RED)
                    .noCollission()
                    .strength(-1.0f)
                    .noLootTable()
                    .sound(SoundType.GLASS)
                    .lightLevel(state -> 13)
                    .pushReaction(PushReaction.BLOCK));

    private ModBlocks() {
    }
}
