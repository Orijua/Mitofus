package com.orijua.mitofus.core.registry;

import com.orijua.mitofus.feature.bag.MaterialsBag;
import com.orijua.mitofus.feature.guide.GuideState;
import com.mojang.serialization.Codec;
import com.orijua.mitofus.Mitofus;
import com.orijua.mitofus.core.save.PreservedAttachments;
import com.orijua.mitofus.core.save.SaveMigrations;
import com.orijua.mitofus.feature.vrhelmet.VrHelmetState;
import com.orijua.mitofus.feature.storage.Storage;
import com.orijua.mitofus.feature.equipment.RarityPity;
import com.orijua.mitofus.feature.form.PlayerForms;
import net.minecraft.nbt.CompoundTag;
import com.orijua.mitofus.feature.economy.OfferBought;
import com.orijua.mitofus.feature.economy.Purse;
import com.orijua.mitofus.feature.economy.TradeSaturation;
import com.orijua.mitofus.feature.view.LearnedToday;
import com.orijua.mitofus.feature.mob.MobLevel;
import com.orijua.mitofus.feature.npc.WorkshopEntry;
import com.orijua.mitofus.feature.progression.PlayerClasses;
import com.orijua.mitofus.feature.progression.PlayerIdentity;
import com.orijua.mitofus.feature.progression.PlayerProfessions;
import com.orijua.mitofus.feature.progression.PlayerStats;
import com.orijua.mitofus.feature.progression.XpRate;
import com.orijua.mitofus.feature.quest.PlayerQuests;
import com.orijua.mitofus.feature.quest.goal.PlayerCounters;
import com.orijua.mitofus.feature.skill.PlayerSkills;
import com.orijua.mitofus.feature.skill.SkillMastery;
import com.orijua.mitofus.feature.eibar.ContestState;
import io.netty.buffer.ByteBuf;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

import java.util.List;
import com.orijua.mitofus.feature.effect.PassiveOverrides;
import java.util.UUID;
import java.util.function.Predicate;
import java.util.function.Supplier;

/**
 * Per-player state, one attachment per system. Saved with the player and synced to its owner
 * on every {@code setData}, so client screens just read them.
 */
public final class ModAttachments {
    public static final DeferredRegister<AttachmentType<?>> ATTACHMENT_TYPES =
            DeferredRegister.create(NeoForgeRegistries.ATTACHMENT_TYPES, Mitofus.MODID);

    public static final Supplier<AttachmentType<PlayerStats>> PLAYER_STATS =
            playerData("player_stats", () -> PlayerStats.starting(com.orijua.mitofus.core.config.Balance.current()), PlayerStats.CODEC, PlayerStats.STREAM_CODEC, true);

    public static final Supplier<AttachmentType<PlayerSkills>> PLAYER_SKILLS =
            playerData("player_skills", () -> PlayerSkills.EMPTY, PlayerSkills.CODEC, PlayerSkills.STREAM_CODEC, true);

    /** Successful uses of each skill, for its mastery level (see skill.MasteryRules). Synced to its owner, kept on death. */
    public static final Supplier<AttachmentType<SkillMastery>> SKILL_MASTERY =
            playerData("skill_mastery", () -> SkillMastery.EMPTY, SkillMastery.CODEC, SkillMastery.STREAM_CODEC, true);

    /** Class passives given or taken away by {@code /mitofus give passive}. Empty in normal play; synced, kept on death, cleared by {@link #resetAll}. */
    public static final Supplier<AttachmentType<PassiveOverrides>> PASSIVE_OVERRIDES =
            playerData("passive_overrides", () -> PassiveOverrides.EMPTY, PassiveOverrides.CODEC, PassiveOverrides.STREAM_CODEC, true);

    public static final Supplier<AttachmentType<Float>> MANA =
            playerData("mana", () -> 20.0f, Codec.FLOAT, ByteBufCodecs.FLOAT, false);

    /**
     * How saturated each category and rating of equipment is for the player's sales (see economy.TradeService). One
     * value for the player, not swapped with the characters and outside their vault; synced to its owner (the Trade
     * tab shows the prices), kept on death and cleared by {@link #resetAll}.
     */
    public static final Supplier<AttachmentType<TradeSaturation>> TRADE_SATURATION =
            playerData("trade_saturation", () -> TradeSaturation.EMPTY, TradeSaturation.CODEC, TradeSaturation.STREAM_CODEC, true);

    public static final Supplier<AttachmentType<PlayerIdentity>> PLAYER_IDENTITY =
            playerData("player_identity", () -> PlayerIdentity.DEFAULT, PlayerIdentity.CODEC, PlayerIdentity.STREAM_CODEC, true);

    /** The classes in the player's slots (each with its level and grade). Synced to its owner, kept on death, cleared by {@link #resetAll}. */
    public static final Supplier<AttachmentType<PlayerClasses>> PLAYER_CLASSES =
            playerData("player_classes", () -> PlayerClasses.DEFAULT, PlayerClasses.CODEC, PlayerClasses.STREAM_CODEC, true);

    /**
     * The XP earned in each profession, the masteries and the legendary forms (see progression.ProfessionService). Synced to its owner,
     * kept on death, cleared by {@link #resetAll}.
     */
    public static final Supplier<AttachmentType<PlayerProfessions>> PLAYER_PROFESSIONS =
            playerData("player_professions", () -> PlayerProfessions.EMPTY, PlayerProfessions.CODEC, PlayerProfessions.STREAM_CODEC, true);

    /** The fish the player has caught with a rod and where (see fishing.FishingService). Synced to its owner, kept on death, cleared by {@link #resetAll}. */
    public static final Supplier<AttachmentType<com.orijua.mitofus.feature.fishing.PlayerCatchLog>> CATCH_LOG =
            playerData("catch_log", () -> com.orijua.mitofus.feature.fishing.PlayerCatchLog.EMPTY,
                    com.orijua.mitofus.feature.fishing.PlayerCatchLog.CODEC, com.orijua.mitofus.feature.fishing.PlayerCatchLog.STREAM_CODEC, true);

    /** The uses of each form, the grade-quest forms granted and the one equipped form (see form.FormService). Synced to its owner, kept on death, cleared by {@link #resetAll}. */
    public static final Supplier<AttachmentType<PlayerForms>> PLAYER_FORMS =
            playerData("player_forms", () -> PlayerForms.EMPTY, PlayerForms.CODEC, PlayerForms.STREAM_CODEC, true);

    /**
     * The element and aura step of the equipped form, for every player who sees this one (the aura and the body layer).
     * {@link com.orijua.mitofus.feature.form.FormLooks} rebuilds it from {@link #PLAYER_FORMS} on login, respawn and
     * dimension change, so it is not kept on death.
     */
    public static final Supplier<AttachmentType<com.orijua.mitofus.feature.form.FormLook>> FORM_LOOK = ATTACHMENT_TYPES.register("form_look",
            () -> AttachmentType.builder(() -> com.orijua.mitofus.feature.form.FormLook.NONE)
                    .serialize(com.orijua.mitofus.feature.form.FormLook.CODEC)
                    .sync((holder, to) -> true, com.orijua.mitofus.feature.form.FormLook.STREAM_CODEC)
                    .build());

    /**
     * A boss's element and phase, for every player who sees it (its elemental aura). {@link com.orijua.mitofus.feature.mob.BossLooks}
     * keeps it in step from the boss itself, so what is saved is only rebuilt.
     */
    public static final Supplier<AttachmentType<com.orijua.mitofus.feature.mob.BossLook>> BOSS_LOOK = ATTACHMENT_TYPES.register("boss_look",
            () -> AttachmentType.builder(() -> com.orijua.mitofus.feature.mob.BossLook.NONE)
                    .serialize(com.orijua.mitofus.feature.mob.BossLook.CODEC)
                    .sync((holder, to) -> true, com.orijua.mitofus.feature.mob.BossLook.STREAM_CODEC)
                    .build());

    public static final Supplier<AttachmentType<PlayerCounters>> PLAYER_COUNTERS =
            playerData("player_counters", () -> PlayerCounters.EMPTY, PlayerCounters.CODEC, PlayerCounters.STREAM_CODEC, true);

    public static final Supplier<AttachmentType<PlayerQuests>> PLAYER_QUESTS =
            playerData("player_quests", () -> PlayerQuests.EMPTY, PlayerQuests.CODEC, PlayerQuests.STREAM_CODEC, true);

    /** The apprentice blacksmiths a player has hired (their UUIDs), to know how many more they may hire. */
    public static final Supplier<AttachmentType<List<UUID>>> APPRENTICES =
            playerData("apprentices", List::of, UUIDUtil.CODEC.listOf(), ByteBufCodecs.fromCodec(UUIDUtil.CODEC.listOf()), true);

    /** The talents and legendary status a player has earned in each final class (see feature.combination.LegendService). */
    public static final Supplier<AttachmentType<com.orijua.mitofus.feature.combination.PlayerLegends>> PLAYER_LEGENDS =
            playerData("player_legends", () -> com.orijua.mitofus.feature.combination.PlayerLegends.EMPTY,
                    com.orijua.mitofus.feature.combination.PlayerLegends.CODEC, com.orijua.mitofus.feature.combination.PlayerLegends.STREAM_CODEC, true);

    /** Iron earned today from apprentice pieces, against the daily limit (#113). */
    public static final Supplier<AttachmentType<com.orijua.mitofus.feature.economy.ApprenticeSales>> APPRENTICE_SALES =
            playerData("apprentice_sales", () -> com.orijua.mitofus.feature.economy.ApprenticeSales.EMPTY,
                    com.orijua.mitofus.feature.economy.ApprenticeSales.CODEC, com.orijua.mitofus.feature.economy.ApprenticeSales.STREAM_CODEC, true);

    /**
     * The plain goods sold to the general merchant today, against the daily limit (see economy.CommodityService). Server-only (the
     * merchant's window carries what is left), one for the character, kept on death and cleared by {@link #resetAll}.
     */
    public static final Supplier<AttachmentType<com.orijua.mitofus.feature.economy.CommoditySales>> COMMODITY_SALES =
            serverData("commodity_sales", () -> com.orijua.mitofus.feature.economy.CommoditySales.EMPTY,
                    com.orijua.mitofus.feature.economy.CommoditySales.CODEC);

    /** What the Workshop tab shows of each apprentice (see npc.Workshop). */
    public static final Supplier<AttachmentType<List<WorkshopEntry>>> WORKSHOP =
            playerData("workshop", List::of, WorkshopEntry.CODEC.listOf(), ByteBufCodecs.fromCodec(WorkshopEntry.CODEC.listOf()), true);

    /** View (Perspicacia): not allocated, it grows by observing (see view.Observation). */
    public static final Supplier<AttachmentType<Integer>> VIEW =
            playerData("view", () -> 0, Codec.INT, ByteBufCodecs.VAR_INT, true);

    /** Targets the player already learned from today (see view.Observation). Server-only: the client never reads it. */
    public static final Supplier<AttachmentType<LearnedToday>> VIEW_LEARNED =
            serverData("view_learned", () -> LearnedToday.EMPTY, LearnedToday.CODEC);

    /** The name of {@link #BESTIARY} among the saved attachments (see save.PreservedAttachments). */
    public static final String BESTIARY_NAME = "bestiary";

    /** The species the player studied and the elements seen on them (see bestiary.Bestiary). Synced to its owner only, kept on death. */
    public static final Supplier<AttachmentType<com.orijua.mitofus.feature.bestiary.PlayerBestiary>> BESTIARY =
            playerData(BESTIARY_NAME, () -> com.orijua.mitofus.feature.bestiary.PlayerBestiary.EMPTY,
                    com.orijua.mitofus.feature.bestiary.PlayerBestiary.CODEC, com.orijua.mitofus.feature.bestiary.PlayerBestiary.STREAM_CODEC, true);

    /** The villagers whose talent the player has found with Talent Search, for life (see view.TalentSearch). Server-only. */
    public static final Supplier<AttachmentType<List<UUID>>> TALENTS_FOUND =
            serverData("talents_found", List::of, UUIDUtil.CODEC.listOf());

    /** The rumors the player has heard from NPCs, oldest first (the Journal's Rumors section; see rumor.Rumors). */
    public static final Supplier<AttachmentType<List<ResourceLocation>>> HEARD_RUMORS =
            playerData("heard_rumors", List::of, ResourceLocation.CODEC.listOf(), ByteBufCodecs.fromCodec(ResourceLocation.CODEC.listOf()), true);

    /** The production contest against Mencia in Eibar (see eibar.VelascoContest). */
    public static final Supplier<AttachmentType<ContestState>> VELASCO_CONTEST =
            playerData("velasco_contest", () -> ContestState.NONE, ContestState.CODEC, ContestState.STREAM_CODEC, true);

    /** The VR helmet: where the player's body is while they are in Mitofus and where they last disconnected there. Server-only. */
    public static final Supplier<AttachmentType<VrHelmetState>> VR_HELMET =
            serverData("vrhelmet", () -> VrHelmetState.EMPTY, VrHelmetState.CODEC);

    /** The player's gold, iron and copper in Mitofus as one balance (no coin items needed). Kept at death. */
    public static final Supplier<AttachmentType<Purse>> PURSE =
            playerData("purse", () -> Purse.EMPTY, Purse.CODEC, Purse.STREAM_CODEC, true);

    /** The character's storage (opened with the storekeeper): rows, registration number and items. Server-only. */
    public static final Supplier<AttachmentType<Storage>> STORAGE =
            serverData("storage", () -> Storage.NONE, Storage.CODEC);

    /**
     * What the character keeps in the materials bags, by color (see bag.SavedBag). Kept on death and synced to its
     * owner for the item's preview, but never while its save could not be read in full: having it tells the client it is the real one.
     */
    public static final Supplier<AttachmentType<MaterialsBag>> MATERIALS_BAG =
            playerData("materials_bag", () -> MaterialsBag.EMPTY, MaterialsBag.CODEC, MaterialsBag.STREAM_CODEC, true,
                    owner -> !PreservedAttachments.unresolved(owner, "materials_bag"));

    /** How many forges and finds in a row gave less than Epic (the anti-bad-luck bonus, see equipment.RarityPity). Saved and kept on death, never synced. */
    public static final Supplier<AttachmentType<RarityPity>> RARITY_PITY =
            serverData("rarity_pity", () -> RarityPity.EMPTY, RarityPity.CODEC);

    /**
     * The original of every attachment this build could not read, or read only in part (see save.PreservedAttachments),
     * keyed by attachment name. Saved with the player, kept on death, never synced and NOT cleared by {@link #resetAll}.
     */
    public static final Supplier<AttachmentType<CompoundTag>> UNREADABLE = ATTACHMENT_TYPES.register("unreadable_attachments",
            () -> AttachmentType.builder(() -> new CompoundTag())
                    .serialize(PreservedAttachments.recordSerializer()).copyOnDeath().build());

    /**
     * The level XP the player earned in their last minutes played in Mitofus, for the XP per hour (see
     * progression.XpRateService). Saved, synced to its owner for the screens, kept on death and cleared by {@link #resetAll}.
     */
    public static final Supplier<AttachmentType<XpRate>> XP_RATE =
            playerData("xp_rate", () -> XpRate.EMPTY, XpRate.CODEC, XpRate.STREAM_CODEC, true);

    /** Whether the player was already welcomed (see guide.FirstStepsGuide); the id is from when a helmet came with it. Server-only, kept on death. */
    public static final Supplier<AttachmentType<Boolean>> WELCOMED =
            serverData("starter_vrhelmet_given", () -> false, Codec.BOOL);

    /** Where the player is in the first-steps guide (see guide.FirstStepsGuide). Server-only, kept on death. */
    public static final Supplier<AttachmentType<GuideState>> GUIDE =
            serverData("guide", () -> GuideState.NEW, GuideState.CODEC);

    /**
     * The pieces of the daily offer the player already bought today (see economy.OfferShop): one unit per
     * piece, player and day. Server-only (the offer state carries it to the shop tab), outside the character vault,
     * kept on death and cleared by {@link #resetAll}.
     */
    public static final Supplier<AttachmentType<OfferBought>> OFFER_BOUGHT =
            serverData("offer_bought", () -> OfferBought.EMPTY, OfferBought.CODEC);

    /**
     * The version of the mod's saved data this player was last saved with (see save.SaveMigrations). Server-only, kept
     * on death and NOT cleared by {@link #resetAll}: after a reset the data is the current version's defaults.
     */
    public static final Supplier<AttachmentType<Integer>> SAVE_VERSION =
            serverData("save_version", () -> SaveMigrations.BASELINE, Codec.INT);

    /** On mobs (not players): true if it came from a spawner. Saved with the mob, never synced. */
    public static final Supplier<AttachmentType<Boolean>> FROM_SPAWNER = ATTACHMENT_TYPES.register("from_spawner",
            () -> AttachmentType.builder(() -> false).serialize(Codec.BOOL).build());

    /** On hostile mobs: level and elite flag. Saved with the mob and synced to every client that sees it (for the name tag). */
    public static final Supplier<AttachmentType<MobLevel>> MOB_LEVEL = ATTACHMENT_TYPES.register("mob_level",
            () -> AttachmentType.builder(() -> MobLevel.NONE).serialize(MobLevel.CODEC).sync(MobLevel.STREAM_CODEC).build());

    private ModAttachments() {
    }

    /** Back to defaults for every system (used by /mitofus reset all). */
    public static void resetAll(Player player) {
        ATTACHMENT_TYPES.getEntries().stream()
                .filter(type -> type.get() != SAVE_VERSION.get() && type.get() != UNREADABLE.get())
                .forEach(type -> player.removeData(type.get()));
    }

    /** Saved with the player and kept on death, but never synced: state only the server needs. */
    private static <T> Supplier<AttachmentType<T>> serverData(String name, Supplier<T> defaultValue, Codec<T> codec) {
        Supplier<AttachmentType<T>> type = ATTACHMENT_TYPES.register(name, () -> AttachmentType.builder(defaultValue)
                .serialize(PreservedAttachments.serializer(name, codec))
                .copyOnDeath()
                .build());
        PreservedAttachments.track(name, type, codec, defaultValue);
        return type;
    }

    private static <T> Supplier<AttachmentType<T>> playerData(String name, Supplier<T> defaultValue, Codec<T> codec,
                                                             StreamCodec<ByteBuf, T> streamCodec, boolean keepOnDeath) {
        return playerData(name, defaultValue, codec, streamCodec, keepOnDeath, owner -> true);
    }

    /** The same, sent to its owner only while {@code ready}. */
    private static <T> Supplier<AttachmentType<T>> playerData(String name, Supplier<T> defaultValue, Codec<T> codec,
                                                             StreamCodec<ByteBuf, T> streamCodec, boolean keepOnDeath,
                                                             Predicate<ServerPlayer> ready) {
        Supplier<AttachmentType<T>> type = ATTACHMENT_TYPES.register(name, () -> {
            AttachmentType.Builder<T> builder = AttachmentType.builder(defaultValue)
                    .serialize(PreservedAttachments.serializer(name, codec))
                    .sync((holder, to) -> holder == to && ready.test(to), streamCodec);
            if (keepOnDeath) {
                builder.copyOnDeath();
            }
            return builder.build();
        });
        PreservedAttachments.track(name, type, codec, defaultValue);
        return type;
    }
}
