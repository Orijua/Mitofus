package com.orijua.mitofus.feature.mob;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import com.orijua.mitofus.core.config.MobElementBalance;
import net.minecraft.network.FriendlyByteBuf;
import io.netty.buffer.Unpooled;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.nbt.NbtOps;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The element a hostile mob takes from its biome or type (#403), and the shipped table. */
class MobElementBalanceTest {
    private static ResourceLocation mc(String path) {
        return ResourceLocation.withDefaultNamespace(path);
    }

    private static Optional<ResourceLocation> el(String path) {
        return Optional.of(ResourceLocation.fromNamespaceAndPath("mitofus", path));
    }

    private static MobElementBalance shipped() throws IOException {
        try (InputStream in = MobElementBalanceTest.class.getResourceAsStream("/data/mitofus/mitofus/mob_type/default.json")) {
            assertTrue(in != null, "mob_type/default.json is missing");
            JsonObject json = JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
            return MobElementBalance.CODEC.parse(JsonOps.INSTANCE, json).getOrThrow();
        }
    }

    @Test
    void theShippedTableGivesTheDesignedElements() throws IOException {
        MobElementBalance table = shipped();
        ResourceLocation zombie = mc("zombie");
        assertEquals(el("earth"), table.element(zombie, Optional.of(mc("plains")), tag -> false), "Covadonga's plains");
        assertEquals(el("light"), table.element(zombie, Optional.of(mc("sunflower_plains")), tag -> false));
        Set<ResourceLocation> savannaTags = Set.of(mc("is_savanna"));
        assertEquals(el("fire"), table.element(zombie, Optional.of(mc("savanna")), savannaTags::contains), "by the savanna tag");
        assertEquals(el("lightning"), table.element(zombie, Optional.of(mc("windswept_savanna")), savannaTags::contains),
                "a biome id wins over its tag");
        assertEquals(el("water"), table.element(zombie, Optional.of(mc("deep_ocean")), Set.of(mc("is_ocean"))::contains));
        assertEquals(el("shadow"), table.element(mc("enderman"), Optional.of(mc("the_end")), Set.of(mc("is_end"))::contains));
        assertEquals(Optional.empty(), table.element(zombie, Optional.of(mc("forest")), tag -> false), "no entry: neutral");
        assertEquals(Optional.empty(), table.element(zombie, Optional.empty(), tag -> false), "no biome: neutral");
    }

    @Test
    void anEntityEntryWinsOverTheBiome() {
        MobElementBalance table = new MobElementBalance(Map.of("minecraft:plains", el("earth").get()), Map.of(mc("husk"), el("fire").get()));
        assertEquals(el("fire"), table.element(mc("husk"), Optional.of(mc("plains")), tag -> false));
        assertEquals(el("earth"), table.element(mc("zombie"), Optional.of(mc("plains")), tag -> false));
    }

    @Test
    void aBadBiomeKeyIsRefused() {
        JsonObject json = new JsonObject();
        JsonObject biomes = new JsonObject();
        biomes.addProperty("#Not A Tag", "mitofus:fire");
        json.add("biomes", biomes);
        assertTrue(MobElementBalance.CODEC.parse(JsonOps.INSTANCE, json).error().isPresent());
    }

    @Test
    void aMobLevelKeepsItsElementOnDiskAndOnTheWire() {
        MobLevel typed = new MobLevel(7, true, el("water"));
        assertEquals(typed, MobLevel.CODEC.parse(NbtOps.INSTANCE, MobLevel.CODEC.encodeStart(NbtOps.INSTANCE, typed).getOrThrow()).getOrThrow());
        FriendlyByteBuf buf = new FriendlyByteBuf(Unpooled.buffer());
        MobLevel.STREAM_CODEC.encode(buf, typed);
        assertEquals(typed, MobLevel.STREAM_CODEC.decode(buf));
        assertEquals(Optional.empty(), new MobLevel(3, false).element(), "an old save has no element: neutral");
    }
}
