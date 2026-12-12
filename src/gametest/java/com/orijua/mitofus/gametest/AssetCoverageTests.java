package com.orijua.mitofus.gametest;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.orijua.mitofus.Mitofus;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.BlockItem;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.function.Function;

/**
 * Nothing the player sees is missing: every Mitofus item, block and entity has its name in English and Spanish, every item
 * has a model, every block a blockstate, and every Mitofus texture a model names exists. Reads the shipped assets from the
 * classpath, so it needs no client.
 */
@GameTestHolder(Mitofus.MODID)
@PrefixGameTestTemplate(false)
public final class AssetCoverageTests {
    private static final String ASSETS = "assets/" + Mitofus.MODID + "/";

    @GameTest(template = "empty")
    public static void everyItemBlockAndEntityHasItsNameModelAndTextures(GameTestHelper helper) {
        JsonObject en = json(ASSETS + "lang/en_us.json");
        JsonObject es = json(ASSETS + "lang/es_es.json");
        Set<String> missing = new TreeSet<>();

        names(BuiltInRegistries.ITEM, item -> item.getDescriptionId(), en, es, missing);
        names(BuiltInRegistries.BLOCK, block -> block.getDescriptionId(), en, es, missing);
        names(BuiltInRegistries.ENTITY_TYPE, type -> type.getDescriptionId(), en, es, missing);

        Deque<String> models = new ArrayDeque<>();
        for (Map.Entry<net.minecraft.resources.ResourceKey<net.minecraft.world.item.Item>, net.minecraft.world.item.Item> entry
                : BuiltInRegistries.ITEM.entrySet()) {
            ResourceLocation id = entry.getKey().location();
            if (id.getNamespace().equals(Mitofus.MODID)) {
                String model = "item/" + id.getPath();
                if (exists(model(model))) {
                    models.add(model);
                } else if (!(entry.getValue() instanceof BlockItem)) {
                    missing.add("item model " + id);
                }
            }
        }
        for (ResourceLocation id : BuiltInRegistries.BLOCK.keySet()) {
            if (id.getNamespace().equals(Mitofus.MODID) && !exists(ASSETS + "blockstates/" + id.getPath() + ".json")) {
                missing.add("blockstate " + id);
            }
        }
        followModels(models, missing);

        if (!missing.isEmpty()) {
            helper.fail(missing.size() + " missing: " + missing);
        }
        helper.succeed();
    }

    private static <T> void names(Registry<T> registry, Function<T, String> key, JsonObject en, JsonObject es, Set<String> missing) {
        for (Map.Entry<net.minecraft.resources.ResourceKey<T>, T> entry : registry.entrySet()) {
            if (!entry.getKey().location().getNamespace().equals(Mitofus.MODID)) {
                continue;
            }
            String name = key.apply(entry.getValue());
            if (!en.has(name)) {
                missing.add("en_us " + name);
            }
            if (!es.has(name)) {
                missing.add("es_es " + name);
            }
        }
    }

    /** Walks each model, its parents and overrides, and checks every Mitofus model and texture they name. */
    private static void followModels(Deque<String> queue, Set<String> missing) {
        Set<String> seen = new HashSet<>();
        while (!queue.isEmpty()) {
            String model = queue.poll();
            if (!seen.add(model)) {
                continue;
            }
            if (!exists(model(model))) {
                missing.add("model " + model);
                continue;
            }
            JsonObject json = json(model(model));
            if (json.has("parent")) {
                ownPath(json.get("parent").getAsString()).ifPresent(queue::add);
            }
            if (json.has("textures")) {
                for (Map.Entry<String, JsonElement> texture : json.getAsJsonObject("textures").entrySet()) {
                    String value = texture.getValue().getAsString();
                    ownPath(value).ifPresent(path -> {
                        if (!exists(ASSETS + "textures/" + path + ".png")) {
                            missing.add("texture " + path + " (" + model + ")");
                        }
                    });
                }
            }
            if (json.has("overrides")) {
                for (JsonElement override : json.getAsJsonArray("overrides")) {
                    ownPath(override.getAsJsonObject().get("model").getAsString()).ifPresent(queue::add);
                }
            }
        }
    }

    /** The path of a Mitofus resource ("mitofus:item/x" gives "item/x"), or empty for a vanilla one or a "#" reference. */
    private static java.util.Optional<String> ownPath(String reference) {
        String prefix = Mitofus.MODID + ":";
        return reference.startsWith(prefix) ? java.util.Optional.of(reference.substring(prefix.length())) : java.util.Optional.empty();
    }

    private static String model(String path) {
        return ASSETS + "models/" + path + ".json";
    }

    private static boolean exists(String resource) {
        return AssetCoverageTests.class.getClassLoader().getResource(resource) != null;
    }

    private static JsonObject json(String resource) {
        try (InputStream in = AssetCoverageTests.class.getClassLoader().getResourceAsStream(resource)) {
            if (in == null) {
                throw new IllegalStateException("Missing " + resource);
            }
            return JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
        } catch (IOException e) {
            throw new IllegalStateException(resource, e);
        }
    }
}
