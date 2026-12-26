package com.orijua.mitofus.gametest;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import com.orijua.mitofus.Mitofus;
import com.orijua.mitofus.core.registry.ModEntities;
import com.orijua.mitofus.core.registry.ModItems;
import com.orijua.mitofus.feature.equipment.EquipmentTooltip;
import com.orijua.mitofus.feature.mob.AltamiraKeeper;
import com.orijua.mitofus.feature.world.MitofusWorld;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.RegistryOps;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingDropsEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Consumer;

/**
 * The named piece a boss may drop on top of its rewards: one from its own pool, at 50%, only for a player's kill in Mitofus.
 * The game-test server has no Mitofus dimension and a loot table's dimension check reads the real one, so "in Mitofus" is the
 * shipped table with that one id swapped for the test level's. Every roll has a fixed seed: the results never change.
 */
@GameTestHolder(Mitofus.MODID)
@PrefixGameTestTemplate(false)
public final class NamedBossLootTests {
    private static final int ROLLS = 1000;

    /** A boss's table and the named pieces of its bonus pool. */
    private record Boss(ResourceLocation table, Set<Item> named) {
    }

    private NamedBossLootTests() {
    }

    private static List<Boss> bosses() {
        return List.of(
                new Boss(ModEntities.BONE_LORD.get().getDefaultLootTable().location(), Set.of(ModItems.BLACK_HEATHER_STEEL.get(),
                        ModItems.TAIFA_SWORD.get(), ModItems.TAIFA_RODELA.get(), ModItems.MESNADERO_GREATSWORD.get())),
                new Boss(AltamiraKeeper.LOOT, Set.of(ModItems.PILGRIMS_BLADE.get(), ModItems.HERMITAGE_MORNING_STAR.get(),
                        ModItems.JET_WAND.get(), ModItems.PILGRIMS_GAMBESON_HELMET.get(), ModItems.PILGRIMS_GAMBESON_CHESTPLATE.get(),
                        ModItems.PILGRIMS_GAMBESON_LEGGINGS.get(), ModItems.PILGRIMS_GAMBESON_BOOTS.get(),
                        ModItems.ALMOND_STAFF.get(), ModItems.ALCHEMISTS_STAFF.get())),
                new Boss(ModEntities.TARASCA.get().getDefaultLootTable().location(), Set.of(ModItems.BELL_MACE.get())));
    }

    private static LootTable shipped(GameTestHelper helper, Boss boss) {
        return helper.getLevel().getServer().reloadableRegistries().getLootTable(ResourceKey.create(Registries.LOOT_TABLE, boss.table()));
    }

    private static JsonObject json(GameTestHelper helper, Boss boss) {
        return LootTable.DIRECT_CODEC.encodeStart(RegistryOps.create(JsonOps.INSTANCE, helper.getLevel().registryAccess()),
                shipped(helper, boss)).getOrThrow().getAsJsonObject();
    }

    /** The shipped table as it rolls in Mitofus: its dimension check accepts the test level instead. */
    private static LootTable inMitofus(GameTestHelper helper, Boss boss) {
        String text = json(helper, boss).toString();
        String dimension = "\"dimension\":\"" + MitofusWorld.LEVEL.location() + "\"";
        helper.assertTrue(text.contains(dimension), boss.table() + " should check the Mitofus dimension");
        String here = "\"dimension\":\"" + helper.getLevel().dimension().location() + "\"";
        return LootTable.DIRECT_CODEC.parse(RegistryOps.create(JsonOps.INSTANCE, helper.getLevel().registryAccess()),
                JsonParser.parseString(text.replace(dimension, here))).getOrThrow();
    }

    /** One kill with a fixed seed; {@code killer} is the credited player, or null. */
    private static List<ItemStack> roll(GameTestHelper helper, LootTable table, LivingEntity victim, ServerPlayer killer, long seed) {
        ServerLevel level = helper.getLevel();
        LootParams.Builder params = new LootParams.Builder(level)
                .withParameter(LootContextParams.THIS_ENTITY, victim)
                .withParameter(LootContextParams.ORIGIN, victim.position())
                .withParameter(LootContextParams.DAMAGE_SOURCE, level.damageSources().generic());
        if (killer != null) {
            params.withParameter(LootContextParams.LAST_DAMAGE_PLAYER, killer);
        }
        return table.getRandomItems(params.create(LootContextParamSets.ENTITY), seed);
    }

    private static Set<Item> allNamed() {
        Set<Item> all = new HashSet<>();
        bosses().forEach(boss -> all.addAll(boss.named()));
        return all;
    }

    /** Over many kills: every piece of the boss's own pool and none of another, at most one a kill, in about half of them. */
    @GameTest(template = TestSupport.EMPTY)
    public static void aBossGivesAtMostOnePieceOfItsOwnPool(GameTestHelper helper) {
        ServerPlayer player = TestSupport.fakePlayer(helper);
        Set<Item> all = allNamed();
        // Of the gambeson, only the coat has a signature.
        Set<Item> withoutSignature = Set.of(ModItems.PILGRIMS_GAMBESON_HELMET.get(), ModItems.PILGRIMS_GAMBESON_LEGGINGS.get(),
                ModItems.PILGRIMS_GAMBESON_BOOTS.get());
        for (Boss boss : bosses()) {
            LootTable table = inMitofus(helper, boss);
            Set<Item> seen = new HashSet<>();
            int kills = 0;
            for (int seed = 1; seed <= ROLLS; seed++) {
                List<ItemStack> named = roll(helper, table, player, player, seed).stream().filter(stack -> all.contains(stack.getItem())).toList();
                helper.assertTrue(named.size() <= 1, boss.table() + ": at most one named piece a kill, got " + named);
                for (ItemStack stack : named) {
                    kills++;
                    seen.add(stack.getItem());
                    helper.assertTrue(ItemStack.matches(stack, new ItemStack(stack.getItem())), "one plain copy, no rating: " + stack);
                    boolean shown = EquipmentTooltip.lines(stack, helper.getLevel().registryAccess(), null).stream()
                            .anyMatch(line -> line.toString().contains("tooltip.mitofus.signature"));
                    helper.assertTrue(shown != withoutSignature.contains(stack.getItem()), "its signature shows, if it has one: " + stack);
                }
            }
            helper.assertTrue(seen.equals(boss.named()), boss.table() + ": exactly its own pool, got " + seen);
            helper.assertTrue(kills > ROLLS * 0.45 && kills < ROLLS * 0.55, boss.table() + ": about half the kills, got " + kills);
        }
        helper.succeed();
    }

    /** The bonus never touches the rest: the same kill gives the same other rewards with and without it. */
    @GameTest(template = TestSupport.EMPTY)
    public static void theOtherRewardsStayTheSame(GameTestHelper helper) {
        ServerPlayer player = TestSupport.fakePlayer(helper);
        Set<Item> all = allNamed();
        for (Boss boss : bosses()) {
            LootTable table = inMitofus(helper, boss);
            for (int seed = 1; seed <= 100; seed++) {
                List<ItemStack> without = roll(helper, table, player, null, seed);
                List<ItemStack> with = roll(helper, table, player, player, seed).stream().filter(stack -> !all.contains(stack.getItem())).toList();
                helper.assertTrue(!without.isEmpty() && ItemStack.listMatches(without, with),
                        boss.table() + " seed " + seed + ": expected " + without + ", got " + with);
            }
        }
        helper.succeed();
    }

    /** No player credited, or not in Mitofus (the shipped table, in the test server's overworld): no named piece. */
    @GameTest(template = TestSupport.EMPTY)
    public static void noNamedPieceWithoutAPlayerOrOutsideMitofus(GameTestHelper helper) {
        ServerPlayer player = TestSupport.fakePlayer(helper);
        Set<Item> all = allNamed();
        for (Boss boss : bosses()) {
            LootTable inMitofus = inMitofus(helper, boss);
            for (int seed = 1; seed <= 100; seed++) {
                helper.assertTrue(roll(helper, inMitofus, player, null, seed).stream().noneMatch(stack -> all.contains(stack.getItem())),
                        boss.table() + ": no player, no named piece");
                helper.assertTrue(roll(helper, shipped(helper, boss), player, player, seed).stream().noneMatch(stack -> all.contains(stack.getItem())),
                        boss.table() + ": outside Mitofus, no named piece");
            }
        }
        helper.succeed();
    }

    /** The values as data: one bonus pool, last in the table, with a 50% chance and equal weights. */
    @GameTest(template = TestSupport.EMPTY)
    public static void theChanceAndWeightsAreInTheTable(GameTestHelper helper) {
        for (Boss boss : bosses()) {
            JsonArray pools = json(helper, boss).getAsJsonArray("pools");
            JsonObject bonus = pools.get(pools.size() - 1).getAsJsonObject();
            double chance = -1;
            for (JsonElement condition : bonus.getAsJsonArray("conditions")) {
                if (condition.getAsJsonObject().get("condition").getAsString().equals("minecraft:random_chance")) {
                    JsonElement value = condition.getAsJsonObject().get("chance");
                    chance = value.isJsonObject() ? value.getAsJsonObject().get("value").getAsDouble() : value.getAsDouble();
                }
            }
            helper.assertTrue(chance == 0.5, boss.table() + ": 50%, got " + chance);
            Set<Item> items = new HashSet<>();
            for (JsonElement entry : bonus.getAsJsonArray("entries")) {
                items.add(BuiltInRegistries.ITEM.get(ResourceLocation.parse(entry.getAsJsonObject().get("name").getAsString())));
                helper.assertTrue(!entry.getAsJsonObject().has("weight") || entry.getAsJsonObject().get("weight").getAsInt() == 1,
                        boss.table() + ": equal weights");
            }
            helper.assertTrue(items.equals(boss.named()), boss.table() + ": its pieces, got " + items);
        }
        helper.succeed();
    }

    /** Real kills by a player outside Mitofus: the Bone Lord drops its rewards and never a named piece. */
    @GameTest(template = TestSupport.EMPTY)
    public static void realKillsOutsideMitofusGiveNoNamedPiece(GameTestHelper helper) {
        ServerPlayer player = TestSupport.fakePlayer(helper);
        Set<Item> all = allNamed();
        for (int i = 0; i < 10; i++) {
            LivingEntity boss = ModEntities.BONE_LORD.get().spawn(helper.getLevel(), helper.absolutePos(new BlockPos(1, 1, 1)), MobSpawnType.SPAWN_EGG);
            helper.assertTrue(boss != null, "the boss should spawn");
            List<ItemEntity> drops = new ArrayList<>();
            Consumer<LivingDropsEvent> recorder = event -> {
                if (event.getEntity() == boss) {
                    drops.addAll(event.getDrops());
                }
            };
            NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, false, LivingDropsEvent.class, recorder);
            try {
                boss.hurt(player.damageSources().playerAttack(player), 100_000.0f);
            } finally {
                NeoForge.EVENT_BUS.unregister(recorder);
            }
            helper.assertTrue(boss.isDeadOrDying() && !drops.isEmpty(), "it dies and drops its rewards");
            helper.assertTrue(drops.stream().noneMatch(drop -> all.contains(drop.getItem().getItem())), "no named piece, got " + drops);
            drops.forEach(ItemEntity::discard);
            boss.discard();
        }
        helper.succeed();
    }
}
