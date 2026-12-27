package com.orijua.mitofus.datagen;

import com.orijua.mitofus.Mitofus;
import com.orijua.mitofus.core.registry.ModItems;
import com.orijua.mitofus.feature.equipment.LootEvents;
import com.orijua.mitofus.feature.npc.ApprenticeMaterials;
import com.orijua.mitofus.feature.smithing.SmithingHammers;
import com.orijua.mitofus.feature.weapon.NamedShieldDecorationRecipe;
import com.orijua.mitofus.feature.vfx.HitWeight;
import net.minecraft.core.HolderLookup;
import net.minecraft.data.PackOutput;
import net.minecraft.data.tags.ItemTagsProvider;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.common.data.ExistingFileHelper;

import java.util.concurrent.CompletableFuture;

final class ModItemTagsProvider extends ItemTagsProvider {
    /** Items that can roll weapon options (item_option "applies_to"). */
    static final TagKey<Item> WEAPONS = ItemTags.create(Mitofus.id("weapons"));
    /** Items that can roll armor options. */
    static final TagKey<Item> ARMOR = ItemTags.create(Mitofus.id("armor"));
    /** What Smith takes for his iron quest (deliver goal "#mitofus:smith_iron"): raw iron or the ores. */
    static final TagKey<Item> SMITH_IRON = ItemTags.create(Mitofus.id("smith_iron"));

    /** What the materials bag takes: what the professions gather, make and use, never equipment. */
    static final TagKey<Item> BAG_MATERIALS = ItemTags.create(Mitofus.id("bag_materials"));

    /** The dishes of the cooking pot, of every rank ({@code job_xp/cook.json}). */
    static final TagKey<Item> COOK_MEALS = ItemTags.create(Mitofus.id("cook_meals"));

    ModItemTagsProvider(PackOutput output, CompletableFuture<HolderLookup.Provider> lookup,
                        CompletableFuture<TagLookup<Block>> blockTags, ExistingFileHelper files) {
        super(output, lookup, blockTags, Mitofus.MODID, files);
    }

    @Override
    protected void addTags(HolderLookup.Provider provider) {
        tag(WEAPONS).addTag(ItemTags.SWORDS).addTag(ItemTags.AXES)
                .add(ModItems.BELL_MACE.get(), ModItems.HERMITAGE_MORNING_STAR.get(), ModItems.JET_WAND.get(), ModItems.ALMOND_STAFF.get(), ModItems.ALCHEMISTS_STAFF.get());
        // How heavy each melee weapon looks when it hits; a weapon in two tags uses the heavier one.
        tag(HitWeight.LIGHT.tag()).add(ModItems.JET_WAND.get(), ModItems.ALMOND_STAFF.get(), ModItems.ALCHEMISTS_STAFF.get());
        tag(HitWeight.MEDIUM.tag()).addTag(ItemTags.SWORDS).add(Items.TRIDENT);
        tag(HitWeight.HEAVY.tag()).addTag(ItemTags.AXES).add(Items.MACE, ModItems.BELL_MACE.get(), ModItems.HERMITAGE_MORNING_STAR.get(),
                ModItems.SHEPHERDS_CUDGEL.get(), ModItems.MESNADERO_GREATSWORD.get());
        tag(ARMOR).addTag(ItemTags.HEAD_ARMOR).addTag(ItemTags.CHEST_ARMOR).addTag(ItemTags.LEG_ARMOR).addTag(ItemTags.FOOT_ARMOR);

        // What elites can drop: vanilla swords, axes and armor from wood and leather to netherite, never the mod's unique weapons.
        // The material (and so how likely each piece is) comes from the item id, see EliteDropRules.
        tag(LootEvents.ELITE_DROPS).add(Items.WOODEN_SWORD, Items.WOODEN_AXE,
                Items.LEATHER_HELMET, Items.LEATHER_CHESTPLATE, Items.LEATHER_LEGGINGS, Items.LEATHER_BOOTS,
                Items.STONE_SWORD, Items.STONE_AXE,
                Items.CHAINMAIL_HELMET, Items.CHAINMAIL_CHESTPLATE, Items.CHAINMAIL_LEGGINGS, Items.CHAINMAIL_BOOTS,
                Items.IRON_SWORD, Items.IRON_AXE,
                Items.IRON_HELMET, Items.IRON_CHESTPLATE, Items.IRON_LEGGINGS, Items.IRON_BOOTS,
                Items.GOLDEN_SWORD, Items.GOLDEN_AXE,
                Items.GOLDEN_HELMET, Items.GOLDEN_CHESTPLATE, Items.GOLDEN_LEGGINGS, Items.GOLDEN_BOOTS,
                Items.DIAMOND_SWORD, Items.DIAMOND_AXE,
                Items.DIAMOND_HELMET, Items.DIAMOND_CHESTPLATE, Items.DIAMOND_LEGGINGS, Items.DIAMOND_BOOTS,
                Items.NETHERITE_SWORD, Items.NETHERITE_AXE,
                Items.NETHERITE_HELMET, Items.NETHERITE_CHESTPLATE, Items.NETHERITE_LEGGINGS, Items.NETHERITE_BOOTS);

        // Being in minecraft:swords also makes them enchantable as swords.
        tag(ItemTags.SWORDS).add(ModItems.WOLFRAM_SWORD.get(), ModItems.DURANDARTE.get(), ModItems.GUADALETE_SWORD.get(),
                ModItems.DRY_AMBER_SWORD.get(), ModItems.BLACK_HEATHER_STEEL.get(), ModItems.RIVERBANK_FALCATA.get(),
                ModItems.SHEPHERDS_CUDGEL.get(), ModItems.TAIFA_SWORD.get(), ModItems.PILGRIMS_BLADE.get(),
                ModItems.MESNADERO_GREATSWORD.get());
        tag(Tags.Items.TOOLS_BOW).add(ModItems.GREEN_WICKER_BOW.get(), ModItems.FALCONERS_BOW.get());
        tag(ItemTags.BOW_ENCHANTABLE).add(ModItems.GREEN_WICKER_BOW.get(), ModItems.FALCONERS_BOW.get());
        // The named shields that take banner patterns (NamedShieldDecorationRecipe); the Tarasca shell keeps its scales bare.
        tag(NamedShieldDecorationRecipe.DECORATABLE).add(ModItems.TAIFA_RODELA.get(), ModItems.LEATHER_ADARGA.get(), ModItems.WALL_PAVISE.get());
        tag(Tags.Items.TOOLS_SHIELD).add(ModItems.TAIFA_RODELA.get(), ModItems.LEATHER_ADARGA.get(), ModItems.WALL_PAVISE.get(), ModItems.TARASCA_SHELL.get());
        tag(ItemTags.DURABILITY_ENCHANTABLE).add(ModItems.BELL_MACE.get(), ModItems.HERMITAGE_MORNING_STAR.get(),
                ModItems.JET_WAND.get(), ModItems.ALMOND_STAFF.get(), ModItems.ALCHEMISTS_STAFF.get(), ModItems.TAIFA_RODELA.get(), ModItems.LEATHER_ADARGA.get(), ModItems.WALL_PAVISE.get(), ModItems.TARASCA_SHELL.get());
        tag(ItemTags.WEAPON_ENCHANTABLE).add(ModItems.BELL_MACE.get(), ModItems.HERMITAGE_MORNING_STAR.get(), ModItems.JET_WAND.get(), ModItems.ALMOND_STAFF.get(), ModItems.ALCHEMISTS_STAFF.get());
        tag(Tags.Items.TOOLS_CROSSBOW).add(ModItems.WATCHTOWER_CROSSBOW.get());
        tag(ItemTags.CROSSBOW_ENCHANTABLE).add(ModItems.WATCHTOWER_CROSSBOW.get());
        tag(ItemTags.HEAD_ARMOR).add(ModItems.FRONTIER_MAIL_HELMET.get(), ModItems.PILGRIMS_GAMBESON_HELMET.get(),
                ModItems.RIVERBANK_HARNESS_HELMET.get());
        tag(ItemTags.CHEST_ARMOR).add(ModItems.FRONTIER_MAIL_CHESTPLATE.get(), ModItems.PILGRIMS_GAMBESON_CHESTPLATE.get(),
                ModItems.RIVERBANK_HARNESS_CHESTPLATE.get(), ModItems.CLOTH_TUNIC.get());
        tag(ItemTags.LEG_ARMOR).add(ModItems.FRONTIER_MAIL_LEGGINGS.get(), ModItems.PILGRIMS_GAMBESON_LEGGINGS.get(),
                ModItems.RIVERBANK_HARNESS_LEGGINGS.get());
        tag(ItemTags.FOOT_ARMOR).add(ModItems.FRONTIER_MAIL_BOOTS.get(), ModItems.PILGRIMS_GAMBESON_BOOTS.get(),
                ModItems.RIVERBANK_HARNESS_BOOTS.get());

        copy(Tags.Blocks.ORES, Tags.Items.ORES);
        // Any recipe that takes any plank takes it; those that ask for one wood do not.
        ModItems.RANKED_PLANKS.values().forEach(plank -> tag(ItemTags.PLANKS).add(plank.get()));
        tag(Tags.Items.INGOTS).add(ModItems.MITHRIL_INGOT.get(), ModItems.WOLFRAM_INGOT.get(), ModItems.AZURITE_INGOT.get());
        tag(Tags.Items.RAW_MATERIALS).add(ModItems.RAW_MITHRIL.get(), ModItems.RAW_WOLFRAM.get(), ModItems.RAW_AZURITE.get());
        // The vanilla tag holds raw and cooked fish; it also counts for the "fish caught" statistic.
        tag(ItemTags.FISHES).add(ModItems.SPOTTED_TROUT.get(), ModItems.COOKED_SPOTTED_TROUT.get());
        tag(Tags.Items.FOODS_RAW_FISH).add(ModItems.SPOTTED_TROUT.get());
        tag(Tags.Items.FOODS_COOKED_FISH).add(ModItems.COOKED_SPOTTED_TROUT.get());
        // What pays the cook, and other mods' soups.
        tag(COOK_MEALS).add(ModItems.FISH_AND_VEGETABLE_STEW.get());
        ModItems.RANKED_FISH_AND_VEGETABLE_STEWS.values().forEach(stew -> tag(COOK_MEALS).add(stew.get()));
        tag(Tags.Items.FOODS_SOUP).addTag(COOK_MEALS);
        tag(SMITH_IRON).add(Items.RAW_IRON, Items.IRON_ORE, Items.DEEPSLATE_IRON_ORE);

        tag(BAG_MATERIALS)
                .addTag(ItemTags.LOGS).addTag(ItemTags.PLANKS)
                .addTag(Tags.Items.CROPS).addTag(Tags.Items.SEEDS).add(Items.BAKED_POTATO)
                .addTag(ItemTags.FISHES)
                .addTag(ItemTags.WOOL).addTag(Tags.Items.STRINGS).addTag(Tags.Items.LEATHERS)
                .addTag(Tags.Items.ORES).addTag(Tags.Items.RAW_MATERIALS).addTag(Tags.Items.INGOTS).addTag(Tags.Items.NUGGETS)
                .addTag(Tags.Items.GEMS).addTag(ItemTags.COALS);
        ModItems.RANKED_POTATOES.values().forEach(potato -> tag(BAG_MATERIALS).add(potato.get()));
        ModItems.RANKED_BAKED_POTATOES.values().forEach(potato -> tag(BAG_MATERIALS).add(potato.get()));

        tag(SmithingHammers.TAG).add(ModItems.IRON_SMITHING_HAMMER.get(), ModItems.WOLFRAM_SMITHING_HAMMER.get(), ModItems.MITHRIL_SMITHING_HAMMER.get());

        // What an apprentice needs to have mastered to work each material; anything else is a beginner's.
        tag(ApprenticeMaterials.INTERMEDIATE).add(Items.GOLD_INGOT);
        tag(ApprenticeMaterials.ADVANCED).add(Items.DIAMOND);
        tag(ApprenticeMaterials.MASTER).add(Items.NETHERITE_INGOT, ModItems.MITHRIL_INGOT.get(), ModItems.AZURITE_INGOT.get());
    }
}
