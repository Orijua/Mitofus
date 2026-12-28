package com.orijua.mitofus.datagen;

import com.orijua.mitofus.Mitofus;
import com.orijua.mitofus.core.config.MaterialRank;
import com.orijua.mitofus.core.registry.ModItems;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.data.PackOutput;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemDisplayContext;
import net.neoforged.neoforge.client.model.generators.ItemModelProvider;
import net.neoforged.neoforge.client.model.generators.ItemModelBuilder;
import net.neoforged.neoforge.client.model.generators.ModelFile;
import net.neoforged.neoforge.client.model.generators.loaders.ItemLayerModelBuilder;
import net.neoforged.neoforge.client.model.generators.loaders.SeparateTransformsModelBuilder;
import net.neoforged.neoforge.common.data.ExistingFileHelper;
import net.neoforged.neoforge.registries.DeferredItem;

import java.util.Map;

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
        basicItem(ModItems.SPOTTED_TROUT.get());
        basicItem(ModItems.COOKED_SPOTTED_TROUT.get());
        basicItem(ModItems.MOUNTAIN_THYME_CUTTING.get());
        basicItem(ModItems.MOUNTAIN_THYME_LEAVES.get());
        basicItem(ModItems.MOUNTAIN_THYME_INFUSION.get());
        basicItem(ModItems.BITTER_MOUNTAIN_THYME_INFUSION.get());
        basicItem(ModItems.FISH_AND_VEGETABLE_STEW.get());
        ranked(ModItems.RANKED_FISH_AND_VEGETABLE_STEWS, modLoc("item/fish_and_vegetable_stew"));
        ranked(ModItems.RANKED_PLANKS, modLoc("item/ranked_plank"));
        ranked(ModItems.RANKED_POTATOES, mcLoc("item/potato"));
        ranked(ModItems.RANKED_BAKED_POTATOES, mcLoc("item/baked_potato"));
        basicItem(ModItems.ATTUNED_HELMET.get());
        basicItem(ModItems.ENDER_LENS.get());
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
        basicItem(ModItems.GOLDEN_ORB.get());
        basicItem(ModItems.GUADALETE_BLUEPRINT.get());
        basicItem(ModItems.UNAPPRAISED_BOOK.get());
        basicItem(ModItems.APPRAISER_EYE.get());
        basicItem(ModItems.CUELEBRE_STONE.get());
        basicItem(ModItems.APPRENTICE_CONTRACT.get());
        basicItem(ModItems.TRANSFER_CONTRACT.get());
        basicItem(ModItems.WORKSHOP_LEDGER.get());
        basicItem(ModItems.FIELD_BOOK.get());
        basicItem(ModItems.RESPEC_SCROLL.get());
        basicItem(ModItems.TALENT_SCROLL.get());
        basicItem(ModItems.EXPLORER_WRISTBAND.get());

        // Batch 7 and 8 (#237): named weapons with a 3D model in hand, the crossbow's draw states and the armor icons.
        hammer3d(ModItems.DRY_AMBER_SWORD.get());
        hammer3d(ModItems.BLACK_HEATHER_STEEL.get());
        agingSword3d(ModItems.RIVERBANK_FALCATA.get());
        hammer3d(ModItems.SHEPHERDS_CUDGEL.get());
        wornHammer3d(ModItems.SHEPHERDS_CUDGEL.get());
        crossbow(ModItems.WATCHTOWER_CROSSBOW.get());
        basicItem(ModItems.FRONTIER_MAIL_HELMET.get());
        basicItem(ModItems.FRONTIER_MAIL_CHESTPLATE.get());
        basicItem(ModItems.FRONTIER_MAIL_LEGGINGS.get());
        basicItem(ModItems.FRONTIER_MAIL_BOOTS.get());
        hammer3d(ModItems.TAIFA_SWORD.get());
        hammer3d(ModItems.PILGRIMS_BLADE.get());
        hammer3d(ModItems.MESNADERO_GREATSWORD.get());
        hammer3d(ModItems.BELL_MACE.get());
        hammer3d(ModItems.HERMITAGE_MORNING_STAR.get());
        hammer3d(ModItems.JET_WAND.get());
        hammer3d(ModItems.ALMOND_STAFF.get());
        variantHammer3d(ModItems.ALMOND_STAFF.get(), "bloom", "casting");
        flaskStaff3d(ModItems.ALCHEMISTS_STAFF.get());
        bow(ModItems.GREEN_WICKER_BOW.get());
        bow(ModItems.FALCONERS_BOW.get());
        basicItem(ModItems.FRONTIER_CASTLE_BANNER_PATTERN.get());
        basicItem(ModItems.FRONTIER_TOWER_BANNER_PATTERN.get());
        basicItem(ModItems.FRONTIER_MOON_BANNER_PATTERN.get());
        basicItem(ModItems.FRONTIER_WHEAT_BANNER_PATTERN.get());
        shield(ModItems.TAIFA_RODELA.get());
        shield(ModItems.LEATHER_ADARGA.get());
        shield(ModItems.TARASCA_SHELL.get());
        wornShield(ModItems.WALL_PAVISE.get());
        basicItem(ModItems.PILGRIMS_GAMBESON_HELMET.get());
        basicItem(ModItems.PILGRIMS_GAMBESON_CHESTPLATE.get());
        basicItem(ModItems.PILGRIMS_GAMBESON_LEGGINGS.get());
        basicItem(ModItems.PILGRIMS_GAMBESON_BOOTS.get());
        basicItem(ModItems.CLOTH_TUNIC.get());
        // The cord and the patch are gray, in the color of the bag (see MitofusClient).
        basicItem(ModItems.MATERIALS_BAG.get()).texture("layer1", Mitofus.id("item/materials_bag_dye"));
        agingIcon(ModItems.RIVERBANK_HARNESS_HELMET.get());
        agingIcon(ModItems.RIVERBANK_HARNESS_CHESTPLATE.get());
        agingIcon(ModItems.RIVERBANK_HARNESS_LEGGINGS.get());
        agingIcon(ModItems.RIVERBANK_HARNESS_BOOTS.get());

        basicItem(ModItems.BLACKSMITH_SPAWN_EGG.get());
        basicItem(ModItems.VILLAGE_CHIEF_SPAWN_EGG.get());
        basicItem(ModItems.COACHMAN_SPAWN_EGG.get());
        basicItem(ModItems.STOREKEEPER_SPAWN_EGG.get());
        basicItem(ModItems.BONE_LORD_SPAWN_EGG.get());
        basicItem(ModItems.GUESTIA_WANDERER_SPAWN_EGG.get());
        basicItem(ModItems.LOBISHOME_SPAWN_EGG.get());
        basicItem(ModItems.LAVANDEIRA_SPAWN_EGG.get());
        basicItem(ModItems.TARASCA_SPAWN_EGG.get());
        basicItem(ModItems.TRAINING_DUMMY.get());
        basicItem(ModItems.VELASCO_SPAWN_EGG.get());
    }

    /**
     * Flat 32x32 icon in the inventory and in frames, hand-made 3D model (models/item/<id>_3d.json) in hands and on
     * the ground. The loader takes the crumbs of a breaking item only from the outer model's {@code particle}.
     */
    private void hammer3d(Item item) {
        solid3d(item, "minecraft:item/handheld");
    }

    /** Same as {@link #hammer3d} for objects that are held, not swung: books, the orb. */
    private void held3d(Item item) {
        solid3d(item, "minecraft:item/generated");
    }

    private void solid3d(Item item, String flatParent) {
        solid3d(BuiltInRegistries.ITEM.getKey(item).getPath(), flatParent);
    }

    private void solid3d(String id, String flatParent) {
        ModelFile solid = new ModelFile.UncheckedModelFile(modLoc("item/" + id + "_3d"));
        ItemModelBuilder builder = getBuilder(id).parent(new ModelFile.UncheckedModelFile("minecraft:item/generated"))
                .texture("particle", modLoc("item/" + id));
        SeparateTransformsModelBuilder<ItemModelBuilder> loader = builder.customLoader(SeparateTransformsModelBuilder::begin);
        loader.base(nested().parent(solid));
        for (ItemDisplayContext context : new ItemDisplayContext[] {ItemDisplayContext.GUI, ItemDisplayContext.FIXED}) {
            loader.perspective(context, nested().parent(new ModelFile.UncheckedModelFile(flatParent))
                    .texture("layer0", modLoc("item/" + id)));
        }
    }

    /**
     * The one look of ranked materials: {@code texture} with layer 1 tinted by core.client.RankColors, the marks of the rank on the icon, and
     * everywhere else (hands, ground, frames) a glowing outline instead ({@code <texture>_aura}). The loader takes the
     * crumbs of eating it only from the outer model's {@code particle}.
     */
    private void ranked(Map<MaterialRank, ? extends DeferredItem<?>> items, ResourceLocation texture) {
        items.forEach((rank, item) -> ranked(item.getId().getPath(), texture, modLoc("item/rank_mark_" + rank.getSerializedName())));
    }

    private void ranked(String id, ResourceLocation texture, ResourceLocation mark) {
        ModelFile flat = new ModelFile.UncheckedModelFile("minecraft:item/generated");
        SeparateTransformsModelBuilder<ItemModelBuilder> loader = getBuilder(id).parent(flat).texture("particle", texture)
                .customLoader(SeparateTransformsModelBuilder::begin);
        loader.base(nested().parent(flat).texture("layer0", texture).texture("layer1", modLoc(texture.getPath() + "_aura"))
                .customLoader(ItemLayerModelBuilder::begin).emissive(15, 15, 1).end());
        loader.perspective(ItemDisplayContext.GUI, nested().parent(flat).texture("layer0", texture)
                .texture("layer1", mark));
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

    /** The stage names of aging pieces after the item id (stage 0 has none), as the art names its files. */
    private static final String[] AGING_STAGES = {"", "_weathered", "_oxidized"};

    /**
     * An aging sword: one icon-plus-3D model per stage (<id>, <id>_weathered, <id>_oxidized, each with its _3d model), picked
     * by the mitofus:aging property (the stage number, registered in MitofusClient).
     */
    private void agingSword3d(Item item) {
        String id = BuiltInRegistries.ITEM.getKey(item).getPath();
        ItemModelBuilder base = getBuilder(id).parent(new ModelFile.UncheckedModelFile("minecraft:item/handheld"))
                .texture("layer0", modLoc("item/" + id));
        for (int stage = 0; stage < AGING_STAGES.length; stage++) {
            String name = id + AGING_STAGES[stage];
            ModelFile model = stageSolid3d(name);
            base.override().predicate(modLoc("aging"), stage).model(model).end();
        }
    }

    /** {@link #solid3d} for a stage model named {@code <name>_stage} whose textures and 3D model are <name> and <name>_3d. */
    private ModelFile stageSolid3d(String name) {
        ModelFile solid = new ModelFile.UncheckedModelFile(modLoc("item/" + name + "_3d"));
        ItemModelBuilder builder = getBuilder(name + "_stage").parent(new ModelFile.UncheckedModelFile("minecraft:item/generated"))
                .texture("particle", modLoc("item/" + name));
        SeparateTransformsModelBuilder<ItemModelBuilder> loader = builder.customLoader(SeparateTransformsModelBuilder::begin);
        loader.base(nested().parent(solid));
        for (ItemDisplayContext context : new ItemDisplayContext[] {ItemDisplayContext.GUI, ItemDisplayContext.FIXED}) {
            loader.perspective(context, nested().parent(new ModelFile.UncheckedModelFile("minecraft:item/handheld"))
                    .texture("layer0", modLoc("item/" + name)));
        }
        return builder;
    }

    /** An aging armor icon: <material>[_weathered|_oxidized]_<piece> by the mitofus:aging property. */
    private void agingIcon(Item item) {
        String id = BuiltInRegistries.ITEM.getKey(item).getPath();
        int split = id.lastIndexOf('_');
        String material = id.substring(0, split);
        String piece = id.substring(split);
        ItemModelBuilder base = basicItem(item);
        for (int stage = 1; stage < AGING_STAGES.length; stage++) {
            String name = material + AGING_STAGES[stage] + piece;
            ModelFile model = withExistingParent(name, "minecraft:item/generated").texture("layer0", modLoc("item/" + name));
            base.override().predicate(modLoc("aging"), stage).model(model).end();
        }
    }

    /** A bow laid out like vanilla's: <id> and <id>_pulling_0..2, by the vanilla pulling and pull properties. */
    private void bow(Item item) {
        String id = BuiltInRegistries.ITEM.getKey(item).getPath();
        ItemModelBuilder base = withExistingParent(id, "minecraft:item/bow").texture("layer0", modLoc("item/" + id));
        String[] pulls = {"_pulling_0", "_pulling_1", "_pulling_2"};
        float[] at = {0f, 0.65f, 0.9f};
        for (int i = 0; i < pulls.length; i++) {
            ModelFile state = withExistingParent(id + pulls[i], "minecraft:item/bow").texture("layer0", modLoc("item/" + id + pulls[i]));
            base.override().predicate(mcLoc("pulling"), 1).predicate(mcLoc("pull"), at[i]).model(state).end();
        }
    }

    /**
     * A shield drawn by its own renderer (vanilla shield model, textures/entity/shield/<id>.png, see ShieldItemRenderer),
     * with vanilla's hand transforms; the icon is only its particle.
     */
    /**
     * The worn look of a 3D hammer-like weapon ({@code mitofus:worn} at 1): <id>_worn built like {@link #hammer3d}, from
     * item/<id>_worn.png and the authored item/<id>_worn_3d model.
     */
    private void wornHammer3d(Item item) {
        variantHammer3d(item, "worn", "worn");
    }

    /**
     * A second look of a 3D hammer-like weapon, shown while its {@code mitofus:<property>} is 1: <id>_<suffix> built like
     * {@link #hammer3d}, from item/<id>_<suffix>.png and the authored item/<id>_<suffix>_3d model (the Almond Staff's bloom).
     */
    private void variantHammer3d(Item item, String suffix, String property) {
        String id = BuiltInRegistries.ITEM.getKey(item).getPath();
        solid3d(id + "_" + suffix, "minecraft:item/handheld");
        getBuilder(id).override().predicate(modLoc(property), 1).model(new ModelFile.UncheckedModelFile(modLoc("item/" + id + "_" + suffix))).end();
    }

    /** The liquids of a flask staff after the item id, in the order of the {@code mitofus:flask} property (1, 2). */
    private static final String[] FLASK_LIQUIDS = {"_water", "_fire"};

    /**
     * A staff whose flask shows its liquid: <id> is the empty flask, <id>_water and <id>_fire the full ones, picked by
     * {@code mitofus:flask}. They share the authored <id>_3d model; only the texture item/<id>_<liquid>_3d.png changes.
     */
    private void flaskStaff3d(Item item) {
        String id = BuiltInRegistries.ITEM.getKey(item).getPath();
        hammer3d(item);
        for (int i = 0; i < FLASK_LIQUIDS.length; i++) {
            String name = id + FLASK_LIQUIDS[i];
            withExistingParent(name + "_3d", modLoc("item/" + id + "_3d")).texture("0", modLoc("item/" + name + "_3d"))
                    .texture("particle", modLoc("item/" + name));
            solid3d(name, "minecraft:item/handheld");
            getBuilder(id).override().predicate(modLoc("flask"), i + 1).model(new ModelFile.UncheckedModelFile(modLoc("item/" + name))).end();
        }
    }

    /** A named shield with a worn look: the worn models only change the particle; the renderer swaps the texture. */
    private void wornShield(Item item) {
        String id = BuiltInRegistries.ITEM.getKey(item).getPath();
        ModelFile blocking = withExistingParent(id + "_blocking", "minecraft:item/shield_blocking")
                .texture("particle", modLoc("item/" + id));
        ModelFile worn = withExistingParent(id + "_worn", "minecraft:item/shield").texture("particle", modLoc("item/" + id + "_worn"));
        ModelFile wornBlocking = withExistingParent(id + "_worn_blocking", "minecraft:item/shield_blocking")
                .texture("particle", modLoc("item/" + id + "_worn"));
        withExistingParent(id, "minecraft:item/shield").texture("particle", modLoc("item/" + id))
                .override().predicate(mcLoc("blocking"), 1).model(blocking).end()
                .override().predicate(modLoc("worn"), 1).model(worn).end()
                .override().predicate(modLoc("worn"), 1).predicate(mcLoc("blocking"), 1).model(wornBlocking).end();
    }

    private void shield(Item item) {
        String id = BuiltInRegistries.ITEM.getKey(item).getPath();
        ModelFile blocking = withExistingParent(id + "_blocking", "minecraft:item/shield_blocking")
                .texture("particle", modLoc("item/" + id));
        withExistingParent(id, "minecraft:item/shield").texture("particle", modLoc("item/" + id))
                .override().predicate(mcLoc("blocking"), 1).model(blocking).end();
    }
}
