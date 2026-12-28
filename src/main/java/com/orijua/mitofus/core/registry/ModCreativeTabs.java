package com.orijua.mitofus.core.registry;

import com.orijua.mitofus.Mitofus;
import com.orijua.mitofus.feature.bag.MaterialsBag;
import com.orijua.mitofus.feature.bag.MaterialsBagItem;
import com.orijua.mitofus.feature.skill.SkillBookItem;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.Item;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.Collection;
import java.util.List;
import java.util.stream.Stream;
import java.util.stream.Stream;

public final class ModCreativeTabs {
    public static final DeferredRegister<CreativeModeTab> CREATIVE_MODE_TABS =
            DeferredRegister.create(Registries.CREATIVE_MODE_TAB, Mitofus.MODID);

    /** Every Mitofus item except the skill book, grouped in display order. */
    public static final List<DeferredItem<? extends Item>> TAB_ITEMS = Stream.<Collection<? extends DeferredItem<? extends Item>>>of(List.of(
            // Workstations and placeable blocks
            ModItems.SMITHING_ANVIL, ModItems.SMELTER, ModItems.CUTTING_BLOCK, ModItems.COOKING_POT, ModItems.GOLDEN_TABLE, ModItems.CUELEBRE_GOLD, ModItems.COMMISSION_BOARD, ModItems.TRAINING_DUMMY, ModItems.HELMET, ModItems.ATTUNED_HELMET, ModItems.ENDER_LENS,
            // Ores and materials
            ModItems.WOLFRAM_ORE, ModItems.DEEPSLATE_WOLFRAM_ORE, ModItems.RAW_WOLFRAM, ModItems.WOLFRAM_INGOT,
            ModItems.AZURITE_ORE, ModItems.DEEPSLATE_AZURITE_ORE, ModItems.RAW_AZURITE, ModItems.AZURITE_INGOT,
            ModItems.MITHRIL_ORE, ModItems.DEEPSLATE_MITHRIL_ORE, ModItems.RAW_MITHRIL, ModItems.MITHRIL_INGOT),
            ModItems.RANKED_PLANKS.values(), List.of(
            // Smithing tools
            ModItems.IRON_SMITHING_HAMMER, ModItems.WOLFRAM_SMITHING_HAMMER, ModItems.MITHRIL_SMITHING_HAMMER,
            // Weapons and blueprints
            ModItems.WOLFRAM_SWORD, ModItems.COMMANDERS_SWORD, ModItems.RULERS_SWORD, ModItems.DURANDARTE,
            ModItems.GUADALETE_SWORD, ModItems.GUADALETE_BLUEPRINT,
            // Named Iberian weapons and armor (#237)
            ModItems.DRY_AMBER_SWORD, ModItems.BLACK_HEATHER_STEEL, ModItems.RIVERBANK_FALCATA, ModItems.SHEPHERDS_CUDGEL,
            ModItems.WATCHTOWER_CROSSBOW, ModItems.FRONTIER_MAIL_HELMET, ModItems.FRONTIER_MAIL_CHESTPLATE,
            ModItems.FRONTIER_MAIL_LEGGINGS, ModItems.FRONTIER_MAIL_BOOTS,
            ModItems.TAIFA_SWORD, ModItems.PILGRIMS_BLADE, ModItems.BELL_MACE, ModItems.HERMITAGE_MORNING_STAR, ModItems.JET_WAND, ModItems.ALMOND_STAFF,
            ModItems.ALCHEMISTS_STAFF,
            ModItems.GREEN_WICKER_BOW, ModItems.FALCONERS_BOW, ModItems.TAIFA_RODELA, ModItems.LEATHER_ADARGA, ModItems.WALL_PAVISE, ModItems.TARASCA_SHELL,
            ModItems.FRONTIER_CASTLE_BANNER_PATTERN, ModItems.FRONTIER_TOWER_BANNER_PATTERN, ModItems.FRONTIER_MOON_BANNER_PATTERN,
            ModItems.FRONTIER_WHEAT_BANNER_PATTERN,
            ModItems.MESNADERO_GREATSWORD,
            ModItems.PILGRIMS_GAMBESON_HELMET, ModItems.PILGRIMS_GAMBESON_CHESTPLATE, ModItems.PILGRIMS_GAMBESON_LEGGINGS,
            ModItems.PILGRIMS_GAMBESON_BOOTS, ModItems.RIVERBANK_HARNESS_HELMET, ModItems.RIVERBANK_HARNESS_CHESTPLATE,
            ModItems.RIVERBANK_HARNESS_LEGGINGS, ModItems.RIVERBANK_HARNESS_BOOTS,
            // Accessories
            ModItems.EXPLORER_WRISTBAND, ModItems.CUELEBRE_STONE,
            // Ordinary garments
            ModItems.CLOTH_TUNIC,
            // Enhancement
            ModItems.ENHANCEMENT_STONE, ModItems.ARMOR_ENHANCEMENT_STONE, ModItems.BLESSED_WEAPON_ENHANCEMENT_STONE,
            ModItems.BLESSED_ARMOR_ENHANCEMENT_STONE, ModItems.BLESSED_ENHANCEMENT_SCROLL,
            ModItems.ANCIENT_WEAPON_ENHANCEMENT_SCROLL, ModItems.ANCIENT_ARMOR_ENHANCEMENT_SCROLL,
            // Appraisal, progression and workshop items
            ModItems.UNAPPRAISED_BOOK, ModItems.APPRAISER_EYE, ModItems.ORBE_AURIFERO, ModItems.RESPEC_SCROLL,
            ModItems.TALENT_SCROLL, ModItems.TRANSFER_CONTRACT, ModItems.APPRENTICE_CONTRACT, ModItems.WORKSHOP_LEDGER, ModItems.FIELD_BOOK,
            ModItems.MATERIALS_BAG,
            // Food
            ModItems.SPOTTED_TROUT, ModItems.COOKED_SPOTTED_TROUT),
            ModItems.RANKED_POTATOES.values(), ModItems.RANKED_BAKED_POTATOES.values(), List.of(ModItems.FISH_AND_VEGETABLE_STEW),
            ModItems.RANKED_FISH_AND_VEGETABLE_STEWS.values(), List.of(
            // Herbs
            ModItems.MOUNTAIN_THYME_CUTTING, ModItems.MOUNTAIN_THYME_LEAVES, ModItems.MOUNTAIN_THYME_INFUSION,
            ModItems.BITTER_MOUNTAIN_THYME_INFUSION,
            // Coins
            ModItems.COPPER_COIN, ModItems.IRON_COIN, ModItems.GOLD_COIN, ModItems.DIAMOND_COIN,
            // Spawn eggs
            ModItems.BLACKSMITH_SPAWN_EGG, ModItems.VILLAGE_CHIEF_SPAWN_EGG, ModItems.COACHMAN_SPAWN_EGG,
            ModItems.STOREKEEPER_SPAWN_EGG, ModItems.VELASCO_SPAWN_EGG, ModItems.BONE_LORD_SPAWN_EGG,
            ModItems.GUESTIA_WANDERER_SPAWN_EGG, ModItems.LOBISHOME_SPAWN_EGG, ModItems.LAVANDEIRA_SPAWN_EGG,
            ModItems.TARASCA_SPAWN_EGG)).<DeferredItem<? extends Item>>flatMap(Collection::stream).toList();

    public static final DeferredHolder<CreativeModeTab, CreativeModeTab> MITOFUS_TAB = CREATIVE_MODE_TABS.register("mitofus",
            () -> CreativeModeTab.builder()
                    .title(Component.translatable("itemGroup.mitofus"))
                    .withTabsBefore(CreativeModeTabs.COMBAT)
                    // Lambda: the stack is built lazily, never during class init.
                    .icon(() -> ModItems.SMITHING_ANVIL.get().getDefaultInstance())
                    .displayItems((parameters, output) -> {
                        TAB_ITEMS.forEach(output::accept);
                        Stream.of(DyeColor.values()).filter(color -> color != MaterialsBag.DEFAULT).forEach(color -> output.accept(MaterialsBagItem.of(color)));
                        // One book per skill defined in the loaded datapacks.
                        parameters.holders().lookup(ModDatapackRegistries.SKILL).ifPresent(skills -> skills.listElementIds()
                                .forEach(key -> output.accept(SkillBookItem.forSkill(ModItems.SKILL_BOOK.get(), key.location()))));
                        // One Golden Orb per final class with a legendary.
                        parameters.holders().lookup(ModDatapackRegistries.COMBINATION).ifPresent(combinations -> combinations.listElements()
                                .filter(holder -> holder.value().legendary().isPresent())
                                .forEach(holder -> output.accept(com.orijua.mitofus.feature.combination.GoldenOrbItem.forCombination(holder.key().location()))));
                    })
                    .build());

    /** Also list our items in the matching vanilla tabs. */
    public static void addToVanillaTabs(BuildCreativeModeTabContentsEvent event) {
        if (event.getTabKey() == CreativeModeTabs.COMBAT) {
            event.accept(ModItems.WOLFRAM_SWORD);
            event.accept(ModItems.DURANDARTE);
            event.accept(ModItems.GUADALETE_SWORD);
            event.accept(ModItems.DRY_AMBER_SWORD);
            event.accept(ModItems.BLACK_HEATHER_STEEL);
            event.accept(ModItems.RIVERBANK_FALCATA);
            event.accept(ModItems.SHEPHERDS_CUDGEL);
            event.accept(ModItems.WATCHTOWER_CROSSBOW);
            event.accept(ModItems.FRONTIER_MAIL_HELMET);
            event.accept(ModItems.FRONTIER_MAIL_CHESTPLATE);
            event.accept(ModItems.FRONTIER_MAIL_LEGGINGS);
            event.accept(ModItems.FRONTIER_MAIL_BOOTS);
            event.accept(ModItems.TAIFA_SWORD);
            event.accept(ModItems.PILGRIMS_BLADE);
            event.accept(ModItems.BELL_MACE);
            event.accept(ModItems.HERMITAGE_MORNING_STAR);
            event.accept(ModItems.JET_WAND);
            event.accept(ModItems.ALMOND_STAFF);
            event.accept(ModItems.ALCHEMISTS_STAFF);
            event.accept(ModItems.GREEN_WICKER_BOW);
            event.accept(ModItems.FALCONERS_BOW);
            event.accept(ModItems.TAIFA_RODELA);
            event.accept(ModItems.LEATHER_ADARGA);
            event.accept(ModItems.WALL_PAVISE);
            event.accept(ModItems.TARASCA_SHELL);
            event.accept(ModItems.MESNADERO_GREATSWORD);
            event.accept(ModItems.PILGRIMS_GAMBESON_HELMET);
            event.accept(ModItems.PILGRIMS_GAMBESON_CHESTPLATE);
            event.accept(ModItems.PILGRIMS_GAMBESON_LEGGINGS);
            event.accept(ModItems.PILGRIMS_GAMBESON_BOOTS);
            event.accept(ModItems.RIVERBANK_HARNESS_HELMET);
            event.accept(ModItems.RIVERBANK_HARNESS_CHESTPLATE);
            event.accept(ModItems.RIVERBANK_HARNESS_LEGGINGS);
            event.accept(ModItems.RIVERBANK_HARNESS_BOOTS);
            event.accept(ModItems.CLOTH_TUNIC);
        }
        if (event.getTabKey() == CreativeModeTabs.INGREDIENTS) {
            event.accept(ModItems.RAW_WOLFRAM);
            event.accept(ModItems.WOLFRAM_INGOT);
            event.accept(ModItems.RAW_AZURITE);
            event.accept(ModItems.AZURITE_INGOT);
            event.accept(ModItems.RAW_MITHRIL);
            event.accept(ModItems.MITHRIL_INGOT);
            event.accept(ModItems.FRONTIER_CASTLE_BANNER_PATTERN);
            event.accept(ModItems.FRONTIER_TOWER_BANNER_PATTERN);
            event.accept(ModItems.FRONTIER_MOON_BANNER_PATTERN);
            event.accept(ModItems.FRONTIER_WHEAT_BANNER_PATTERN);
            ModItems.RANKED_PLANKS.values().forEach(event::accept);
            event.accept(ModItems.MOUNTAIN_THYME_LEAVES);
        }
        if (event.getTabKey() == CreativeModeTabs.NATURAL_BLOCKS) {
            event.accept(ModItems.WOLFRAM_ORE);
            event.accept(ModItems.DEEPSLATE_WOLFRAM_ORE);
            event.accept(ModItems.AZURITE_ORE);
            event.accept(ModItems.DEEPSLATE_AZURITE_ORE);
            event.accept(ModItems.MITHRIL_ORE);
            event.accept(ModItems.DEEPSLATE_MITHRIL_ORE);
            event.accept(ModItems.MOUNTAIN_THYME_CUTTING);
        }
        if (event.getTabKey() == CreativeModeTabs.SPAWN_EGGS) {
            event.accept(ModItems.BLACKSMITH_SPAWN_EGG);
            event.accept(ModItems.VILLAGE_CHIEF_SPAWN_EGG);
            event.accept(ModItems.COACHMAN_SPAWN_EGG);
            event.accept(ModItems.STOREKEEPER_SPAWN_EGG);
            event.accept(ModItems.BONE_LORD_SPAWN_EGG);
            event.accept(ModItems.VELASCO_SPAWN_EGG);
            event.accept(ModItems.GUESTIA_WANDERER_SPAWN_EGG);
            event.accept(ModItems.LOBISHOME_SPAWN_EGG);
            event.accept(ModItems.LAVANDEIRA_SPAWN_EGG);
            event.accept(ModItems.TARASCA_SPAWN_EGG);
        }
        if (event.getTabKey() == CreativeModeTabs.FOOD_AND_DRINKS) {
            event.accept(ModItems.SPOTTED_TROUT);
            event.accept(ModItems.COOKED_SPOTTED_TROUT);
            ModItems.RANKED_POTATOES.values().forEach(event::accept);
            ModItems.RANKED_BAKED_POTATOES.values().forEach(event::accept);
            event.accept(ModItems.FISH_AND_VEGETABLE_STEW);
            ModItems.RANKED_FISH_AND_VEGETABLE_STEWS.values().forEach(event::accept);
            event.accept(ModItems.MOUNTAIN_THYME_INFUSION);
            event.accept(ModItems.BITTER_MOUNTAIN_THYME_INFUSION);
        }
        if (event.getTabKey() == CreativeModeTabs.FUNCTIONAL_BLOCKS) {
            event.accept(ModItems.SMITHING_ANVIL);
            event.accept(ModItems.SMELTER);
            event.accept(ModItems.CUTTING_BLOCK);
            event.accept(ModItems.COOKING_POT);
            event.accept(ModItems.HELMET);
            event.accept(ModItems.ATTUNED_HELMET);
            event.accept(ModItems.GOLDEN_TABLE);
            event.accept(ModItems.CUELEBRE_GOLD);
            event.accept(ModItems.COMMISSION_BOARD);
        }
    }

    private ModCreativeTabs() {
    }
}
