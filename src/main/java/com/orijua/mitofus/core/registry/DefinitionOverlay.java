package com.orijua.mitofus.core.registry;

import net.minecraft.core.Registry;
import net.minecraft.core.RegistryAccess;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.fml.util.thread.EffectiveSide;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

/**
 * The definitions a {@code /reload} brought in. Minecraft loads datapack registries once, when a world is opened, and
 * {@code /reload} never touches them. For the registries listed in {@link ReloadableDefinitions} the mod reads the JSON again and keeps
 * the result here, and {@link Definitions} looks here first. A registry present here is the complete current set: an id missing from it was
 * removed. Server and client each hold their own copy (the client's comes from the server, see {@code DefinitionsReloadPayload}), and an
 * empty overlay means "use the registry as loaded with the world".
 */
public final class DefinitionOverlay {
    private static volatile Map<ResourceKey<?>, Map<ResourceLocation, Object>> server = Map.of();
    private static volatile Map<ResourceKey<?>, Map<ResourceLocation, Object>> client = Map.of();

    private DefinitionOverlay() {
    }

    public static void setServer(Map<ResourceKey<?>, Map<ResourceLocation, Object>> definitions) {
        server = Map.copyOf(definitions);
    }

    public static void setClient(Map<ResourceKey<?>, Map<ResourceLocation, Object>> definitions) {
        client = Map.copyOf(definitions);
    }

    public static void clearServer() {
        server = Map.of();
    }

    public static void clearClient() {
        client = Map.of();
    }

    public static boolean hasServer() {
        return !server.isEmpty();
    }

    /** The reloaded set of {@code registry} for one side, or empty when it was never reloaded. */
    @SuppressWarnings("unchecked")
    public static <T> Optional<Map<ResourceLocation, T>> of(boolean clientSide, ResourceKey<Registry<T>> registry) {
        Map<ResourceLocation, Object> found = (clientSide ? client : server).get(registry);
        return Optional.ofNullable((Map<ResourceLocation, T>) (Map<?, ?>) found);
    }

    /**
     * For code with no level to ask (tooltips, balances): the logical side of the calling thread. In an integrated server the server
     * thread reads the server's set and the render thread the client's, so a server rule never sees what only the client holds.
     */
    public static <T> Optional<Map<ResourceLocation, T>> ofRunningSide(ResourceKey<Registry<T>> registry) {
        return of(EffectiveSide.get().isClient(), registry);
    }

    /** What the server uses right now for {@code registry}: the reloaded set if there is one, else the registry itself. */
    public static <T> Map<ResourceLocation, T> currentOnServer(RegistryAccess access, ResourceKey<Registry<T>> registry) {
        Optional<Map<ResourceLocation, T>> reloaded = of(false, registry);
        if (reloaded.isPresent()) {
            return reloaded.get();
        }
        Map<ResourceLocation, T> result = new HashMap<>();
        access.registry(registry).ifPresent(r -> r.entrySet().forEach(e -> result.put(e.getKey().location(), e.getValue())));
        return result;
    }
}
