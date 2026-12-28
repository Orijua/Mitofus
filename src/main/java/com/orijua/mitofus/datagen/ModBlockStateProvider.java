package com.orijua.mitofus.datagen;

import com.orijua.mitofus.Mitofus;
import com.orijua.mitofus.core.registry.ModBlocks;
import com.orijua.mitofus.feature.board.BoardGeometry;
import com.orijua.mitofus.feature.board.CommissionBoardBlock;
import com.orijua.mitofus.feature.alchemy.InfusionCauldronBlock;
import com.orijua.mitofus.feature.farming.HerbCropBlock;
import com.orijua.mitofus.feature.sancho.GoldenTableBlock;
import com.orijua.mitofus.feature.smelting.SmelterBlock;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.data.PackOutput;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.neoforged.neoforge.client.model.generators.BlockModelBuilder;
import net.neoforged.neoforge.client.model.generators.BlockStateProvider;
import net.neoforged.neoforge.client.model.generators.ConfiguredModel;
import net.neoforged.neoforge.client.model.generators.ModelFile;
import net.neoforged.neoforge.common.data.ExistingFileHelper;

import java.util.HashMap;
import java.util.Map;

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

        // The Cuélebre's heap looks like vanilla's gold.
        simpleBlockWithItem(ModBlocks.CUELEBRE_GOLD.get(), models().cubeAll("cuelebre_gold", mcLoc("block/raw_gold_block")));

        // The light of a portal is drawn by its renderer; the model only gives its particles.
        simpleBlock(ModBlocks.PORTAL.get(), models().getBuilder("portal").texture("particle", modLoc("block/portal_light")));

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

        // The cutting block: a low, wide stump, with the marks of the axe on top. The log on it is drawn by its renderer.
        ModelFile cuttingBlock = models().withExistingParent("cutting_block", mcLoc("block/block"))
                .texture("side", modLoc("block/cutting_block_side")).texture("top", modLoc("block/cutting_block_top"))
                .texture("bottom", mcLoc("block/oak_log_top")).texture("particle", modLoc("block/cutting_block_side"))
                .element().from(1, 0, 1).to(15, 8, 15).allFaces((side, face) -> {
                    face.texture(side == Direction.UP ? "#top" : side == Direction.DOWN ? "#bottom" : "#side");
                    if (side == Direction.DOWN) {
                        face.cullface(Direction.DOWN);
                    }
                }).end();
        simpleBlockWithItem(ModBlocks.CUTTING_BLOCK.get(), cuttingBlock);

        // The cooking pot: a stone hearth with embers on its four sides, and the clay pot on it with the broth on top.
        ModelFile cookingPot = models().withExistingParent("cooking_pot", mcLoc("block/block"))
                .texture("hearth", modLoc("block/cooking_pot_hearth")).texture("stone", modLoc("block/cooking_pot_hearth_top"))
                .texture("side", modLoc("block/cooking_pot_side")).texture("top", modLoc("block/cooking_pot_top"))
                .texture("particle", modLoc("block/cooking_pot_hearth_top"))
                .element().from(1, 0, 1).to(15, 6, 15).allFaces((side, face) -> {
                    face.texture(side.getAxis().isVertical() ? "#stone" : "#hearth");
                    if (side == Direction.DOWN) {
                        face.cullface(Direction.DOWN);
                    }
                }).end()
                .element().from(3, 6, 3).to(13, 14, 13).allFaces((side, face) -> face.texture(side.getAxis().isVertical() ? "#top" : "#side")).end();
        simpleBlockWithItem(ModBlocks.COOKING_POT.get(), cookingPot);

        // The herb: the four stages of the crop, and the wild plant. Both are planted by hand or placed by command, with no block item.
        getVariantBuilder(ModBlocks.MOUNTAIN_THYME.get()).forAllStates(state -> {
            String stage = "mountain_thyme_stage" + state.getValue(HerbCropBlock.AGE);
            return ConfiguredModel.builder().modelFile(models().crop(stage, modLoc("block/" + stage)).renderType("cutout")).build();
        });
        simpleBlock(ModBlocks.WILD_MOUNTAIN_THYME.get(),
                models().cross("wild_mountain_thyme", modLoc("block/wild_mountain_thyme")).renderType("cutout"));

        // The infusion: the game's cauldron with its water, which the client tints by stage (see MitofusClient).
        getVariantBuilder(ModBlocks.MOUNTAIN_THYME_CAULDRON.get()).forAllStatesExcept(state -> ConfiguredModel.builder().modelFile(
                models().getExistingFile(mcLoc("block/water_cauldron_" + (state.getValue(InfusionCauldronBlock.LEVEL) == 3
                        ? "full" : "level" + state.getValue(InfusionCauldronBlock.LEVEL))))).build(), InfusionCauldronBlock.CREDITED, InfusionCauldronBlock.STAGE);

        // The golden table: a gold table, with Sancho's book (vanilla's enchanted book) lying on it until taken.
        ModelFile table = goldenTable("golden_table", false);
        ModelFile tableWithBook = goldenTable("golden_table_book", true);
        getVariantBuilder(ModBlocks.GOLDEN_TABLE.get()).forAllStates(state -> ConfiguredModel.builder()
                .modelFile(state.getValue(GoldenTableBlock.BOOK) ? tableWithBook : table).build());
        simpleBlockItem(ModBlocks.GOLDEN_TABLE.get(), tableWithBook);

        // The 3x2 commission board: six blocks, each with its share of the board, for each number of notices shown.
        Map<String, ModelFile> board = new HashMap<>();
        for (CommissionBoardBlock.Column column : CommissionBoardBlock.Column.values()) {
            for (DoubleBlockHalf half : DoubleBlockHalf.values()) {
                for (int notices : CommissionBoardBlock.NOTICES.getPossibleValues()) {
                    board.put(column.getSerializedName() + half.getSerializedName() + notices, commissionBoard(column, half, notices));
                }
            }
        }
        getVariantBuilder(ModBlocks.COMMISSION_BOARD.get()).forAllStates(state -> ConfiguredModel.builder()
                .modelFile(board.get(state.getValue(CommissionBoardBlock.COLUMN).getSerializedName()
                        + state.getValue(CommissionBoardBlock.HALF).getSerializedName() + state.getValue(CommissionBoardBlock.NOTICES)))
                .rotationY(((int) state.getValue(CommissionBoardBlock.FACING).toYRot() + 180) % 360)
                .build());
        itemModels().withExistingParent("commission_board", mcLoc("item/generated")).texture("layer0", modLoc("item/commission_board"));
    }

    /**
     * One block of the 3x2 board, facing north: its share of the roof, posts, panel and bar ({@link BoardGeometry}), their
     * fronts cut from the 48x32 front texture for {@code notices}, the other faces in slate, spruce log and spruce planks.
     */
    private ModelFile commissionBoard(CommissionBoardBlock.Column column, DoubleBlockHalf half, int notices) {
        BlockModelBuilder model = models().getBuilder("commission_board_" + column.getSerializedName() + "_" + half.getSerializedName()
                        + "_" + notices).renderType("cutout")
                .texture("front", modLoc("block/commission_board_" + notices)).texture("post", mcLoc("block/spruce_log"))
                .texture("wood", mcLoc("block/spruce_planks")).texture("roof", mcLoc("block/deepslate_tiles"))
                .texture("particle", mcLoc("block/spruce_planks"));
        for (BoardGeometry.Element e : BoardGeometry.elements(column, half == DoubleBlockHalf.UPPER)) {
            String side = switch (e.material()) {
                case ROOF -> "#roof";
                case POST -> "#post";
                case WOOD -> "#wood";
            };
            model.element().from(e.x1(), e.y1(), e.z1()).to(e.x2(), e.y2(), e.z2())
                    .allFaces((face, builder) -> {
                        if (face == Direction.NORTH) {
                            builder.uvs(e.u1(), e.v1(), e.u2(), e.v2()).texture("#front");
                        } else {
                            builder.texture(side);
                        }
                    }).end();
        }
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
