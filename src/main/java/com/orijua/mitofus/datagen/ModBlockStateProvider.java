package com.orijua.mitofus.datagen;

import com.orijua.mitofus.Mitofus;
import com.orijua.mitofus.core.registry.ModBlocks;
import com.orijua.mitofus.feature.sancho.GoldenTableBlock;
import com.orijua.mitofus.feature.smelting.SmelterBlock;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.data.PackOutput;
import net.minecraft.world.level.block.Block;
import net.neoforged.neoforge.client.model.generators.BlockModelBuilder;
import net.neoforged.neoforge.client.model.generators.BlockStateProvider;
import net.neoforged.neoforge.client.model.generators.ConfiguredModel;
import net.neoforged.neoforge.client.model.generators.ModelFile;
import net.neoforged.neoforge.common.data.ExistingFileHelper;

/** Blockstates, block models and their item models. */
final class ModBlockStateProvider extends BlockStateProvider {
    ModBlockStateProvider(PackOutput output, ExistingFileHelper files) {
        super(output, Mitofus.MODID, files);
    }

    @Override
    protected void registerStatesAndModels() {
        // Ores: a full cube with textures/block/<id>.png on all sides, and the same model for the item.
        cubeAllWithItem(ModBlocks.MITHRIL_ORE.get());
        cubeAllWithItem(ModBlocks.DEEPSLATE_MITHRIL_ORE.get());
        cubeAllWithItem(ModBlocks.WOLFRAM_ORE.get());
        cubeAllWithItem(ModBlocks.DEEPSLATE_WOLFRAM_ORE.get());
        cubeAllWithItem(ModBlocks.AZURITE_ORE.get());
        cubeAllWithItem(ModBlocks.DEEPSLATE_AZURITE_ORE.get());

        // The smithing anvil uses vanilla's anvil shape with its own body and top textures.
        ModelFile anvil = models().withExistingParent("smithing_anvil", mcLoc("block/template_anvil"))
                .texture("particle", modLoc("block/smithing_anvil")).texture("body", modLoc("block/smithing_anvil"))
                .texture("top", modLoc("block/smithing_anvil_top"));
        simpleBlockWithItem(ModBlocks.SMITHING_ANVIL.get(), anvil);

        // The smelter: an orientable block, its front lit while the fuel burns.
        ModelFile smelter = models().orientable("smelter", modLoc("block/smelter_side"), modLoc("block/smelter_front"),
                modLoc("block/smelter_top"));
        ModelFile smelterLit = models().orientable("smelter_on", modLoc("block/smelter_side"), modLoc("block/smelter_front_on"),
                modLoc("block/smelter_top"));
        horizontalBlock(ModBlocks.SMELTER.get(), state -> state.getValue(SmelterBlock.LIT) ? smelterLit : smelter);
        simpleBlockItem(ModBlocks.SMELTER.get(), smelter);

        // The golden table: a gold table, with Sancho's book (vanilla's enchanted book) lying on it until taken.
        ModelFile table = goldenTable("golden_table", false);
        ModelFile tableWithBook = goldenTable("golden_table_book", true);
        getVariantBuilder(ModBlocks.GOLDEN_TABLE.get()).forAllStates(state -> ConfiguredModel.builder()
                .modelFile(state.getValue(GoldenTableBlock.BOOK) ? tableWithBook : table).build());
        simpleBlockItem(ModBlocks.GOLDEN_TABLE.get(), tableWithBook);

        // The commission board: spruce posts, the board with its notices (its own texture) facing north, a slate roof.
        ModelFile board = commissionBoard();
        horizontalBlock(ModBlocks.COMMISSION_BOARD.get(), board);
        simpleBlockItem(ModBlocks.COMMISSION_BOARD.get(), board);
    }

    private ModelFile commissionBoard() {
        BlockModelBuilder model = models().getBuilder("commission_board").renderType("cutout")
                .texture("board", modLoc("block/commission_board")).texture("post", mcLoc("block/spruce_log"))
                .texture("back", mcLoc("block/spruce_planks")).texture("roof", mcLoc("block/deepslate_tiles"))
                .texture("particle", mcLoc("block/spruce_planks"));
        for (int x : new int[]{0, 13}) {
            model.element().from(x, 0, 6).to(x + 3, 24, 10).allFaces((side, face) -> face.texture("#post")).end();
        }
        // The board: its front shows the 14x12 notice area of the texture, the rest is plain planks.
        model.element().from(1, 8, 7).to(15, 20, 9)
                .face(Direction.NORTH).uvs(1, 2, 15, 14).texture("#board").end()
                .face(Direction.SOUTH).texture("#back").end()
                .face(Direction.UP).texture("#back").end()
                .face(Direction.DOWN).texture("#back").end()
                .face(Direction.EAST).texture("#back").end()
                .face(Direction.WEST).texture("#back").end()
                .end();
        model.element().from(-1, 24, 5).to(17, 26, 11).allFaces((side, face) -> face.texture("#roof")).end();
        return model;
    }

    private ModelFile goldenTable(String name, boolean book) {
        BlockModelBuilder model = models().getBuilder(name).renderType("cutout")
                .texture("gold", modLoc("block/golden_table")).texture("particle", modLoc("block/golden_table"));
        model.element().from(0, 12, 0).to(16, 14, 16).allFaces((side, face) -> face.texture("#gold")).end();
        for (int[] leg : new int[][]{{1, 1}, {13, 1}, {1, 13}, {13, 13}}) {
            model.element().from(leg[0], 0, leg[1]).to(leg[0] + 2, 12, leg[1] + 2).allFaces((side, face) -> face.texture("#gold")).end();
        }
        if (book) {
            model.texture("book", mcLoc("item/enchanted_book"));
            model.element().from(2, 14, 2).to(14, 14.25f, 14).face(Direction.UP).texture("#book").end().end();
        }
        return model;
    }

    private void cubeAllWithItem(Block block) {
        simpleBlockWithItem(block, cubeAll(block));
    }
}
