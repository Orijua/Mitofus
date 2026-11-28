package com.orijua.mitofus.core.registry;

import com.google.gson.JsonElement;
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
import net.neoforged.neoforge.event.AddReloadListenerEvent;
import net.neoforged.neoforge.event.OnDatapackSyncEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.network.PacketDistributor;

import java.io.Reader;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Makes {@code /reload} work for the skill and passive definitions. Minecraft loads datapack registries once per world
 * ({@code /reload} leaves them as they were), so a changed, added or removed JSON would only show after reopening the world.
 * This reads those two folders again on every reload into {@link DefinitionOverlay}, sends the result to the clients, and
 * re-applies what is derived from it (attribute passives, the mana ceiling). Learned skills, mastery and slots are never touched:
 * a skill whose JSON was removed stays learned and simply cannot be cast until it is defined again.
 */
public final class ReloadableDefinitions {
    private record Kind<T>(ResourceKey<Registry<T>> key, Codec<T> codec) {
    }

    private static final List<Kind<?>> KINDS = List.of(
            new Kind<>(ModDatapackRegistries.SKILL, SkillDefinition.CODEC),
            new Kind<>(ModDatapackRegistries.PASSIVE, PassiveDefinition.CODEC));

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
                ReloadableDefinitions.apply(files, access);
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
                    Mitofus.LOGGER.error("Could not read {} from {}: {}", id, entry.getKey(), e.getMessage());
                }
            }
            result.put(kind.key(), files);
        }
        return result;
    }

    /** Makes {@code files} the definitions the server uses from now on. */
    public static void apply(Map<ResourceKey<?>, Map<ResourceLocation, JsonElement>> files, RegistryAccess access) {
        DefinitionOverlay.setServer(decode(files, RegistryOps.create(JsonOps.INSTANCE, access), access));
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
        files.forEach((id, json) -> {
            DataResult<T> parsed = kind.codec().parse(ops, json);
            parsed.resultOrPartial(error -> Mitofus.LOGGER.error("Invalid {} definition {}: {}", kind.key().location().getPath(), id, error))
                    .ifPresentOrElse(value -> definitions.put(id, value), () -> {
                        T previous = before.get(id);
                        if (previous != null) {
                            definitions.put(id, previous);
                        }
                    });
        });
        return definitions;
    }

    /** Sends the reloaded definitions to the players who need them, and on a reload brings what is derived from them up to date. */
    private static void onDatapackSync(OnDatapackSyncEvent event) {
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
                kind.codec().parse(ops, registry.get(key))
                        .resultOrPartial(error -> Mitofus.LOGGER.error("Invalid synced {} {}: {}", kind.key().location().getPath(), key, error))
                        .ifPresent(value -> definitions.put(id, value));
            }
        }
        return definitions;
    }
}
