package com.orijua.mitofus.datagen;

import com.orijua.mitofus.Mitofus;
import com.orijua.mitofus.core.registry.ModItems;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.data.PackOutput;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemDisplayContext;
import net.neoforged.neoforge.client.model.generators.ItemModelProvider;
import net.neoforged.neoforge.client.model.generators.ItemModelBuilder;
import net.neoforged.neoforge.client.model.generators.ModelFile;
import net.neoforged.neoforge.client.model.generators.loaders.SeparateTransformsModelBuilder;
import net.neoforged.neoforge.common.data.ExistingFileHelper;

/** Item models for plain items (block items come from ModBlockStateProvider). */
final class ModItemModelProvider extends ItemModelProvider {
    ModItemModelProvider(PackOutput output, ExistingFileHelper files) {
        super(output, Mitofus.MODID, files);
    }

    @Override
    protected void registerModels() {
        // Own textures: textures/item/<id>.png.
        basicItem(ModItems.RAW_MITHRIL.get());
        basicItem(ModItems.MITHRIL_INGOT.get());
        handheldItem(ModItems.WOLFRAM_SWORD.get());
        handheldItem(ModItems.DURANDARTE.get());
        handheldItem(ModItems.GUADALETE_SWORD.get()); // the user's 32x32 PNG
        // Batch 1 (draft textures from the art sources, to be repainted by hand): plain item/generated or handheld.
        basicItem(ModItems.RAW_WOLFRAM.get());
        basicItem(ModItems.WOLFRAM_INGOT.get());
        basicItem(ModItems.AZURITE_INGOT.get());
        basicItem(ModItems.RAW_AZURITE.get());
        basicItem(ModItems.HELMET.get());
        hammer3d(ModItems.IRON_SMITHING_HAMMER.get());
        hammer3d(ModItems.WOLFRAM_SMITHING_HAMMER.get());
        hammer3d(ModItems.MITHRIL_SMITHING_HAMMER.get());
        handheldItem(ModItems.COMMANDERS_SWORD.get());
        handheldItem(ModItems.RULERS_SWORD.get());
        basicItem(ModItems.ENHANCEMENT_STONE.get());
        basicItem(ModItems.ARMOR_ENHANCEMENT_STONE.get());
        basicItem(ModItems.BLESSED_WEAPON_ENHANCEMENT_STONE.get());
        basicItem(ModItems.BLESSED_ARMOR_ENHANCEMENT_STONE.get());
        basicItem(ModItems.BLESSED_ENHANCEMENT_SCROLL.get());
        basicItem(ModItems.ANCIENT_WEAPON_ENHANCEMENT_SCROLL.get());
        basicItem(ModItems.ANCIENT_ARMOR_ENHANCEMENT_SCROLL.get());

        // Batch 3: own 32x32 coins and drawn spawn eggs (the eggs are not tinted, see ModItems).
        basicItem(ModItems.DIAMOND_COIN.get());
        basicItem(ModItems.GOLD_COIN.get());
        basicItem(ModItems.IRON_COIN.get());
        basicItem(ModItems.COPPER_COIN.get());

        // Batch 2: own 32x32 textures. Held objects have a 3D model in hands and on the ground.
        held3d(ModItems.SKILL_BOOK.get());
        held3d(ModItems.ORBE_AURIFERO.get());
        basicItem(ModItems.GUADALETE_BLUEPRINT.get());
        basicItem(ModItems.UNAPPRAISED_BOOK.get());
        basicItem(ModItems.APPRAISER_EYE.get());
        basicItem(ModItems.APPRENTICE_CONTRACT.get());
        basicItem(ModItems.TRANSFER_CONTRACT.get());
        basicItem(ModItems.WORKSHOP_LEDGER.get());
        basicItem(ModItems.RESPEC_SCROLL.get());
        basicItem(ModItems.TALENT_SCROLL.get());

        // Batch 7 and 8 (#237): named weapons with a 3D model in hand, the crossbow's draw states and the armor icons.
        hammer3d(ModItems.DRY_AMBER_SWORD.get());
        hammer3d(ModItems.BLACK_HEATHER_STEEL.get());
        hammer3d(ModItems.RIVERBANK_FALCATA.get());
        hammer3d(ModItems.SHEPHERDS_CUDGEL.get());
        crossbow(ModItems.WATCHTOWER_CROSSBOW.get());
        basicItem(ModItems.FRONTIER_MAIL_HELMET.get());
        basicItem(ModItems.FRONTIER_MAIL_CHESTPLATE.get());
        basicItem(ModItems.FRONTIER_MAIL_LEGGINGS.get());
        basicItem(ModItems.FRONTIER_MAIL_BOOTS.get());

        basicItem(ModItems.BLACKSMITH_SPAWN_EGG.get());
        basicItem(ModItems.VILLAGE_CHIEF_SPAWN_EGG.get());
        basicItem(ModItems.COACHMAN_SPAWN_EGG.get());
        basicItem(ModItems.STOREKEEPER_SPAWN_EGG.get());
        basicItem(ModItems.BONE_LORD_SPAWN_EGG.get());
        basicItem(ModItems.VELASCO_SPAWN_EGG.get());
    }

    /**
     * Flat 32x32 icon in the inventory and in frames, hand-made 3D model (models/item/<id>_3d.json) in hands and on
     * the ground.
     */
    private void hammer3d(Item item) {
        solid3d(item, "minecraft:item/handheld");
    }

    /** Same as {@link #hammer3d} for objects that are held, not swung: books, the orb. */
    private void held3d(Item item) {
        solid3d(item, "minecraft:item/generated");
    }

    private void solid3d(Item item, String flatParent) {
        String id = BuiltInRegistries.ITEM.getKey(item).getPath();
        ModelFile solid = new ModelFile.UncheckedModelFile(modLoc("item/" + id + "_3d"));
        ItemModelBuilder builder = getBuilder(id).parent(new ModelFile.UncheckedModelFile("minecraft:item/generated"));
        SeparateTransformsModelBuilder<ItemModelBuilder> loader = builder.customLoader(SeparateTransformsModelBuilder::begin);
        loader.base(nested().parent(solid));
        for (ItemDisplayContext context : new ItemDisplayContext[] {ItemDisplayContext.GUI, ItemDisplayContext.FIXED}) {
            loader.perspective(context, nested().parent(new ModelFile.UncheckedModelFile(flatParent))
                    .texture("layer0", modLoc("item/" + id)));
        }
    }

    /**
     * A crossbow laid out like vanilla's: <id>_standby, <id>_pulling_0..2, <id>_arrow and <id>_firework textures, picked
     * by the vanilla pulling, pull, charged and firework properties (registered for the item in MitofusClient).
     */
    private void crossbow(Item item) {
        String id = BuiltInRegistries.ITEM.getKey(item).getPath();
        ItemModelBuilder base = withExistingParent(id, "minecraft:item/crossbow").texture("layer0", modLoc("item/" + id + "_standby"));
        String[] pulls = {"_pulling_0", "_pulling_1", "_pulling_2"};
        float[] at = {0f, 0.58f, 1.0f};
        for (int i = 0; i < pulls.length; i++) {
            ModelFile state = withExistingParent(id + pulls[i], "minecraft:item/crossbow").texture("layer0", modLoc("item/" + id + pulls[i]));
            base.override().predicate(mcLoc("pulling"), 1).predicate(mcLoc("pull"), at[i]).model(state).end();
        }
        ModelFile arrow = withExistingParent(id + "_arrow", "minecraft:item/crossbow").texture("layer0", modLoc("item/" + id + "_arrow"));
        ModelFile firework = withExistingParent(id + "_firework", "minecraft:item/crossbow").texture("layer0", modLoc("item/" + id + "_firework"));
        base.override().predicate(mcLoc("charged"), 1).model(arrow).end();
        base.override().predicate(mcLoc("charged"), 1).predicate(mcLoc("firework"), 1).model(firework).end();
    }
}
