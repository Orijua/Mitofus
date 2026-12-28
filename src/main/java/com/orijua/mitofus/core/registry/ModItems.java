package com.orijua.mitofus.core.registry;

import com.orijua.mitofus.Mitofus;
import com.orijua.mitofus.core.config.FishingBalance;
import com.orijua.mitofus.core.config.FarmingBalance;
import com.orijua.mitofus.core.config.MaterialRank;
import com.orijua.mitofus.core.config.TailoringBalance;
import com.orijua.mitofus.feature.alchemy.HerbInfusionItem;
import com.orijua.mitofus.feature.alchemy.ThymeLeavesItem;
import com.orijua.mitofus.feature.bag.MaterialsBagItem;
import com.orijua.mitofus.feature.cooking.StewItem;
import com.orijua.mitofus.feature.farming.HerbCuttingItem;
import com.orijua.mitofus.feature.farming.RankedPotatoItem;
import com.orijua.mitofus.feature.fishing.TroutItem;
import com.orijua.mitofus.feature.vrhelmet.EnderLensItem;
import com.orijua.mitofus.feature.vrhelmet.HelmetItem;
import com.orijua.mitofus.feature.equipment.EnhanceMaterial;
import com.orijua.mitofus.feature.equipment.EnhanceMaterialItem;
import com.orijua.mitofus.feature.view.ViewSwordItem;
import com.orijua.mitofus.feature.npc.ApprenticeContractItem;
import com.orijua.mitofus.feature.npc.WorkshopLedgerItem;
import com.orijua.mitofus.feature.sancho.AppraiserEyeItem;
import com.orijua.mitofus.feature.sancho.SanchoRareBookItem;
import com.orijua.mitofus.feature.sancho.UnappraisedItem;
import com.orijua.mitofus.feature.progression.RespecScrollItem;
import com.orijua.mitofus.feature.skill.SkillBookItem;
import com.orijua.mitofus.feature.talent.TalentScrollItem;
import com.orijua.mitofus.feature.smithing.BlueprintItem;
import com.orijua.mitofus.feature.smithing.SmithingHammerItem;
import com.orijua.mitofus.feature.eibar.TransferContractItem;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.TagKey;
import com.orijua.mitofus.feature.tailoring.ClothGarmentItem;
import com.orijua.mitofus.feature.woodcutting.RankedPlankItem;
import com.orijua.mitofus.feature.weapon.AgingArmorItem;
import com.orijua.mitofus.feature.weapon.AgingSwordItem;
import com.orijua.mitofus.feature.weapon.FlaskStaffItem;
import com.orijua.mitofus.feature.weapon.PaviseItem;
import com.orijua.mitofus.feature.weapon.SignatureBowItem;
import com.orijua.mitofus.feature.weapon.SignatureCrossbowItem;
import net.minecraft.world.item.ShieldItem;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.BannerPatternItem;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.item.Tiers;
import net.neoforged.neoforge.common.DeferredSpawnEggItem;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.Collections;
import java.util.EnumMap;
import java.util.Map;
import java.util.function.Function;


public final class ModItems {
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(Mitofus.MODID);

    // Wolfram: ore -> raw wolfram -> (smelt) ingot -> the Wolfram sword. Textures borrowed from vanilla copper for now.
    public static final DeferredItem<BlockItem> WOLFRAM_ORE = ITEMS.registerSimpleBlockItem(ModBlocks.WOLFRAM_ORE);
    public static final DeferredItem<BlockItem> DEEPSLATE_WOLFRAM_ORE = ITEMS.registerSimpleBlockItem(ModBlocks.DEEPSLATE_WOLFRAM_ORE);
    public static final DeferredItem<Item> RAW_WOLFRAM = ITEMS.registerSimpleItem("raw_wolfram");
    public static final DeferredItem<Item> WOLFRAM_INGOT = ITEMS.registerSimpleItem("wolfram_ingot");

    // Blue azurite: ore -> raw -> (smelter only) ingot -> Guadalete. Textures borrowed from vanilla for now.
    public static final DeferredItem<BlockItem> AZURITE_ORE = ITEMS.registerSimpleBlockItem(ModBlocks.AZURITE_ORE);
    public static final DeferredItem<BlockItem> DEEPSLATE_AZURITE_ORE = ITEMS.registerSimpleBlockItem(ModBlocks.DEEPSLATE_AZURITE_ORE);
    public static final DeferredItem<Item> RAW_AZURITE = ITEMS.registerSimpleItem("raw_azurite");
    public static final DeferredItem<Item> AZURITE_INGOT = ITEMS.registerSimpleItem("azurite_ingot");

    // Mithril: ore -> raw mithril -> (smelter only) ingot -> higher-tier material (enhancement stones, respec scrolls, Durandarte).
    public static final DeferredItem<BlockItem> MITHRIL_ORE = ITEMS.registerSimpleBlockItem(ModBlocks.MITHRIL_ORE);
    public static final DeferredItem<BlockItem> DEEPSLATE_MITHRIL_ORE = ITEMS.registerSimpleBlockItem(ModBlocks.DEEPSLATE_MITHRIL_ORE);
    public static final DeferredItem<Item> RAW_MITHRIL = ITEMS.registerSimpleItem("raw_mithril");
    public static final DeferredItem<Item> MITHRIL_INGOT = ITEMS.registerSimpleItem("mithril_ingot");

    // Forged at the smithing anvil from 2 wolfram ingots and a stick, so it usually carries a rating.
    public static final DeferredItem<SwordItem> WOLFRAM_SWORD = ITEMS.register("wolfram_sword",
            () -> new SwordItem(Tiers.IRON, new Item.Properties()
                    .attributes(SwordItem.createAttributes(Tiers.IRON, 3, -2.4f))));

    // The old id is kept; the stats and the recipe are own
    // design. Forged from diamonds; stronger than a diamond sword but needs level 10 and 8 STR.
    public static final DeferredItem<SwordItem> DURANDARTE = ITEMS.register("durandarte",
            () -> new SwordItem(Tiers.DIAMOND, new Item.Properties()
                    .attributes(SwordItem.createAttributes(Tiers.DIAMOND, 5, -2.4f))));

    // Guadalete: the first legendary work, a blue azurite greatsword whose requirements nobody meets.
    // Forged only from its blueprint, which the Sancho's Successor quest gives and the forge uses up.
    public static final DeferredItem<SwordItem> GUADALETE_SWORD = ITEMS.register("guadalete_sword",
            () -> new SwordItem(Tiers.NETHERITE, new Item.Properties()
                    .attributes(SwordItem.createAttributes(Tiers.NETHERITE, 7, -2.8f))));
    public static final DeferredItem<BlueprintItem> GUADALETE_BLUEPRINT = ITEMS.registerItem("guadalete_blueprint",
            BlueprintItem::new, new Item.Properties().stacksTo(1).rarity(Rarity.EPIC));

    // The book on the golden table of the Altamira Cave: unknown until it is appraised.
    public static final DeferredItem<UnappraisedItem> UNAPPRAISED_BOOK = ITEMS.registerItem("unappraised_book",
            UnappraisedItem::new, new Item.Properties().stacksTo(1).fireResistant());
    // The Appraiser Eye appraises it (sold by Smith, expensive): it becomes Sancho's rare book, and Conde Nuno comes for it.
    public static final DeferredItem<AppraiserEyeItem> APPRAISER_EYE = ITEMS.registerItem("appraiser_eye",
            AppraiserEyeItem::new, new Item.Properties().stacksTo(16).rarity(Rarity.RARE));
    public static final DeferredItem<SanchoRareBookItem> ORBE_AURIFERO = ITEMS.registerItem("orbe_aurifero",
            SanchoRareBookItem::new, new Item.Properties().stacksTo(1).rarity(Rarity.EPIC).fireResistant());
    public static final DeferredItem<BlockItem> CUELEBRE_GOLD = ITEMS.registerSimpleBlockItem(ModBlocks.CUELEBRE_GOLD);
    public static final DeferredItem<BlockItem> GOLDEN_TABLE = ITEMS.registerSimpleBlockItem(ModBlocks.GOLDEN_TABLE);
    public static final DeferredItem<BlockItem> COMMISSION_BOARD = ITEMS.registerSimpleBlockItem(ModBlocks.COMMISSION_BOARD);
    // The Golden Orb: the reward of a final class's legendary quest; its component says which final class.
    public static final DeferredItem<com.orijua.mitofus.feature.combination.GoldenOrbItem> GOLDEN_ORB = ITEMS.registerItem("golden_orb",
            com.orijua.mitofus.feature.combination.GoldenOrbItem::new, new Item.Properties().stacksTo(1).rarity(Rarity.EPIC).fireResistant());

    // Placed like an armor stand; measures its owner's blows and pays nothing for them.
    public static final DeferredItem<com.orijua.mitofus.feature.training.TrainingDummyItem> TRAINING_DUMMY = ITEMS.registerItem("training_dummy",
            com.orijua.mitofus.feature.training.TrainingDummyItem::new, new Item.Properties().stacksTo(16));

    // An apprentice blacksmith's contract (mass production, phase 2): Smith gives the first at smithing 50 and sells the rest.
    public static final DeferredItem<ApprenticeContractItem> APPRENTICE_CONTRACT = ITEMS.registerItem("apprentice_contract",
            ApprenticeContractItem::new, new Item.Properties().stacksTo(1).rarity(Rarity.UNCOMMON));
    // Smithing hammers (forged at the anvil, rated): in the off hand they improve forging; an apprentice can carry one.
    public static final DeferredItem<SmithingHammerItem> IRON_SMITHING_HAMMER = ITEMS.registerItem("iron_smithing_hammer",
            properties -> new SmithingHammerItem(5, properties), new Item.Properties().durability(250));
    public static final DeferredItem<SmithingHammerItem> WOLFRAM_SMITHING_HAMMER = ITEMS.registerItem("wolfram_smithing_hammer",
            properties -> new SmithingHammerItem(10, properties), new Item.Properties().durability(500));
    public static final DeferredItem<SmithingHammerItem> MITHRIL_SMITHING_HAMMER = ITEMS.registerItem("mithril_smithing_hammer",
            properties -> new SmithingHammerItem(20, properties), new Item.Properties().durability(1000).rarity(Rarity.UNCOMMON));
    // Swords of observation: the Commander's (the chief's watch quest) and the Ruler's (lent by the chief).
    public static final DeferredItem<ViewSwordItem> COMMANDERS_SWORD = ITEMS.registerItem("commanders_sword",
            properties -> new ViewSwordItem(Tiers.IRON, 50, 25, false, properties.attributes(SwordItem.createAttributes(Tiers.IRON, 3, -2.4f))),
            new Item.Properties().rarity(Rarity.UNCOMMON));
    public static final DeferredItem<ViewSwordItem> RULERS_SWORD = ITEMS.registerItem("rulers_sword",
            properties -> new ViewSwordItem(Tiers.DIAMOND, 30, 10, true, properties.attributes(SwordItem.createAttributes(Tiers.DIAMOND, 3, -2.4f))),
            new Item.Properties().rarity(Rarity.RARE));
    // Named Iberian weapons and armor (Mitofus-docs #237): iron level, no requirements, no recipe yet (creative tab and
    // tests only). What each one does lives in data/mitofus/mitofus/signature/<id>.json.
    public static final DeferredItem<SwordItem> DRY_AMBER_SWORD = namedSword("dry_amber_sword", -2.4f);
    public static final DeferredItem<SwordItem> BLACK_HEATHER_STEEL = namedSword("black_heather_steel", -2.4f);
    // Ages with the blows it lands (fresh, weathered, oxidized: more bleeding); a honeycomb waxes it.
    public static final DeferredItem<AgingSwordItem> RIVERBANK_FALCATA = ITEMS.register("riverbank_falcata",
            () -> new AgingSwordItem(Tiers.IRON, namedWeapon().attributes(SwordItem.createAttributes(Tiers.IRON, 3, -2.4f))));
    // A cudgel: the same damage, swung slower, with strong knockback (signature).
    public static final DeferredItem<SwordItem> SHEPHERDS_CUDGEL = namedSword("shepherds_cudgel", -2.8f);
    public static final DeferredItem<SignatureCrossbowItem> WATCHTOWER_CROSSBOW = ITEMS.registerItem("watchtower_crossbow",
            SignatureCrossbowItem::new, new Item.Properties().stacksTo(1).durability(465).rarity(Rarity.UNCOMMON));
    public static final DeferredItem<ArmorItem> FRONTIER_MAIL_HELMET = frontierMail("helmet", ArmorItem.Type.HELMET);
    public static final DeferredItem<ArmorItem> FRONTIER_MAIL_CHESTPLATE = frontierMail("chestplate", ArmorItem.Type.CHESTPLATE);
    public static final DeferredItem<ArmorItem> FRONTIER_MAIL_LEGGINGS = frontierMail("leggings", ArmorItem.Type.LEGGINGS);
    public static final DeferredItem<ArmorItem> FRONTIER_MAIL_BOOTS = frontierMail("boots", ArmorItem.Type.BOOTS);
    // Block 2 of #237.
    public static final DeferredItem<SwordItem> TAIFA_SWORD = namedSword("taifa_sword", -2.4f);
    public static final DeferredItem<SwordItem> PILGRIMS_BLADE = namedSword("pilgrims_blade", -2.2f);
    // Maces swing slower; the wand hits softly (it is for its cleanse, not for melee).
    public static final DeferredItem<SwordItem> BELL_MACE = namedSword("bell_mace", -2.8f);
    public static final DeferredItem<SwordItem> HERMITAGE_MORNING_STAR = namedSword("hermitage_morning_star", -2.8f);
    public static final DeferredItem<SwordItem> JET_WAND = ITEMS.register("jet_wand",
            () -> new SwordItem(Tiers.IRON, namedWeapon().attributes(SwordItem.createAttributes(Tiers.IRON, 0, -2.0f))));
    // The Almond Staff (#237 item 13): a mage's staff that hits as softly as the wand; its Earth spells root (signature spell_status).
    public static final DeferredItem<SwordItem> ALMOND_STAFF = ITEMS.register("almond_staff",
            () -> new SwordItem(Tiers.IRON, namedWeapon().attributes(SwordItem.createAttributes(Tiers.IRON, 0, -2.0f))));
    // The Alchemist's Staff (#237 item 14): as soft as the other staff; the liquid in its flask gives Flame Bolt its element (signature flask).
    public static final DeferredItem<FlaskStaffItem> ALCHEMISTS_STAFF = ITEMS.register("alchemists_staff",
            () -> new FlaskStaffItem(Tiers.IRON, namedWeapon().attributes(SwordItem.createAttributes(Tiers.IRON, 0, -2.0f))));
    public static final DeferredItem<SignatureBowItem> GREEN_WICKER_BOW = namedBow("green_wicker_bow");
    public static final DeferredItem<SignatureBowItem> FALCONERS_BOW = namedBow("falconers_bow");
    public static final DeferredItem<ArmorItem> PILGRIMS_GAMBESON_HELMET = gambeson("helmet", ArmorItem.Type.HELMET);
    public static final DeferredItem<ArmorItem> PILGRIMS_GAMBESON_CHESTPLATE = gambeson("chestplate", ArmorItem.Type.CHESTPLATE);
    public static final DeferredItem<ArmorItem> PILGRIMS_GAMBESON_LEGGINGS = gambeson("leggings", ArmorItem.Type.LEGGINGS);
    public static final DeferredItem<ArmorItem> PILGRIMS_GAMBESON_BOOTS = gambeson("boots", ArmorItem.Type.BOOTS);
    public static final DeferredItem<AgingArmorItem> RIVERBANK_HARNESS_HELMET = harness("helmet", ArmorItem.Type.HELMET);
    public static final DeferredItem<AgingArmorItem> RIVERBANK_HARNESS_CHESTPLATE = harness("chestplate", ArmorItem.Type.CHESTPLATE);
    public static final DeferredItem<AgingArmorItem> RIVERBANK_HARNESS_LEGGINGS = harness("leggings", ArmorItem.Type.LEGGINGS);
    public static final DeferredItem<AgingArmorItem> RIVERBANK_HARNESS_BOOTS = harness("boots", ArmorItem.Type.BOOTS);
    public static final DeferredItem<ShieldItem> TAIFA_RODELA = ITEMS.register("taifa_rodela",
            () -> new ShieldItem(new Item.Properties().durability(336).rarity(Rarity.UNCOMMON)));
    // A light leather shield. It has no signature: it blocks like a plain shield.
    public static final DeferredItem<ShieldItem> LEATHER_ADARGA = ITEMS.register("leather_adarga",
            () -> new ShieldItem(new Item.Properties().durability(336).rarity(Rarity.UNCOMMON)));
    // The Cuélebre's reward: a healing stone that is used, never used up.
    public static final DeferredItem<com.orijua.mitofus.feature.mob.CuelebreStoneItem> CUELEBRE_STONE = ITEMS.registerItem("cuelebre_stone",
            com.orijua.mitofus.feature.mob.CuelebreStoneItem::new, new Item.Properties().stacksTo(1).rarity(Rarity.RARE).fireResistant());

    // La Tarasca's reward (#403): a piece of her shell; held up, its holder is not knocked back (signature steady_guard).
    public static final DeferredItem<ShieldItem> TARASCA_SHELL = ITEMS.register("tarasca_shell",
            () -> new ShieldItem(new Item.Properties().durability(500).rarity(Rarity.RARE)));
    // Block 3: the pavise roots its holder while raised.
    public static final DeferredItem<PaviseItem> WALL_PAVISE = ITEMS.register("wall_pavise",
            () -> new PaviseItem(new Item.Properties().durability(500).rarity(Rarity.UNCOMMON)));
    // The four frontier banner patterns (#237 batch 9): each item unlocks its pattern in the vanilla loom.
    public static final DeferredItem<BannerPatternItem> FRONTIER_CASTLE_BANNER_PATTERN = bannerPattern("frontier_castle");
    public static final DeferredItem<BannerPatternItem> FRONTIER_TOWER_BANNER_PATTERN = bannerPattern("frontier_tower");
    public static final DeferredItem<BannerPatternItem> FRONTIER_MOON_BANNER_PATTERN = bannerPattern("frontier_moon");
    public static final DeferredItem<BannerPatternItem> FRONTIER_WHEAT_BANNER_PATTERN = bannerPattern("frontier_wheat");
    // A two-handed look: the same damage, swung slower (1.2 a second instead of 1.6); in the main hand it widens the
    // Heavy Strike sweep (signature sweep_extra_degrees).
    public static final DeferredItem<SwordItem> MESNADERO_GREATSWORD = namedSword("mesnadero_greatsword", -2.8f);

    // Opens the Workshop tab: Smith gives it with the first contract; also crafted (book + iron ingot).
    public static final DeferredItem<WorkshopLedgerItem> WORKSHOP_LEDGER = ITEMS.registerItem("workshop_ledger",
            WorkshopLedgerItem::new, new Item.Properties().stacksTo(1));
    // Opens the Bestiary view, which the K journal also has: optional, and it holds no progress (book + raw wolfram).
    public static final DeferredItem<com.orijua.mitofus.feature.bestiary.FieldBookItem> FIELD_BOOK = ITEMS.registerItem("field_book",
            com.orijua.mitofus.feature.bestiary.FieldBookItem::new, new Item.Properties().stacksTo(1));

    public static final DeferredItem<BlockItem> SMITHING_ANVIL = ITEMS.registerSimpleBlockItem(ModBlocks.SMITHING_ANVIL);
    public static final DeferredItem<BlockItem> SMELTER = ITEMS.registerSimpleBlockItem(ModBlocks.SMELTER);
    public static final DeferredItem<BlockItem> CUTTING_BLOCK = ITEMS.registerSimpleBlockItem(ModBlocks.CUTTING_BLOCK);
    public static final DeferredItem<BlockItem> COOKING_POT = ITEMS.registerSimpleBlockItem(ModBlocks.COOKING_POT);
    // The better planks, the same from every wood (feature/woodcutting): a material, not a block.
    public static final Map<MaterialRank, DeferredItem<RankedPlankItem>> RANKED_PLANKS = ranked("plank", rank -> new RankedPlankItem(rank, new Item.Properties()));
    // The helmet, the door to Mitofus (feature/vrhelmet): right-click to go in or out. The attuned helmet (smithing table,
    // Ender Lens template) also connects from the Nether and the End (Mitofus-docs#331).
    public static final DeferredItem<HelmetItem> HELMET = ITEMS.registerItem("helmet",
            p -> new HelmetItem(false, p), new Item.Properties().stacksTo(1));
    public static final DeferredItem<HelmetItem> ATTUNED_HELMET = ITEMS.registerItem("attuned_helmet",
            p -> new HelmetItem(true, p), new Item.Properties().stacksTo(1).rarity(Rarity.UNCOMMON));
    // The End artifact: found in End City chests, the template that attunes the helmet.
    public static final DeferredItem<EnderLensItem> ENDER_LENS = ITEMS.registerItem("ender_lens",
            EnderLensItem::new, new Item.Properties().stacksTo(16).rarity(Rarity.UNCOMMON));

    // The weapon stone keeps the old id so saved items and quests still work; the others are new (feature/equipment).
    public static final DeferredItem<EnhanceMaterialItem> ENHANCEMENT_STONE = ITEMS.registerItem("enhancement_stone",
            p -> new EnhanceMaterialItem(EnhanceMaterial.WEAPON_STONE, p), new Item.Properties());
    public static final DeferredItem<EnhanceMaterialItem> ARMOR_ENHANCEMENT_STONE = ITEMS.registerItem("armor_enhancement_stone",
            p -> new EnhanceMaterialItem(EnhanceMaterial.ARMOR_STONE, p), new Item.Properties());
    public static final DeferredItem<EnhanceMaterialItem> BLESSED_WEAPON_ENHANCEMENT_STONE = ITEMS.registerItem("blessed_weapon_enhancement_stone",
            p -> new EnhanceMaterialItem(EnhanceMaterial.BLESSED_WEAPON_STONE, p),
            new Item.Properties().rarity(Rarity.RARE).component(DataComponents.ENCHANTMENT_GLINT_OVERRIDE, true));
    public static final DeferredItem<EnhanceMaterialItem> BLESSED_ARMOR_ENHANCEMENT_STONE = ITEMS.registerItem("blessed_armor_enhancement_stone",
            p -> new EnhanceMaterialItem(EnhanceMaterial.BLESSED_ARMOR_STONE, p),
            new Item.Properties().rarity(Rarity.RARE).component(DataComponents.ENCHANTMENT_GLINT_OVERRIDE, true));
    public static final DeferredItem<EnhanceMaterialItem> BLESSED_ENHANCEMENT_SCROLL = ITEMS.registerItem("blessed_enhancement_scroll",
            p -> new EnhanceMaterialItem(EnhanceMaterial.BLESSED_SCROLL, p),
            new Item.Properties().rarity(Rarity.RARE).component(DataComponents.ENCHANTMENT_GLINT_OVERRIDE, true));
    public static final DeferredItem<EnhanceMaterialItem> ANCIENT_WEAPON_ENHANCEMENT_SCROLL = ITEMS.registerItem("ancient_weapon_enhancement_scroll",
            p -> new EnhanceMaterialItem(EnhanceMaterial.ANCIENT_WEAPON_SCROLL, p),
            new Item.Properties().rarity(Rarity.EPIC).component(DataComponents.ENCHANTMENT_GLINT_OVERRIDE, true));
    public static final DeferredItem<EnhanceMaterialItem> ANCIENT_ARMOR_ENHANCEMENT_SCROLL = ITEMS.registerItem("ancient_armor_enhancement_scroll",
            p -> new EnhanceMaterialItem(EnhanceMaterial.ANCIENT_ARMOR_SCROLL, p),
            new Item.Properties().rarity(Rarity.EPIC).component(DataComponents.ENCHANTMENT_GLINT_OVERRIDE, true));

    // Mitofus's money (gold); not vanilla.
    public static final DeferredItem<Item> GOLD_COIN = ITEMS.registerSimpleItem("gold_coin",
            new Item.Properties().rarity(Rarity.UNCOMMON));

    /** 1 diamond = 100 gold: the top coin (the mod's own design). */
    public static final DeferredItem<Item> DIAMOND_COIN = ITEMS.registerSimpleItem("diamond_coin",
            new Item.Properties().rarity(Rarity.RARE));

    /** 1 gold = 100 iron. */
    public static final DeferredItem<Item> IRON_COIN = ITEMS.registerSimpleItem("iron_coin",
            new Item.Properties());
    /** 1 iron = 100 copper (the mod's own design). Rewards of minor quests are paid in it. */
    public static final DeferredItem<Item> COPPER_COIN = ITEMS.registerSimpleItem("copper_coin",
            new Item.Properties());

    public static final DeferredItem<SkillBookItem> SKILL_BOOK = ITEMS.registerItem("skill_book",
            SkillBookItem::new, new Item.Properties().stacksTo(1));

    /** White egg colors: the spawn eggs have drawn textures, and the egg tint would recolor them. */
    private static final int UNTINTED = 0xFFFFFF;

    public static final DeferredItem<DeferredSpawnEggItem> BLACKSMITH_SPAWN_EGG = ITEMS.register("blacksmith_spawn_egg",
            () -> new DeferredSpawnEggItem(ModEntities.BLACKSMITH, UNTINTED, UNTINTED, new Item.Properties()));
    public static final DeferredItem<DeferredSpawnEggItem> VILLAGE_CHIEF_SPAWN_EGG = ITEMS.register("village_chief_spawn_egg",
            () -> new DeferredSpawnEggItem(ModEntities.VILLAGE_CHIEF, UNTINTED, UNTINTED, new Item.Properties()));
    public static final DeferredItem<DeferredSpawnEggItem> COACHMAN_SPAWN_EGG = ITEMS.register("coachman_spawn_egg",
            () -> new DeferredSpawnEggItem(ModEntities.COACHMAN, UNTINTED, UNTINTED, new Item.Properties()));
    public static final DeferredItem<DeferredSpawnEggItem> STOREKEEPER_SPAWN_EGG = ITEMS.register("storekeeper_spawn_egg",
            () -> new DeferredSpawnEggItem(ModEntities.STOREKEEPER, UNTINTED, UNTINTED, new Item.Properties()));
    public static final DeferredItem<DeferredSpawnEggItem> GUESTIA_WANDERER_SPAWN_EGG = ITEMS.register("guestia_wanderer_spawn_egg",
            () -> new DeferredSpawnEggItem(ModEntities.GUESTIA_WANDERER, UNTINTED, UNTINTED, new Item.Properties()));
    public static final DeferredItem<DeferredSpawnEggItem> LOBISHOME_SPAWN_EGG = ITEMS.register("lobishome_spawn_egg",
            () -> new DeferredSpawnEggItem(ModEntities.LOBISHOME, UNTINTED, UNTINTED, new Item.Properties()));
    public static final DeferredItem<DeferredSpawnEggItem> LAVANDEIRA_SPAWN_EGG = ITEMS.register("lavandeira_spawn_egg",
            () -> new DeferredSpawnEggItem(ModEntities.LAVANDEIRA, UNTINTED, UNTINTED, new Item.Properties()));
    public static final DeferredItem<DeferredSpawnEggItem> TARASCA_SPAWN_EGG = ITEMS.register("tarasca_spawn_egg",
            () -> new DeferredSpawnEggItem(ModEntities.TARASCA, UNTINTED, UNTINTED, new Item.Properties()));
    public static final DeferredItem<DeferredSpawnEggItem> BONE_LORD_SPAWN_EGG = ITEMS.register("bone_lord_spawn_egg",
            () -> new DeferredSpawnEggItem(ModEntities.BONE_LORD, UNTINTED, UNTINTED, new Item.Properties()));
    public static final DeferredItem<DeferredSpawnEggItem> VELASCO_SPAWN_EGG = ITEMS.register("velasco_spawn_egg",
            () -> new DeferredSpawnEggItem(ModEntities.VELASCO, UNTINTED, UNTINTED, new Item.Properties()));

    // The explorer's wristband: worn in the Curios bracelet slot, no recipe and not sold; the explorer gives it.
    public static final DeferredItem<com.orijua.mitofus.feature.accessory.ExplorerWristbandItem> EXPLORER_WRISTBAND = ITEMS.registerItem(
            "explorer_wristband", com.orijua.mitofus.feature.accessory.ExplorerWristbandItem::new, new Item.Properties().stacksTo(1));

    public static final DeferredItem<TransferContractItem> TRANSFER_CONTRACT = ITEMS.registerItem("transfer_contract",
            TransferContractItem::new, new Item.Properties().stacksTo(1));

    public static final DeferredItem<RespecScrollItem> RESPEC_SCROLL = ITEMS.registerItem("respec_scroll",
            RespecScrollItem::new, new Item.Properties().stacksTo(16));

    public static final DeferredItem<TalentScrollItem> TALENT_SCROLL = ITEMS.registerItem("talent_scroll",
            TalentScrollItem::new, new Item.Properties().stacksTo(16));

    /** The first rare river fish and its dish (see fishing.FishingService). */
    public static final DeferredItem<TroutItem> SPOTTED_TROUT = ITEMS.register("spotted_trout", () -> new TroutItem(FishingBalance::rawTrout));
    public static final DeferredItem<TroutItem> COOKED_SPOTTED_TROUT = ITEMS.register("cooked_spotted_trout", () -> new TroutItem(FishingBalance::cookedTrout));

    /** The better potatoes (see farming.CropQuality): items of their own, so vanilla cooking keeps the rank. */
    public static final Map<MaterialRank, DeferredItem<RankedPotatoItem>> RANKED_POTATOES = ranked("potato", rank -> new RankedPotatoItem(rank, false));
    public static final Map<MaterialRank, DeferredItem<RankedPotatoItem>> RANKED_BAKED_POTATOES = ranked("baked_potato", rank -> new RankedPotatoItem(rank, true));

    /** What the cooking pot makes (see cooking.CookingMenu): ordinary, or of one rank. */
    public static final DeferredItem<StewItem> FISH_AND_VEGETABLE_STEW = ITEMS.register("fish_and_vegetable_stew", () -> new StewItem(null));
    public static final Map<MaterialRank, DeferredItem<StewItem>> RANKED_FISH_AND_VEGETABLE_STEWS = ranked("fish_and_vegetable_stew", StewItem::new);

    /** The first herb (see farming.HerbCropBlock): its leaves, and the cutting that plants it. */
    public static final DeferredItem<ThymeLeavesItem> MOUNTAIN_THYME_LEAVES = ITEMS.registerItem("mountain_thyme_leaves", ThymeLeavesItem::new);
    public static final DeferredItem<HerbCuttingItem> MOUNTAIN_THYME_CUTTING = ITEMS.registerItem("mountain_thyme_cutting",
            p -> new HerbCuttingItem(ModBlocks.MOUNTAIN_THYME.get(), p));
    /** What a bottle takes out of a cauldron with a leaf in it, at its point or too late; one per slot, like a potion. */
    public static final DeferredItem<HerbInfusionItem> MOUNTAIN_THYME_INFUSION = ITEMS.registerItem("mountain_thyme_infusion",
            p -> new HerbInfusionItem(p, FarmingBalance.Infusion::nightVisionSeconds), new Item.Properties().stacksTo(1));
    public static final DeferredItem<HerbInfusionItem> BITTER_MOUNTAIN_THYME_INFUSION = ITEMS.registerItem("bitter_mountain_thyme_infusion",
            p -> new HerbInfusionItem(p, FarmingBalance.Infusion::bitterNightVisionSeconds), new Item.Properties().stacksTo(1));

    /** The tailor's first ordinary garment (see tailoring.ClothGarmentItem): no requirements, for everyone. */
    public static final DeferredItem<ClothGarmentItem> CLOTH_TUNIC = ITEMS.register("cloth_tunic",
            () -> new ClothGarmentItem(ArmorItem.Type.CHESTPLATE, TailoringBalance::clothTunic));
    /** Opens the character's own materials, those of its color, wherever they are (see bag.MaterialsBag). */
    public static final DeferredItem<MaterialsBagItem> MATERIALS_BAG = ITEMS.registerItem("materials_bag",
            MaterialsBagItem::new, new Item.Properties());

    private ModItems() {
    }

    /** One item for each rank, in order, named like {@code fine_plank}. */
    private static <T extends Item> Map<MaterialRank, DeferredItem<T>> ranked(String name, Function<MaterialRank, T> item) {
        Map<MaterialRank, DeferredItem<T>> items = new EnumMap<>(MaterialRank.class);
        for (MaterialRank rank : MaterialRank.values()) {
            items.put(rank, ITEMS.register(rank.getSerializedName() + "_" + name, () -> item.apply(rank)));
        }
        return Collections.unmodifiableMap(items);
    }

    /** Durability of the named weapons: twice iron's, so they last (the mod is generous). */
    private static final int NAMED_DURABILITY = 500;

    private static Item.Properties namedWeapon() {
        return new Item.Properties().durability(NAMED_DURABILITY).rarity(Rarity.UNCOMMON);
    }

    /** A named sword or mace at iron level: 6 attack damage, {@code speed} added to the base attack speed. */
    private static DeferredItem<SwordItem> namedSword(String id, float speed) {
        return ITEMS.register(id, () -> new SwordItem(Tiers.IRON, namedWeapon().attributes(SwordItem.createAttributes(Tiers.IRON, 3, speed))));
    }

    private static DeferredItem<SignatureBowItem> namedBow(String id) {
        return ITEMS.register(id, () -> new SignatureBowItem(namedWeapon()));
    }

    private static DeferredItem<ArmorItem> gambeson(String piece, ArmorItem.Type type) {
        return ITEMS.register("pilgrims_gambeson_" + piece, () -> new ArmorItem(ModArmorMaterials.PILGRIMS_GAMBESON, type,
                new Item.Properties().durability(type.getDurability(15)).rarity(Rarity.UNCOMMON)));
    }

    private static DeferredItem<AgingArmorItem> harness(String piece, ArmorItem.Type type) {
        return ITEMS.register("riverbank_harness_" + piece, () -> new AgingArmorItem(ModArmorMaterials.RIVERBANK_HARNESS,
                "riverbank_harness", java.util.List.of("", "_weathered", "_oxidized"), type,
                new Item.Properties().durability(type.getDurability(15)).rarity(Rarity.UNCOMMON)));
    }

    private static DeferredItem<ArmorItem> frontierMail(String piece, ArmorItem.Type type) {
        return ITEMS.register("frontier_mail_" + piece, () -> new ArmorItem(ModArmorMaterials.FRONTIER_MAIL, type,
                new Item.Properties().durability(type.getDurability(15)).rarity(Rarity.UNCOMMON)));
    }

    /** A pattern item like vanilla's: one per stack, tied to the data tag banner_pattern/pattern_item/<pattern>. */
    private static DeferredItem<BannerPatternItem> bannerPattern(String pattern) {
        TagKey<net.minecraft.world.level.block.entity.BannerPattern> tag =
                TagKey.create(Registries.BANNER_PATTERN, Mitofus.id("pattern_item/" + pattern));
        return ITEMS.register(pattern + "_banner_pattern", () -> new BannerPatternItem(tag, new Item.Properties().stacksTo(1)));
    }
}
