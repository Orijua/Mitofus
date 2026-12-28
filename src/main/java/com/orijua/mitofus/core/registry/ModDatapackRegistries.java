package com.orijua.mitofus.core.registry;

import com.orijua.mitofus.core.config.GuideBalance;
import com.orijua.mitofus.core.config.PortalBalance;
import com.orijua.mitofus.core.config.JobPerkBalance;
import com.orijua.mitofus.Mitofus;
import com.orijua.mitofus.core.config.ShieldBalance;
import com.orijua.mitofus.feature.equipment.option.ItemOptionDefinition;
import com.orijua.mitofus.feature.effect.BonusLimit;
import com.orijua.mitofus.feature.effect.status.StatusDefinition;
import com.orijua.mitofus.feature.form.ElementTypeDefinition;
import com.orijua.mitofus.feature.form.FormDefinition;
import com.orijua.mitofus.feature.effect.PassiveDefinition;
import com.orijua.mitofus.feature.progression.JobDefinition;
import com.orijua.mitofus.feature.progression.PlayerClassDefinition;
import com.orijua.mitofus.feature.progression.TitleDefinition;
import com.orijua.mitofus.feature.quest.QuestDefinition;
import com.orijua.mitofus.feature.rumor.RumorDefinition;
import com.orijua.mitofus.feature.skill.SkillDefinition;
import com.orijua.mitofus.feature.combination.CombinationDefinition;
import com.orijua.mitofus.feature.talent.TalentDefinition;
import com.orijua.mitofus.core.config.AppraisalBalance;
import com.orijua.mitofus.core.config.ApprenticeBalance;
import com.orijua.mitofus.core.config.Balance;
import com.orijua.mitofus.core.config.ContestBalance;
import com.orijua.mitofus.core.config.PassiveXpBalance;
import com.orijua.mitofus.core.config.FormXpBalance;
import com.orijua.mitofus.core.config.SkillBalance;
import com.orijua.mitofus.core.config.MobBalance;
import com.orijua.mitofus.core.config.AltamiraBalance;
import com.orijua.mitofus.core.config.BossBalance;
import com.orijua.mitofus.core.config.OutsideBalance;
import com.orijua.mitofus.core.config.StunBalance;
import com.orijua.mitofus.core.config.LegendTitleBalance;
import com.orijua.mitofus.core.config.SkillMasteryBalance;
import com.orijua.mitofus.core.config.SmeltingBalance;
import com.orijua.mitofus.core.config.ForgingBalance;
import com.orijua.mitofus.core.config.CoachBalance;
import com.orijua.mitofus.core.config.EnhanceBalance;
import com.orijua.mitofus.core.config.EquipLevelBalance;
import com.orijua.mitofus.core.config.BowRarityBalance;
import com.orijua.mitofus.core.config.SwordRarityBalance;
import com.orijua.mitofus.core.config.RarityBalance;
import com.orijua.mitofus.core.config.OfferBalance;
import com.orijua.mitofus.core.config.CommodityBalance;
import com.orijua.mitofus.core.config.SmithShopBalance;
import com.orijua.mitofus.core.config.StorageBalance;
import com.orijua.mitofus.core.config.TradeBalance;
import net.minecraft.core.Registry;
import net.minecraft.resources.ResourceKey;
import net.neoforged.neoforge.registries.DataPackRegistryEvent;

/**
 * Content defined in JSON. Each registry reads data/<namespace>/mitofus/<name>/<id>.json,
 * e.g. data/mitofus/mitofus/skill/sancho_link.json, and is synced to clients for the UI.
 */
public final class ModDatapackRegistries {
    public static final ResourceKey<Registry<SkillDefinition>> SKILL = key("skill");
    public static final ResourceKey<Registry<PassiveDefinition>> PASSIVE = key("passive");
    public static final ResourceKey<Registry<ItemOptionDefinition>> ITEM_OPTION = key("item_option");
    public static final ResourceKey<Registry<com.orijua.mitofus.feature.equipment.SignatureDefinition>> SIGNATURE = key("signature");
    /** Who can have made a piece of equipment, and the trait of their work ({@code maker/<id>.json}). */
    public static final ResourceKey<Registry<com.orijua.mitofus.feature.equipment.MakerDefinition>> MAKER = key("maker");
    public static final ResourceKey<Registry<PlayerClassDefinition>> PLAYER_CLASS = key("player_class");
    public static final ResourceKey<Registry<JobDefinition>> JOB = key("job");
    /** How a job earns its own level ({@code job_xp/<job>.json}); a job without a file has none. */
    public static final ResourceKey<Registry<com.orijua.mitofus.core.config.JobXpBalance>> JOB_XP = key("job_xp");
    public static final ResourceKey<Registry<CombinationDefinition>> COMBINATION = key("combination");
    public static final ResourceKey<Registry<TitleDefinition>> TITLE = key("title");
    public static final ResourceKey<Registry<QuestDefinition>> QUEST = key("quest");
    public static final ResourceKey<Registry<RumorDefinition>> RUMOR = key("rumor");
    /** What an NPC says when its window opens ({@code dialogue/<npc>.json}). */
    public static final ResourceKey<Registry<com.orijua.mitofus.feature.dialogue.DialogueDefinition>> DIALOGUE = key("dialogue");
    public static final ResourceKey<Registry<TalentDefinition>> TALENT = key("talent");
    public static final ResourceKey<Registry<com.orijua.mitofus.core.config.MasteryBalance>> PROFESSION_MASTERY = key("profession_mastery");
    public static final ResourceKey<Registry<ElementTypeDefinition>> ELEMENT_TYPE = key("element_type");
    public static final ResourceKey<Registry<FormDefinition>> FORM = key("form");
    public static final ResourceKey<Registry<StatusDefinition>> STATUS = key("status");
    public static final ResourceKey<Registry<BonusLimit>> BONUS_LIMIT = key("bonus_limit");
    public static final ResourceKey<Registry<com.orijua.mitofus.feature.economy.WalletLimit>> WALLET_LIMIT = key("wallet_limit");

    // The tunable numbers of the economy: one file each, data/mitofus/mitofus/<name>/default.json (see BalanceData).
    public static final ResourceKey<Registry<TradeBalance>> TRADE = key("trade");
    public static final ResourceKey<Registry<OfferBalance>> OFFER = key("offer");
    public static final ResourceKey<Registry<StorageBalance>> STORAGE = key("storage");
    /** The plain good the general merchant buys for copper. */
    public static final ResourceKey<Registry<CommodityBalance>> COMMODITY = key("commodity");
    public static final ResourceKey<Registry<SmithShopBalance>> SMITH_SHOP = key("smith_shop");
    public static final ResourceKey<Registry<CoachBalance>> COACH = key("coach");
    public static final ResourceKey<Registry<GuideBalance>> GUIDE = key("guide");
    public static final ResourceKey<Registry<PortalBalance>> PORTAL = key("portal");
    // The tunable numbers of equipment, in the same way.
    public static final ResourceKey<Registry<EnhanceBalance>> ENHANCEMENT = key("enhancement");
    public static final ResourceKey<Registry<RarityBalance>> RARITY = key("rarity");
    /** What each rating gives the ordinary bow ({@code bow_rarity/default.json}). */
    public static final ResourceKey<Registry<BowRarityBalance>> BOW_RARITY = key("bow_rarity");
    /** What each rating gives the ordinary iron sword ({@code sword_rarity/default.json}). */
    public static final ResourceKey<Registry<SwordRarityBalance>> SWORD_RARITY = key("sword_rarity");
    public static final ResourceKey<Registry<EquipLevelBalance>> EQUIP_LEVEL = key("equip_level");
    public static final ResourceKey<Registry<AppraisalBalance>> APPRAISAL = key("appraisal");
    /** What forging by hand gives and the chance of a great success ({@code forging/default.json}). */
    public static final ResourceKey<Registry<ForgingBalance>> FORGING = key("forging");
    /** How the smelter heats, its extra ingots and its slag ({@code smelting/default.json}). */
    public static final ResourceKey<Registry<SmeltingBalance>> SMELTING = key("smelting");
    // The tunable numbers of the world, in the same way.
    public static final ResourceKey<Registry<MobBalance>> MOB = key("mob");
    public static final ResourceKey<Registry<StunBalance>> STUN = key("stun");
    public static final ResourceKey<Registry<ShieldBalance>> SHIELD = key("shield");
    public static final ResourceKey<Registry<OutsideBalance>> OUTSIDE = key("outside");
    /** The spotted trout: where it bites, how often and what it gives as food ({@code fishing/default.json}). */
    public static final ResourceKey<Registry<com.orijua.mitofus.core.config.FishingBalance>> FISHING = key("fishing");
    /** The cutting block: its woods, the rhythm of a cut and the odds of each grade ({@code woodcutting/default.json}). */
    public static final ResourceKey<Registry<com.orijua.mitofus.core.config.WoodcuttingBalance>> WOODCUTTING = key("woodcutting");
    /** What a farmer's crops are like: the odds of each grade and what it adds as food ({@code farming/default.json}). */
    public static final ResourceKey<Registry<com.orijua.mitofus.core.config.FarmingBalance>> FARMING = key("farming");
    /** The cooking pot: its stew, how it is cooked and the odds of each rank ({@code cooking/default.json}). */
    public static final ResourceKey<Registry<com.orijua.mitofus.core.config.CookingBalance>> COOKING = key("cooking");
    /** What the ordinary cloth garments give when worn ({@code tailoring/default.json}). */
    public static final ResourceKey<Registry<com.orijua.mitofus.core.config.TailoringBalance>> TAILORING = key("tailoring");
    /** How big the materials bag is ({@code materials_bag/default.json}). */
    public static final ResourceKey<Registry<com.orijua.mitofus.core.config.MaterialsBagBalance>> MATERIALS_BAG = key("materials_bag");
    /** Which element a hostile mob takes, by its biome or its type ({@code mob_type/default.json}). */
    public static final ResourceKey<Registry<com.orijua.mitofus.core.config.MobElementBalance>> MOB_TYPE = key("mob_type");
    /** The level range of hostile mobs inside Mitofus by biome ({@code biome_level/default.json}). */
    public static final ResourceKey<Registry<com.orijua.mitofus.core.config.BiomeLevelBalance>> BIOME_LEVEL = key("biome_level");
    /** When a player is warned about land above their level ({@code danger_notice/default.json}). */
    public static final ResourceKey<Registry<com.orijua.mitofus.core.config.DangerNoticeBalance>> DANGER_NOTICE = key("danger_notice");
    /** How often the sign of a surprise hit shows on one creature ({@code surprise_hit/default.json}). */
    public static final ResourceKey<Registry<com.orijua.mitofus.core.config.SurpriseHitBalance>> SURPRISE_HIT = key("surprise_hit");
    /** The numbers of the region mobs ({@code region_mob/default.json}). */
    public static final ResourceKey<Registry<com.orijua.mitofus.core.config.RegionMobBalance>> REGION_MOB = key("region_mob");
    /** La Tarasca's numbers ({@code tarasca/default.json}): its mechanic has its own fields, so it is not in {@code boss/}. */
    public static final ResourceKey<Registry<com.orijua.mitofus.core.config.TarascaBalance>> TARASCA = key("tarasca");
    /** The Cuélebre's numbers ({@code cuelebre/default.json}): a mechanic with its own fields too. */
    public static final ResourceKey<Registry<com.orijua.mitofus.core.config.CuelebreBalance>> CUELEBRE = key("cuelebre");
    /** The training dummy's rounds and profiles ({@code training_dummy/default.json}). */
    public static final ResourceKey<Registry<com.orijua.mitofus.core.config.TrainingBalance>> TRAINING_DUMMY = key("training_dummy");
    public static final ResourceKey<Registry<AltamiraBalance>> ALTAMIRA = key("altamira");
    /** Which common mobs warn before they strike, and for how long ({@code readable_attack/default.json}). */
    public static final ResourceKey<Registry<com.orijua.mitofus.core.config.ReadableAttackBalance>> READABLE_ATTACK = key("readable_attack");
    public static final ResourceKey<Registry<com.orijua.mitofus.core.config.CovadongaBalance>> COVADONGA = key("covadonga");
    /** One file per region boss, named after it ({@code boss/bone_lord.json}). */
    public static final ResourceKey<Registry<BossBalance>> BOSS = key("boss");
    /** What studying creatures unlocks and the bands of the danger mark ({@code bestiary/default.json}). */
    public static final ResourceKey<Registry<com.orijua.mitofus.core.config.BestiaryBalance>> BESTIARY = key("bestiary");
    /** What the bestiary tells about a species ({@code bestiary_entry/<id>.json}). */
    public static final ResourceKey<Registry<com.orijua.mitofus.feature.bestiary.BestiaryEntryDefinition>> BESTIARY_ENTRY = key("bestiary_entry");
    /** One file per accessory, named after it ({@code accessory/explorer_wristband.json}). */
    public static final ResourceKey<Registry<com.orijua.mitofus.core.config.ExplorerWristbandBalance>> ACCESSORY = key("accessory");
    public static final ResourceKey<Registry<ApprenticeBalance>> APPRENTICE = key("apprentice");
    public static final ResourceKey<Registry<ContestBalance>> STORY = key("story");
    // The tunable numbers of the RPG core (progression and mana, peaceful-mob XP, casting), in the same way.
    public static final ResourceKey<Registry<Balance>> PROGRESSION = key("progression");
    public static final ResourceKey<Registry<PassiveXpBalance>> PASSIVE_XP = key("passive_xp");
    /** What a heal, a block or a status is worth in form use XP. */
    public static final ResourceKey<Registry<FormXpBalance>> FORM_XP = key("form_xp");
    public static final ResourceKey<Registry<SkillBalance>> SKILL_CAST = key("skill_cast");
    /** How many uses the mastery of a skill takes ({@code skill_mastery/default.json}). */
    public static final ResourceKey<Registry<SkillMasteryBalance>> SKILL_MASTERY = key("skill_mastery");
    /** What the title "One Who Became a Legend" gives ({@code legend_title/default.json}). */
    public static final ResourceKey<Registry<LegendTitleBalance>> LEGEND_TITLE = key("legend_title");

    /** The milestone perks of a job, one file per job ({@code job_perk/blacksmith.json}). */
    public static final ResourceKey<Registry<JobPerkBalance>> JOB_PERK = key("job_perk");

    private ModDatapackRegistries() {
    }

    public static void register(DataPackRegistryEvent.NewRegistry event) {
        event.dataPackRegistry(SKILL, SkillDefinition.CODEC, SkillDefinition.CODEC);
        event.dataPackRegistry(PASSIVE, PassiveDefinition.CODEC, PassiveDefinition.CODEC);
        event.dataPackRegistry(ITEM_OPTION, ItemOptionDefinition.CODEC, ItemOptionDefinition.CODEC);
        event.dataPackRegistry(SIGNATURE, com.orijua.mitofus.feature.equipment.SignatureDefinition.CODEC,
                com.orijua.mitofus.feature.equipment.SignatureDefinition.CODEC);
        event.dataPackRegistry(MAKER, com.orijua.mitofus.feature.equipment.MakerDefinition.CODEC,
                com.orijua.mitofus.feature.equipment.MakerDefinition.CODEC);
        event.dataPackRegistry(PLAYER_CLASS, PlayerClassDefinition.CODEC, PlayerClassDefinition.CODEC);
        event.dataPackRegistry(JOB, JobDefinition.CODEC, JobDefinition.CODEC);
        event.dataPackRegistry(JOB_XP, com.orijua.mitofus.core.config.JobXpBalance.CODEC, com.orijua.mitofus.core.config.JobXpBalance.CODEC);
        event.dataPackRegistry(COMBINATION, CombinationDefinition.CODEC, CombinationDefinition.CODEC);
        event.dataPackRegistry(TITLE, TitleDefinition.CODEC, TitleDefinition.CODEC);
        event.dataPackRegistry(QUEST, QuestDefinition.CODEC, QuestDefinition.CODEC);
        event.dataPackRegistry(RUMOR, RumorDefinition.CODEC, RumorDefinition.CODEC);
        event.dataPackRegistry(DIALOGUE, com.orijua.mitofus.feature.dialogue.DialogueDefinition.CODEC,
                com.orijua.mitofus.feature.dialogue.DialogueDefinition.CODEC);
        event.dataPackRegistry(TALENT, TalentDefinition.CODEC, TalentDefinition.CODEC);
        event.dataPackRegistry(PROFESSION_MASTERY, com.orijua.mitofus.core.config.MasteryBalance.CODEC, com.orijua.mitofus.core.config.MasteryBalance.CODEC);
        event.dataPackRegistry(ELEMENT_TYPE, ElementTypeDefinition.CODEC, ElementTypeDefinition.CODEC);
        event.dataPackRegistry(FORM, FormDefinition.CODEC, FormDefinition.CODEC);
        event.dataPackRegistry(STATUS, StatusDefinition.CODEC, StatusDefinition.CODEC);
        event.dataPackRegistry(BONUS_LIMIT, BonusLimit.CODEC, BonusLimit.CODEC);
        event.dataPackRegistry(TRADE, TradeBalance.CODEC, TradeBalance.CODEC);
        event.dataPackRegistry(OFFER, OfferBalance.CODEC, OfferBalance.CODEC);
        event.dataPackRegistry(COMMODITY, CommodityBalance.CODEC, CommodityBalance.CODEC);
        event.dataPackRegistry(STORAGE, StorageBalance.CODEC, StorageBalance.CODEC);
        event.dataPackRegistry(SMITH_SHOP, SmithShopBalance.CODEC, SmithShopBalance.CODEC);
        event.dataPackRegistry(COACH, CoachBalance.CODEC, CoachBalance.CODEC);
        event.dataPackRegistry(GUIDE, GuideBalance.CODEC, GuideBalance.CODEC);
        event.dataPackRegistry(PORTAL, PortalBalance.CODEC, PortalBalance.CODEC);
        event.dataPackRegistry(ENHANCEMENT, EnhanceBalance.CODEC, EnhanceBalance.CODEC);
        event.dataPackRegistry(RARITY, RarityBalance.CODEC, RarityBalance.CODEC);
        event.dataPackRegistry(BOW_RARITY, BowRarityBalance.CODEC, BowRarityBalance.CODEC);
        event.dataPackRegistry(SWORD_RARITY, SwordRarityBalance.CODEC, SwordRarityBalance.CODEC);
        event.dataPackRegistry(EQUIP_LEVEL, EquipLevelBalance.CODEC, EquipLevelBalance.CODEC);
        event.dataPackRegistry(APPRAISAL, AppraisalBalance.CODEC, AppraisalBalance.CODEC);
        event.dataPackRegistry(FORGING, ForgingBalance.CODEC, ForgingBalance.CODEC);
        event.dataPackRegistry(SMELTING, SmeltingBalance.CODEC, SmeltingBalance.CODEC);
        event.dataPackRegistry(MOB, MobBalance.CODEC, MobBalance.CODEC);
        event.dataPackRegistry(STUN, StunBalance.CODEC, StunBalance.CODEC);
        event.dataPackRegistry(SHIELD, ShieldBalance.CODEC, ShieldBalance.CODEC);
        event.dataPackRegistry(OUTSIDE, OutsideBalance.CODEC, OutsideBalance.CODEC);
        event.dataPackRegistry(FISHING, com.orijua.mitofus.core.config.FishingBalance.CODEC, com.orijua.mitofus.core.config.FishingBalance.CODEC);
        event.dataPackRegistry(WOODCUTTING, com.orijua.mitofus.core.config.WoodcuttingBalance.CODEC, com.orijua.mitofus.core.config.WoodcuttingBalance.CODEC);
        event.dataPackRegistry(FARMING, com.orijua.mitofus.core.config.FarmingBalance.CODEC, com.orijua.mitofus.core.config.FarmingBalance.CODEC);
        event.dataPackRegistry(COOKING, com.orijua.mitofus.core.config.CookingBalance.CODEC, com.orijua.mitofus.core.config.CookingBalance.CODEC);
        event.dataPackRegistry(TAILORING, com.orijua.mitofus.core.config.TailoringBalance.CODEC, com.orijua.mitofus.core.config.TailoringBalance.CODEC);
        event.dataPackRegistry(MATERIALS_BAG, com.orijua.mitofus.core.config.MaterialsBagBalance.CODEC, com.orijua.mitofus.core.config.MaterialsBagBalance.CODEC);
        event.dataPackRegistry(MOB_TYPE, com.orijua.mitofus.core.config.MobElementBalance.CODEC, com.orijua.mitofus.core.config.MobElementBalance.CODEC);
        event.dataPackRegistry(BIOME_LEVEL, com.orijua.mitofus.core.config.BiomeLevelBalance.CODEC, com.orijua.mitofus.core.config.BiomeLevelBalance.CODEC);
        event.dataPackRegistry(DANGER_NOTICE, com.orijua.mitofus.core.config.DangerNoticeBalance.CODEC, com.orijua.mitofus.core.config.DangerNoticeBalance.CODEC);
        event.dataPackRegistry(SURPRISE_HIT, com.orijua.mitofus.core.config.SurpriseHitBalance.CODEC, com.orijua.mitofus.core.config.SurpriseHitBalance.CODEC);
        event.dataPackRegistry(REGION_MOB, com.orijua.mitofus.core.config.RegionMobBalance.CODEC, com.orijua.mitofus.core.config.RegionMobBalance.CODEC);
        event.dataPackRegistry(TARASCA, com.orijua.mitofus.core.config.TarascaBalance.CODEC, com.orijua.mitofus.core.config.TarascaBalance.CODEC);
        event.dataPackRegistry(CUELEBRE, com.orijua.mitofus.core.config.CuelebreBalance.CODEC, com.orijua.mitofus.core.config.CuelebreBalance.CODEC);
        event.dataPackRegistry(TRAINING_DUMMY, com.orijua.mitofus.core.config.TrainingBalance.CODEC, com.orijua.mitofus.core.config.TrainingBalance.CODEC);
        event.dataPackRegistry(ALTAMIRA, AltamiraBalance.CODEC, AltamiraBalance.CODEC);
        event.dataPackRegistry(ACCESSORY, com.orijua.mitofus.core.config.ExplorerWristbandBalance.CODEC,
                com.orijua.mitofus.core.config.ExplorerWristbandBalance.CODEC);
        event.dataPackRegistry(READABLE_ATTACK, com.orijua.mitofus.core.config.ReadableAttackBalance.CODEC,
                com.orijua.mitofus.core.config.ReadableAttackBalance.CODEC);
        event.dataPackRegistry(COVADONGA, com.orijua.mitofus.core.config.CovadongaBalance.CODEC, com.orijua.mitofus.core.config.CovadongaBalance.CODEC);
        event.dataPackRegistry(BOSS, BossBalance.CODEC, BossBalance.CODEC);
        event.dataPackRegistry(BESTIARY, com.orijua.mitofus.core.config.BestiaryBalance.CODEC, com.orijua.mitofus.core.config.BestiaryBalance.CODEC);
        event.dataPackRegistry(BESTIARY_ENTRY, com.orijua.mitofus.feature.bestiary.BestiaryEntryDefinition.CODEC,
                com.orijua.mitofus.feature.bestiary.BestiaryEntryDefinition.CODEC);
        event.dataPackRegistry(APPRENTICE, ApprenticeBalance.CODEC, ApprenticeBalance.CODEC);
        event.dataPackRegistry(STORY, ContestBalance.CODEC, ContestBalance.CODEC);
        event.dataPackRegistry(PROGRESSION, Balance.CODEC, Balance.CODEC);
        event.dataPackRegistry(PASSIVE_XP, PassiveXpBalance.CODEC, PassiveXpBalance.CODEC);
        event.dataPackRegistry(FORM_XP, FormXpBalance.CODEC, FormXpBalance.CODEC);
        event.dataPackRegistry(SKILL_CAST, SkillBalance.CODEC, SkillBalance.CODEC);
        event.dataPackRegistry(SKILL_MASTERY, SkillMasteryBalance.CODEC, SkillMasteryBalance.CODEC);
        event.dataPackRegistry(LEGEND_TITLE, LegendTitleBalance.CODEC, LegendTitleBalance.CODEC);
        event.dataPackRegistry(JOB_PERK, JobPerkBalance.CODEC, JobPerkBalance.CODEC);
        // The limit is only read by the server: it is not sent to the clients.
        event.dataPackRegistry(WALLET_LIMIT, com.orijua.mitofus.feature.economy.WalletLimit.CODEC);
    }

    private static <T> ResourceKey<Registry<T>> key(String name) {
        return ResourceKey.createRegistryKey(Mitofus.id(name));
    }
}
