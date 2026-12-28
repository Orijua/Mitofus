package com.orijua.mitofus.core.registry;

import com.orijua.mitofus.core.config.GuideBalance;
import com.orijua.mitofus.core.config.PortalBalance;
import com.orijua.mitofus.core.config.BalanceData;
import com.orijua.mitofus.core.config.AppraisalBalance;
import com.orijua.mitofus.core.config.ApprenticeBalance;
import com.orijua.mitofus.core.config.Balance;
import com.orijua.mitofus.core.config.ContestBalance;
import com.orijua.mitofus.core.config.PassiveXpBalance;
import com.orijua.mitofus.core.config.ShieldBalance;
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
import com.orijua.mitofus.core.config.SmithShopBalance;
import com.orijua.mitofus.core.config.StorageBalance;
import com.orijua.mitofus.core.config.TradeBalance;
import com.google.gson.JsonElement;
import com.google.gson.JsonNull;
import com.google.gson.JsonParser;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.DynamicOps;
import com.mojang.serialization.JsonOps;
import com.orijua.mitofus.Mitofus;
import com.orijua.mitofus.core.network.DefinitionsReloadPayload;
import com.orijua.mitofus.feature.effect.PassiveDefinition;
import com.orijua.mitofus.feature.progression.ProgressionService;
import com.orijua.mitofus.feature.skill.SkillDefinition;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.Registry;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.FileToIdConverter;
import net.minecraft.resources.RegistryOps;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimplePreparableReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.conditions.ConditionalOps;
import net.neoforged.neoforge.common.conditions.ICondition;
import net.neoforged.neoforge.event.AddReloadListenerEvent;
import net.neoforged.neoforge.event.OnDatapackSyncEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.network.PacketDistributor;

import java.io.Reader;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Makes {@code /reload} work for the skill and passive definitions. Minecraft loads datapack registries once per world
 * ({@code /reload} leaves them as they were), so a changed, added or removed JSON would only show after reopening the world.
 * This reads those two folders again on every reload into {@link DefinitionOverlay}, sends the result to the clients, and
 * re-applies what is derived from it (attribute passives, the mana ceiling). Learned skills, mastery and slots are never touched:
 * a skill whose JSON was removed stays learned and simply cannot be cast until it is defined again.
 */
public final class ReloadableDefinitions {
    /** A {@code required} kind has one entry that must always exist (the balance files): if a reload lacks it, the last good one stays. */
    private record Kind<T>(ResourceKey<Registry<T>> key, Codec<T> codec, boolean required) {
        Kind(ResourceKey<Registry<T>> key, Codec<T> codec) {
            this(key, codec, false);
        }

    }

    private static final List<Kind<?>> KINDS = List.of(
            new Kind<>(ModDatapackRegistries.SKILL, SkillDefinition.CODEC),
            new Kind<>(ModDatapackRegistries.PASSIVE, PassiveDefinition.CODEC),
            new Kind<>(ModDatapackRegistries.JOB_XP, com.orijua.mitofus.core.config.JobXpBalance.CODEC),
            new Kind<>(ModDatapackRegistries.TRADE, TradeBalance.CODEC, true),
            new Kind<>(ModDatapackRegistries.OFFER, OfferBalance.CODEC, true),
            new Kind<>(ModDatapackRegistries.COMMODITY, com.orijua.mitofus.core.config.CommodityBalance.CODEC, true),
            new Kind<>(ModDatapackRegistries.STORAGE, StorageBalance.CODEC, true),
            new Kind<>(ModDatapackRegistries.SMITH_SHOP, SmithShopBalance.CODEC, true),
            new Kind<>(ModDatapackRegistries.COACH, CoachBalance.CODEC, true),
            new Kind<>(ModDatapackRegistries.GUIDE, GuideBalance.CODEC, true),
            new Kind<>(ModDatapackRegistries.PORTAL, PortalBalance.CODEC, true),
            new Kind<>(ModDatapackRegistries.ENHANCEMENT, EnhanceBalance.CODEC, true),
            new Kind<>(ModDatapackRegistries.RARITY, RarityBalance.CODEC, true),
            new Kind<>(ModDatapackRegistries.BOW_RARITY, BowRarityBalance.CODEC, true),
            new Kind<>(ModDatapackRegistries.SWORD_RARITY, SwordRarityBalance.CODEC, true),
            new Kind<>(ModDatapackRegistries.EQUIP_LEVEL, EquipLevelBalance.CODEC, true),
            new Kind<>(ModDatapackRegistries.APPRAISAL, AppraisalBalance.CODEC, true),
            new Kind<>(ModDatapackRegistries.FORGING, ForgingBalance.CODEC, true),
            new Kind<>(ModDatapackRegistries.SMELTING, SmeltingBalance.CODEC, true),
            new Kind<>(ModDatapackRegistries.MOB, MobBalance.CODEC, true),
            new Kind<>(ModDatapackRegistries.STUN, StunBalance.CODEC, true),
            new Kind<>(ModDatapackRegistries.SHIELD, ShieldBalance.CODEC, true),
            new Kind<>(ModDatapackRegistries.OUTSIDE, OutsideBalance.CODEC, true),
            new Kind<>(ModDatapackRegistries.PROFESSION_MASTERY, com.orijua.mitofus.core.config.MasteryBalance.CODEC, true),
            new Kind<>(ModDatapackRegistries.FISHING, com.orijua.mitofus.core.config.FishingBalance.CODEC, true),
            new Kind<>(ModDatapackRegistries.WOODCUTTING, com.orijua.mitofus.core.config.WoodcuttingBalance.CODEC, true),
            new Kind<>(ModDatapackRegistries.FARMING, com.orijua.mitofus.core.config.FarmingBalance.CODEC, true),
            new Kind<>(ModDatapackRegistries.COOKING, com.orijua.mitofus.core.config.CookingBalance.CODEC, true),
            new Kind<>(ModDatapackRegistries.TAILORING, com.orijua.mitofus.core.config.TailoringBalance.CODEC, true),
            new Kind<>(ModDatapackRegistries.MATERIALS_BAG, com.orijua.mitofus.core.config.MaterialsBagBalance.CODEC, true),
            new Kind<>(ModDatapackRegistries.MOB_TYPE, com.orijua.mitofus.core.config.MobElementBalance.CODEC, true),
            new Kind<>(ModDatapackRegistries.BIOME_LEVEL, com.orijua.mitofus.core.config.BiomeLevelBalance.CODEC, true),
            new Kind<>(ModDatapackRegistries.DANGER_NOTICE, com.orijua.mitofus.core.config.DangerNoticeBalance.CODEC, true),
            new Kind<>(ModDatapackRegistries.SURPRISE_HIT, com.orijua.mitofus.core.config.SurpriseHitBalance.CODEC, true),
            new Kind<>(ModDatapackRegistries.REGION_MOB, com.orijua.mitofus.core.config.RegionMobBalance.CODEC, true),
            new Kind<>(ModDatapackRegistries.TARASCA, com.orijua.mitofus.core.config.TarascaBalance.CODEC, true),
            new Kind<>(ModDatapackRegistries.CUELEBRE, com.orijua.mitofus.core.config.CuelebreBalance.CODEC, true),
            new Kind<>(ModDatapackRegistries.TRAINING_DUMMY, com.orijua.mitofus.core.config.TrainingBalance.CODEC, true),
            new Kind<>(ModDatapackRegistries.ALTAMIRA, AltamiraBalance.CODEC, true),
            new Kind<>(ModDatapackRegistries.READABLE_ATTACK, com.orijua.mitofus.core.config.ReadableAttackBalance.CODEC, true),
            new Kind<>(ModDatapackRegistries.COVADONGA, com.orijua.mitofus.core.config.CovadongaBalance.CODEC, true),
            new Kind<>(ModDatapackRegistries.BOSS, BossBalance.CODEC),
            new Kind<>(ModDatapackRegistries.BESTIARY, com.orijua.mitofus.core.config.BestiaryBalance.CODEC, true),
            new Kind<>(ModDatapackRegistries.BESTIARY_ENTRY, com.orijua.mitofus.feature.bestiary.BestiaryEntryDefinition.CODEC),
            new Kind<>(ModDatapackRegistries.ACCESSORY, com.orijua.mitofus.core.config.ExplorerWristbandBalance.CODEC),
            new Kind<>(ModDatapackRegistries.APPRENTICE, ApprenticeBalance.CODEC, true),
            new Kind<>(ModDatapackRegistries.STORY, ContestBalance.CODEC, true),
            new Kind<>(ModDatapackRegistries.PROGRESSION, Balance.CODEC, true),
            new Kind<>(ModDatapackRegistries.PASSIVE_XP, PassiveXpBalance.CODEC, true),
            new Kind<>(ModDatapackRegistries.FORM_XP, com.orijua.mitofus.core.config.FormXpBalance.CODEC, true),
            new Kind<>(ModDatapackRegistries.SKILL_CAST, SkillBalance.CODEC, true),
            new Kind<>(ModDatapackRegistries.SKILL_MASTERY, SkillMasteryBalance.CODEC, true),
            new Kind<>(ModDatapackRegistries.LEGEND_TITLE, LegendTitleBalance.CODEC, true),
            new Kind<>(ModDatapackRegistries.JOB_PERK, com.orijua.mitofus.core.config.JobPerkBalance.CODEC));

    private ReloadableDefinitions() {
    }

    public static void register(IEventBus gameBus) {
        gameBus.addListener(ReloadableDefinitions::onAddListener);
        gameBus.addListener(ReloadableDefinitions::onDatapackSync);
        gameBus.addListener((ServerStoppedEvent event) -> DefinitionOverlay.clearServer());
    }

    private static void onAddListener(AddReloadListenerEvent event) {
        RegistryAccess access = event.getRegistryAccess();
        event.addListener(new SimplePreparableReloadListener<Map<ResourceKey<?>, Map<ResourceLocation, JsonElement>>>() {
            @Override
            protected Map<ResourceKey<?>, Map<ResourceLocation, JsonElement>> prepare(ResourceManager manager, ProfilerFiller profiler) {
                return read(manager);
            }

            @Override
            protected void apply(Map<ResourceKey<?>, Map<ResourceLocation, JsonElement>> files, ResourceManager manager, ProfilerFiller profiler) {
                stage(files, access);
            }
        });
    }

    /** The JSON of every reloadable registry, the top datapack winning where several define the same id. */
    public static Map<ResourceKey<?>, Map<ResourceLocation, JsonElement>> read(ResourceManager manager) {
        Map<ResourceKey<?>, Map<ResourceLocation, JsonElement>> result = new HashMap<>();
        for (Kind<?> kind : KINDS) {
            Map<ResourceLocation, JsonElement> files = new HashMap<>();
            FileToIdConverter converter = FileToIdConverter.json(Registries.elementsDirPath(kind.key()));
            for (Map.Entry<ResourceLocation, Resource> entry : converter.listMatchingResources(manager).entrySet()) {
                ResourceLocation id = converter.fileToId(entry.getKey());
                try (Reader reader = entry.getValue().openAsReader()) {
                    files.put(id, JsonParser.parseReader(reader));
                } catch (Exception e) {
                    // The file is there but unusable. JSON null keeps its id in the set, so decoding rejects it and the last good definition
                    // stays, instead of the id looking deleted.
                    Mitofus.LOGGER.error("Could not read {} from {}: {}", id, entry.getKey(), e.getMessage());
                    files.put(id, JsonNull.INSTANCE);
                }
            }
            result.put(kind.key(), files);
        }
        return result;
    }

    /** The definitions of a reload that has been read but is not in force yet (see {@link #onDatapackSync}). */
    private static volatile Map<ResourceKey<?>, Map<ResourceLocation, Object>> staged;

    /**
     * Decodes the files of a reload and holds the result. It only takes effect once the whole reload has succeeded, so a failing
     * listener elsewhere cannot leave the server on new definitions that the clients never received.
     */
    public static void stage(Map<ResourceKey<?>, Map<ResourceLocation, JsonElement>> files, RegistryAccess access) {
        staged = decode(files, new ConditionalOps<>(RegistryOps.create(JsonOps.INSTANCE, access), ICondition.IContext.TAGS_INVALID), access);
    }

    /** Puts the staged definitions in force. Returns whether there were any. */
    private static boolean publishStaged() {
        Map<ResourceKey<?>, Map<ResourceLocation, Object>> ready = staged;
        staged = null;
        if (ready == null) {
            return false;
        }
        DefinitionOverlay.setServer(ready);
        return true;
    }

    /** Stages and publishes at once, for tests that stand in for a whole successful reload. */
    public static void apply(Map<ResourceKey<?>, Map<ResourceLocation, JsonElement>> files, RegistryAccess access) {
        stage(files, access);
        publishStaged();
    }

    /**
     * Turns the JSON into definitions. A file that does not parse is reported and the definition the server had until now (if
     * any) stays in place, so one typo during an edit cannot take a skill away from players.
     */
    static Map<ResourceKey<?>, Map<ResourceLocation, Object>> decode(Map<ResourceKey<?>, Map<ResourceLocation, JsonElement>> files,
                                                                      DynamicOps<JsonElement> ops, RegistryAccess access) {
        Map<ResourceKey<?>, Map<ResourceLocation, Object>> result = new HashMap<>();
        for (Kind<?> kind : KINDS) {
            result.put(kind.key(), decodeKind(kind, files.getOrDefault(kind.key(), Map.of()), ops, access));
        }
        return result;
    }

    private static <T> Map<ResourceLocation, Object> decodeKind(Kind<T> kind, Map<ResourceLocation, JsonElement> files,
                                                                DynamicOps<JsonElement> ops, RegistryAccess access) {
        Map<ResourceLocation, Object> definitions = new HashMap<>();
        Map<ResourceLocation, T> before = DefinitionOverlay.currentOnServer(access, kind.key());
        // The same reading as at world load: a file whose neoforge:conditions are not met is simply not there.
        Codec<Optional<T>> codec = ConditionalOps.createConditionalCodec(kind.codec());
        files.forEach((id, json) -> {
            DataResult<Optional<T>> parsed = codec.parse(ops, json);
            if (parsed.error().isPresent()) {
                // Nothing a half-read definition gave is accepted.
                Mitofus.LOGGER.error("Invalid {} definition {}: {}", kind.key().location().getPath(), id, parsed.error().get().message());
                T previous = before.get(id);
                if (previous != null) {
                    definitions.put(id, previous);
                }
            } else {
                parsed.result().flatMap(value -> value).ifPresent(value -> definitions.put(id, value));
            }
        });
        if (kind.required() && !definitions.containsKey(BalanceData.ID) && before.containsKey(BalanceData.ID)) {
            // The one file is gone from this reload: the last good numbers stay, they are not replaced by the code's defaults.
            Mitofus.LOGGER.error("The {} file is missing from the reload; the last good one stays", kind.key().location().getPath());
            definitions.put(BalanceData.ID, before.get(BalanceData.ID));
        }
        return definitions;
    }

    /** Sends the reloaded definitions to the players who need them, and on a reload brings what is derived from them up to date. */
    private static void onDatapackSync(OnDatapackSyncEvent event) {
        // A reload for everyone (player == null) is only announced once it has succeeded as a whole: that is when the staged set counts.
        if (event.getPlayer() == null) {
            publishStaged();
        }
        if (DefinitionOverlay.hasServer()) {
            event.getRelevantPlayers().forEach(player -> PacketDistributor.sendToPlayer(player, payload(player)));
        }
        if (event.getPlayer() == null) {
            event.getPlayerList().getPlayers().forEach(ReloadableDefinitions::reconcile);
        }
    }

    /**
     * After a reload: the attribute passives are put on again from the new definitions (a removed passive takes only its own
     * contribution away, because they are recomputed from everything the player has) and the mana drops to the new ceiling.
     */
    public static void reconcile(ServerPlayer player) {
        ProgressionService.refreshEffects(player);
        float max = ProgressionService.maxMana(player);
        if (player.getData(ModAttachments.MANA) > max) {
            player.setData(ModAttachments.MANA, max);
        }
    }

    private static DefinitionsReloadPayload payload(ServerPlayer player) {
        return new DefinitionsReloadPayload(encode(RegistryOps.create(NbtOps.INSTANCE, player.registryAccess())));
    }

    /** The server's reloaded definitions as one tag: registry name, then id, then the definition. */
    public static CompoundTag encode(DynamicOps<Tag> ops) {
        CompoundTag all = new CompoundTag();
        for (Kind<?> kind : KINDS) {
            encodeKind(kind, ops, all);
        }
        return all;
    }

    private static <T> void encodeKind(Kind<T> kind, DynamicOps<Tag> ops, CompoundTag all) {
        DefinitionOverlay.<T>of(false, kind.key()).ifPresent(definitions -> {
            CompoundTag registry = new CompoundTag();
            definitions.forEach((id, value) -> kind.codec().encodeStart(ops, value)
                    .resultOrPartial(error -> Mitofus.LOGGER.error("Could not send {}: {}", id, error))
                    .ifPresent(tag -> registry.put(id.toString(), tag)));
            all.put(kind.key().location().getPath(), registry);
        });
    }

    /** Client side: reads what {@link #encode} wrote, with the client's own registries for the item references. */
    public static void receive(CompoundTag all, HolderLookup.Provider registries) {
        RegistryOps<Tag> ops = RegistryOps.create(NbtOps.INSTANCE, registries);
        Map<ResourceKey<?>, Map<ResourceLocation, Object>> result = new HashMap<>();
        for (Kind<?> kind : KINDS) {
            String name = kind.key().location().getPath();
            if (all.contains(name)) {
                result.put(kind.key(), decodeTags(kind, all.getCompound(name), ops));
            }
        }
        DefinitionOverlay.setClient(result);
    }

    private static <T> Map<ResourceLocation, Object> decodeTags(Kind<T> kind, CompoundTag registry, DynamicOps<Tag> ops) {
        Map<ResourceLocation, Object> definitions = new HashMap<>();
        for (String key : registry.getAllKeys()) {
            ResourceLocation id = ResourceLocation.tryParse(key);
            if (id != null) {
                DataResult<T> parsed = kind.codec().parse(ops, registry.get(key));
                parsed.error().ifPresent(error -> Mitofus.LOGGER.error("Invalid synced {} {}: {}", kind.key().location().getPath(), key, error.message()));
                if (parsed.error().isEmpty()) {
                    parsed.result().ifPresent(value -> definitions.put(id, value));
                }
            }
        }
        return definitions;
    }
}
