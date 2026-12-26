package com.orijua.mitofus.gametest;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.orijua.mitofus.Mitofus;
import com.orijua.mitofus.core.config.BalanceData;
import com.orijua.mitofus.core.config.FishingBalance;
import com.orijua.mitofus.core.registry.DefinitionOverlay;
import com.orijua.mitofus.core.registry.ModAttachments;
import com.orijua.mitofus.core.registry.ModDatapackRegistries;
import com.orijua.mitofus.core.registry.ModItems;
import com.orijua.mitofus.core.registry.ReloadableDefinitions;
import com.orijua.mitofus.feature.economy.TradeGoods;
import com.orijua.mitofus.feature.economy.Wallet;
import com.orijua.mitofus.feature.fishing.FishingService;
import com.orijua.mitofus.feature.fishing.PlayerCatchLog;
import com.orijua.mitofus.feature.fishing.SpottedTroutModifier;
import com.orijua.mitofus.feature.progression.PlayerProfessions;
import com.orijua.mitofus.feature.progression.ProfessionService;
import com.orijua.mitofus.feature.quest.goal.JobActivity;
import com.orijua.mitofus.feature.quest.goal.MilestoneGoal;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.TagParser;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.commands.FillBiomeCommand;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.projectile.FishingHook;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.level.storage.loot.predicates.LootItemCondition;
import net.minecraft.world.phys.AABB;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.attachment.AttachmentHolder;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
import net.neoforged.neoforge.event.entity.player.ItemFishedEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Consumer;

/**
 * The fisher's level, the spotted trout and the catch log. Catches are real ones: a bobber with something on it is pulled out by a player
 * that is not a fake one, in a biome painted high above the test. Every test that touches the odds makes them certain or impossible.
 */
@GameTestHolder(Mitofus.MODID)
@PrefixGameTestTemplate(false)
public final class FishingTests {
    private static final ResourceLocation FISHER = Mitofus.id("fisher");
    private static final ResourceLocation TROUT = Mitofus.id("spotted_trout");
    /** With luck 5 and closed water the game always gives a fish; with luck 100 and open water, always treasure. */
    private static final int ONLY_FISH = 5;
    private static final int ONLY_TREASURE = 100;
    private static final int FISH_XP = 35;
    private static final int DISCOVERY_XP = 70;

    private FishingTests() {
    }

    private static ServerPlayer player(GameTestHelper helper) {
        return TestSupport.realPlayer(helper.getLevel(), GameType.SURVIVAL);
    }

    private static ServerPlayer fisher(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        return player;
    }

    private static BlockPos spot(GameTestHelper helper) {
        return helper.absolutePos(new BlockPos(1, 60, 1));
    }

    /** Runs {@code body} with {@code biome} around {@code pos}, then puts back the one that was there. */
    private static void inBiome(ServerLevel level, BlockPos pos, ResourceKey<Biome> biome, Runnable body) {
        for (int x = -1; x <= 1; x++) {
            for (int z = -1; z <= 1; z++) {
                level.getChunk((pos.getX() >> 4) + x, (pos.getZ() >> 4) + z);
            }
        }
        Holder<Biome> before = level.getBiome(pos);
        Holder<Biome> painted = level.registryAccess().registryOrThrow(Registries.BIOME).getHolderOrThrow(biome);
        FillBiomeCommand.fill(level, pos.offset(-10, -10, -10), pos.offset(10, 10, 10), painted).ifRight(error -> {
            throw new IllegalStateException(error);
        });
        try {
            body.run();
        } finally {
            FillBiomeCommand.fill(level, pos.offset(-10, -10, -10), pos.offset(10, 10, 10), before);
        }
    }

    private static FishingHook hook(ServerPlayer player, BlockPos pos, int luck, boolean openWater) {
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.FISHING_ROD));
        FishingHook hook = new FishingHook(player, player.serverLevel(), luck, 0);
        hook.moveTo(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5);
        set(hook, "nibble", 20);
        set(hook, "openWater", openWater);
        return hook;
    }

    private static void set(FishingHook hook, String name, Object value) {
        try {
            Field field = FishingHook.class.getDeclaredField(name);
            field.setAccessible(true);
            field.set(hook, value);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    /** Casts {@code hook} into its world and pulls it out, as the rod does. */
    private static int retrieve(ServerPlayer player, FishingHook hook) {
        player.serverLevel().addFreshEntity(hook);
        boolean[] seen = {false};
        Consumer<EntityLeaveLevelEvent> watch = event -> seen[0] |= event.getEntity() == hook;
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST, false, EntityLeaveLevelEvent.class, watch);
        try {
            int wear = hook.retrieve(player.getMainHandItem());
            if (!seen[0]) {
                // Only where the test's chunk has no player to load it: a real hook is always near one.
                gone(hook);
            }
            return wear;
        } finally {
            NeoForge.EVENT_BUS.unregister(watch);
        }
    }

    /** What the game does and posts when it removes {@code hook} after a pull. */
    private static void gone(FishingHook hook) {
        hook.discard();
        NeoForge.EVENT_BUS.post(new EntityLeaveLevelEvent(hook, hook.level()));
    }

    /** Pulls out what bit at {@code pos}, the player standing beside it, and returns what really came out. */
    private static List<ItemStack> pull(GameTestHelper helper, ServerPlayer player, BlockPos pos, int luck) {
        player.moveTo(pos.getX() + 3, pos.getY(), pos.getZ());
        FishingHook hook = hook(player, pos, luck, luck == ONLY_TREASURE);
        int wear = retrieve(player, hook);
        helper.assertValueEqual(wear, 1, "the rod wears as always");
        List<ItemStack> out = new ArrayList<>();
        for (Entity entity : player.serverLevel().getEntities((Entity) null, new AABB(pos).inflate(6), found -> found instanceof ItemEntity || found instanceof ExperienceOrb)) {
            if (entity instanceof ItemEntity item) {
                out.add(item.getItem());
            }
            entity.discard();
        }
        return out;
    }

    private static List<ItemStack> fish(GameTestHelper helper, ServerPlayer player) {
        return pull(helper, player, spot(helper), ONLY_FISH);
    }

    /** What the game posts for a catch of {@code drops}, for contents the vanilla table does not give by itself. */
    private static ItemFishedEvent caught(ServerPlayer player, BlockPos pos, ItemStack... drops) {
        ItemFishedEvent event = new ItemFishedEvent(List.of(drops), 1, hook(player, pos, 0, false));
        NeoForge.EVENT_BUS.post(event);
        gone(event.getHookEntity());
        return event;
    }

    private static void onlyTrout(GameTestHelper helper, List<ItemStack> out, String what) {
        helper.assertTrue(out.size() == 1 && out.getFirst().is(ModItems.SPOTTED_TROUT.get()) && out.getFirst().getCount() == 1, what + ": " + out);
    }

    private static void noTrout(GameTestHelper helper, List<ItemStack> out, String what) {
        helper.assertTrue(out.size() == 1 && !out.getFirst().is(ModItems.SPOTTED_TROUT.get()), what + ": " + out);
    }

    private static int xp(ServerPlayer player) {
        return ProfessionService.get(player).xp(FISHER);
    }

    private static PlayerCatchLog.Area area(ResourceKey<Level> dimension, ResourceKey<Biome> biome) {
        return new PlayerCatchLog.Area(dimension.location(), biome.location());
    }

    private static void login(ServerPlayer player) {
        NeoForge.EVENT_BUS.post(new PlayerEvent.PlayerLoggedInEvent(player));
    }

    private static void load(ServerPlayer player, CompoundTag attachments) {
        CompoundTag file = player.saveWithoutId(new CompoundTag());
        file.put(AttachmentHolder.ATTACHMENTS_NBT_KEY, attachments);
        player.load(file);
    }

    private static CompoundTag save(ServerPlayer player) {
        return player.saveWithoutId(new CompoundTag()).getCompound(AttachmentHolder.ATTACHMENTS_NBT_KEY);
    }

    private static String odds(double base, double perLevel, double max) {
        return "{\"spotted_trout\": {\"base_chance\": " + base + ", \"chance_per_level\": " + perLevel + ", \"max_chance\": " + max + "}}";
    }

    /** Swaps the server's {@code fishing/default.json} as a reload would: the shipped file with {@code changes} on top; null removes it. */
    private static void reload(GameTestHelper helper, String changes) {
        Map<ResourceKey<?>, Map<ResourceLocation, JsonElement>> files = new HashMap<>();
        ReloadableDefinitions.read(helper.getLevel().getServer().getResourceManager()).forEach((key, map) -> files.put(key, new HashMap<>(map)));
        Map<ResourceLocation, JsonElement> fishing = files.get(ModDatapackRegistries.FISHING);
        if (changes == null) {
            fishing.remove(BalanceData.ID);
        } else {
            JsonObject shipped = fishing.get(BalanceData.ID).getAsJsonObject();
            JsonParser.parseString(changes).getAsJsonObject().entrySet().forEach(group -> group.getValue().getAsJsonObject().entrySet()
                    .forEach(field -> shipped.getAsJsonObject(group.getKey()).add(field.getKey(), field.getValue())));
        }
        ReloadableDefinitions.apply(files, helper.getLevel().registryAccess());
    }

    private static void withOdds(GameTestHelper helper, double base, Runnable body) {
        try {
            reload(helper, odds(base, 0, base));
            body.run();
        } finally {
            DefinitionOverlay.clearServer();
        }
    }

    /** The whole pilot in order: the first trout with its one discovery bonus, then ordinary XP. */
    @GameTest(template = TestSupport.EMPTY)
    public static void aBeginnerCanDiscoverTheTroutAndTheBonusIsPaidOnce(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        inBiome(helper.getLevel(), spot(helper), Biomes.RIVER, () -> withOdds(helper, 1, () -> {
            onlyTrout(helper, fish(helper, player), "from the first cast, one trout in the place of the fish");
            helper.assertValueEqual(xp(player), FISH_XP + DISCOVERY_XP, "a fish and the discovery");
            helper.assertTrue(FishingService.log(player).species().equals(Map.of(TROUT,
                    new PlayerCatchLog.Entry(List.of(area(Level.OVERWORLD, Biomes.RIVER)), true))), "and it is in the log: " + FishingService.log(player));

            onlyTrout(helper, fish(helper, player), "the second trout");
            helper.assertValueEqual(xp(player), 2 * FISH_XP + DISCOVERY_XP, "from then on only the fish");
        }));
        inBiome(helper.getLevel(), spot(helper), Biomes.FROZEN_RIVER, () -> withOdds(helper, 1, () -> {
            onlyTrout(helper, fish(helper, player), "in the frozen river");
            helper.assertValueEqual(xp(player), 3 * FISH_XP + DISCOVERY_XP, "a new area pays no second discovery");
            helper.assertTrue(FishingService.log(player).species().equals(Map.of(TROUT, new PlayerCatchLog.Entry(
                    List.of(area(Level.OVERWORLD, Biomes.RIVER), area(Level.OVERWORLD, Biomes.FROZEN_RIVER)), true))), "it is added to the same entry");
        }));
        helper.assertValueEqual(player.getData(ModAttachments.PLAYER_COUNTERS).get(MilestoneGoal.counterKey(JobActivity.FISH_CAUGHT)), 3,
                "the quests still count every catch");
        helper.succeed();
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void treasureAndJunkAreNeverChangedNorPaid(GameTestHelper helper) {
        ServerPlayer player = fisher(helper);
        inBiome(helper.getLevel(), spot(helper), Biomes.RIVER, () -> withOdds(helper, 1, () -> {
            for (int i = 0; i < 10; i++) {
                noTrout(helper, pull(helper, player, spot(helper), ONLY_TREASURE), "treasure stays treasure");
            }
            caught(player, spot(helper), new ItemStack(Items.LEATHER_BOOTS));
            caught(player, spot(helper), new ItemStack(Items.INK_SAC, 10));
            caught(player, spot(helper));
        }));
        helper.assertValueEqual(xp(player), 0, "no XP");
        helper.assertTrue(FishingService.log(player).equals(PlayerCatchLog.EMPTY), "and nothing in the log");
        helper.assertValueEqual(player.getData(ModAttachments.PLAYER_COUNTERS).get(MilestoneGoal.counterKey(JobActivity.FISH_CAUGHT)), 13,
                "the quests count them as before");
        helper.succeed();
    }

    /** Only the bobber's biome matters, in every dimension; the shipped tag holds the rivers and no sea. */
    @GameTest(template = TestSupport.EMPTY)
    public static void theBobberDecidesTheAreaInEveryWorld(GameTestHelper helper) {
        var trout = FishingBalance.DEFAULT.spottedTrout().biomes();
        var biomes = helper.getLevel().registryAccess().registryOrThrow(Registries.BIOME);
        for (ResourceKey<Biome> river : List.of(Biomes.RIVER, Biomes.FROZEN_RIVER)) {
            helper.assertTrue(biomes.getHolderOrThrow(river).is(trout), river.location() + " has trout");
        }
        for (ResourceKey<Biome> other : List.of(Biomes.OCEAN, Biomes.DEEP_OCEAN, Biomes.BEACH, Biomes.SWAMP, Biomes.PLAINS, Biomes.NETHER_WASTES, Biomes.THE_END)) {
            helper.assertFalse(biomes.getHolderOrThrow(other).is(trout), other.location() + " has none");
        }
        withOdds(helper, 1, () -> {
            for (ResourceKey<Level> world : List.of(Level.OVERWORLD, Level.NETHER, Level.END)) {
                ServerLevel level = helper.getLevel().getServer().getLevel(world);
                ServerPlayer player = TestSupport.realPlayer(level, GameType.SURVIVAL);
                BlockPos water = world == Level.OVERWORLD ? spot(helper) : player.blockPosition().atY(100);
                BlockPos land = water.offset(24, 0, 0);
                inBiome(level, water, Biomes.RIVER, () -> inBiome(level, land, Biomes.OCEAN, () -> {
                    player.moveTo(land.getX(), land.getY(), land.getZ());
                    helper.assertTrue(level.getBiome(player.blockPosition()).is(Biomes.OCEAN), "the player is not in the river");
                    retrieve(player, hook(player, water, ONLY_FISH, false));
                    helper.assertTrue(FishingService.log(player).species().containsKey(TROUT), "a bobber in the river is enough in " + world.location());
                    helper.assertTrue(FishingService.log(player).species().get(TROUT).areas().equals(List.of(area(world, Biomes.RIVER))), "and it names the area");

                    player.moveTo(water.getX(), water.getY(), water.getZ());
                    player.removeData(ModAttachments.CATCH_LOG);
                    retrieve(player, hook(player, land, ONLY_FISH, false));
                    helper.assertFalse(FishingService.log(player).species().containsKey(TROUT), "standing in the river is not, in " + world.location());
                    helper.assertValueEqual(FishingService.log(player).species().size(), 1, "the ordinary fish is written down");
                }));
                level.getEntities((Entity) null, new AABB(water).inflate(40), found -> found instanceof ItemEntity || found instanceof ExperienceOrb)
                        .forEach(Entity::discard);
            }
        });
        helper.succeed();
    }

    /** The odds follow the earned level; a broken or missing file leaves the last good one. */
    @GameTest(template = TestSupport.EMPTY)
    public static void theOddsFollowTheEarnedLevelAndTheData(GameTestHelper helper) {
        ServerPlayer player = fisher(helper);
        inBiome(helper.getLevel(), spot(helper), Biomes.RIVER, () -> {
            try {
                reload(helper, odds(0, 1, 1));
                noTrout(helper, fish(helper, player), "at level 0 the chance is the base one, here none");
                helper.assertValueEqual(xp(player), FISH_XP, "level 1 now");
                onlyTrout(helper, fish(helper, player), "at level 1 it is certain here");
                reload(helper, odds(0.5, 0, 0.2));
                onlyTrout(helper, fish(helper, player), "a limit under the start is refused and the last good file stays");
                reload(helper, null);
                onlyTrout(helper, fish(helper, player), "as it does if the file is gone");
                reload(helper, odds(0, 0, 0));
                noTrout(helper, fish(helper, player), "at 0 there is none");
            } finally {
                DefinitionOverlay.clearServer();
            }
        });
        helper.assertTrue(FishingBalance.current().equals(FishingBalance.DEFAULT), "the shipped file says what the code does");
        helper.succeed();
    }

    /** Loot of other mods: one fish of a pile is replaced, what is not in the tag never, and a second question about one catch changes nothing. */
    @GameTest(template = TestSupport.EMPTY)
    public static void atMostOneFishIsReplacedAndNothingElse(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        SpottedTroutModifier modifier = new SpottedTroutModifier(new LootItemCondition[0]);
        inBiome(helper.getLevel(), spot(helper), Biomes.RIVER, () -> withOdds(helper, 1, () -> {
            LootContext context = context(player, hook(player, spot(helper), 0, false));
            List<ItemStack> out = modifier.apply(ObjectArrayList.of(new ItemStack(Items.NAME_TAG), new ItemStack(Items.COD, 3), new ItemStack(Items.SALMON)), context);
            helper.assertValueEqual(count(out, Items.COD), 2, "one cod less");
            helper.assertValueEqual(count(out, ModItems.SPOTTED_TROUT.get()), 1, "one trout");
            helper.assertTrue(count(out, Items.SALMON) == 1 && count(out, Items.NAME_TAG) == 1, "the rest as it was: " + out);
            out = modifier.apply(ObjectArrayList.of(new ItemStack(Items.COD)), context);
            helper.assertValueEqual(count(out, Items.COD), 1, "the same hook does not roll twice");

            out = modifier.apply(ObjectArrayList.of(new ItemStack(Items.COOKED_COD), new ItemStack(Items.DIAMOND)), context(player, hook(player, spot(helper), 0, false)));
            helper.assertValueEqual(count(out, ModItems.SPOTTED_TROUT.get()), 0, "nothing outside the tag is replaced");
            out = modifier.apply(ObjectArrayList.of(new ItemStack(Items.COD)), context(player, player));
            helper.assertValueEqual(count(out, Items.COD), 1, "nor loot that no hook brings, as from a command");
        }));
        helper.succeed();
    }

    private static LootContext context(ServerPlayer player, Entity source) {
        LootParams params = new LootParams.Builder(player.serverLevel()).withParameter(LootContextParams.ORIGIN, source.position())
                .withParameter(LootContextParams.TOOL, player.getMainHandItem()).withParameter(LootContextParams.THIS_ENTITY, source)
                .create(LootContextParamSets.FISHING);
        return new LootContext.Builder(params).create(Optional.empty());
    }

    private static int count(List<ItemStack> stacks, Item item) {
        return stacks.stream().filter(stack -> stack.is(item)).mapToInt(ItemStack::getCount).sum();
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void onePullPaysOnceWhateverItBrings(GameTestHelper helper) {
        ServerPlayer player = fisher(helper);
        inBiome(helper.getLevel(), spot(helper), Biomes.PLAINS, () -> {
            ItemFishedEvent event = caught(player, spot(helper), new ItemStack(Items.COD, 5), new ItemStack(Items.PUFFERFISH), new ItemStack(Items.BONE));
            helper.assertValueEqual(xp(player), FISH_XP, "one award for the pull");
            helper.assertTrue(FishingService.log(player).species().keySet().equals(java.util.Set.of(ResourceLocation.withDefaultNamespace("cod"),
                    ResourceLocation.withDefaultNamespace("pufferfish"))), "each fish has its entry, the bone none");
            PlayerCatchLog log = FishingService.log(player);
            gone(event.getHookEntity());
            helper.assertValueEqual(xp(player), FISH_XP, "a hook that is already gone pays nothing");
            helper.assertTrue(FishingService.log(player).equals(log), "and writes nothing");
            NeoForge.EVENT_BUS.post(event);
            gone(event.getHookEntity());
            NeoForge.EVENT_BUS.post(new ItemFishedEvent(List.of(new ItemStack(Items.SALMON)), 1, event.getHookEntity()));
            gone(event.getHookEntity());
            helper.assertValueEqual(xp(player), FISH_XP, "nor does the same hook posted again, with the same catch or another");
            helper.assertTrue(FishingService.log(player).equals(log), "and it still writes nothing");

            ItemFishedEvent twice = new ItemFishedEvent(List.of(new ItemStack(Items.COD)), 1, hook(player, spot(helper), 0, false));
            NeoForge.EVENT_BUS.post(twice);
            NeoForge.EVENT_BUS.post(twice);
            gone(twice.getHookEntity());
            helper.assertValueEqual(xp(player), 2 * FISH_XP, "a new hook pays, once even if it is posted twice before it goes");
        });
        helper.succeed();
    }

    private static List<ResourceLocation> cues(GameTestHelper helper, ServerPlayer player, Runnable body) {
        return TestSupport.professionCues(helper, player, body);
    }

    /** The first rare fish of a species sounds as a discovery, the next ones as a rare catch, and nothing else sounds. */
    @GameTest(template = TestSupport.EMPTY)
    public static void aRareCatchSoundsOnceAndTheFirstOneAsADiscovery(GameTestHelper helper) {
        ServerPlayer player = fisher(helper);
        ItemStack trout = new ItemStack(ModItems.SPOTTED_TROUT.get());
        helper.assertTrue(cues(helper, player, () -> caught(player, spot(helper), new ItemStack(Items.COD, 3))).isEmpty(), "an ordinary fish");
        helper.assertTrue(cues(helper, player, () -> caught(player, spot(helper), new ItemStack(Items.NAME_TAG))).isEmpty(), "treasure");
        helper.assertTrue(cues(helper, player, () -> {
            ItemFishedEvent cancelled = new ItemFishedEvent(List.of(trout.copy()), 1, hook(player, spot(helper), 0, false));
            NeoForge.EVENT_BUS.post(cancelled);
            cancelled.setCanceled(true);
            gone(cancelled.getHookEntity());
        }).isEmpty(), "a cancelled catch");
        player.gameMode.changeGameModeForPlayer(GameType.CREATIVE);
        helper.assertTrue(cues(helper, player, () -> caught(player, spot(helper), trout.copy())).isEmpty(), "a catch in Creative");
        player.gameMode.changeGameModeForPlayer(GameType.SURVIVAL);

        ItemFishedEvent[] first = new ItemFishedEvent[1];
        helper.assertValueEqual(cues(helper, player, () -> first[0] = caught(player, spot(helper), trout.copy(), trout.copy(), new ItemStack(Items.COD))),
                List.of(FishingService.DISCOVERED_CUE), "the first trout, once for the whole pull");
        helper.assertTrue(cues(helper, player, () -> {
            NeoForge.EVENT_BUS.post(first[0]);
            gone(first[0].getHookEntity());
        }).isEmpty(), "the same hook again");
        helper.assertValueEqual(cues(helper, player, () -> caught(player, spot(helper), trout.copy())), List.of(FishingService.RARE_CATCH_CUE), "the second trout");
        helper.succeed();
    }

    /** At the common cap the bonus waits, but the discovery is real and is told once: the paid one later is only a rare catch. */
    @GameTest(template = TestSupport.EMPTY)
    public static void aDiscoveryAtTheCapIsToldOnce(GameTestHelper helper) {
        ServerPlayer player = fisher(helper);
        ItemStack trout = new ItemStack(ModItems.SPOTTED_TROUT.get());
        player.setData(ModAttachments.PLAYER_PROFESSIONS, new PlayerProfessions(Map.of(FISHER, 25_000)));
        helper.assertValueEqual(cues(helper, player, () -> caught(player, spot(helper), trout.copy())), List.of(FishingService.DISCOVERED_CUE), "found at level 50");
        helper.assertTrue(FishingService.log(player).bonusPending(TROUT) && xp(player) == 25_000, "with nothing paid");
        player.setData(ModAttachments.PLAYER_PROFESSIONS, new PlayerProfessions(Map.of(FISHER, 25_000), List.of(FISHER), List.of(), 0));
        helper.assertValueEqual(cues(helper, player, () -> caught(player, spot(helper), trout.copy())), List.of(FishingService.RARE_CATCH_CUE), "the bonus is no second discovery");
        helper.assertFalse(FishingService.log(player).bonusPending(TROUT), "but it is paid");
        helper.succeed();
    }

    /** Each catch belongs to its own hook and player, however they mix, and only a hook that was pulled out settles one. */
    @GameTest(template = TestSupport.EMPTY)
    public static void everyHookSettlesOnlyItsOwnCatch(GameTestHelper helper) {
        ServerPlayer one = fisher(helper);
        ServerPlayer two = fisher(helper);
        ItemFishedEvent first = new ItemFishedEvent(List.of(new ItemStack(Items.COD)), 1, hook(one, spot(helper), 0, false));
        ItemFishedEvent second = new ItemFishedEvent(List.of(new ItemStack(Items.SALMON)), 1, hook(two, spot(helper), 0, false));
        NeoForge.EVENT_BUS.post(first);
        NeoForge.EVENT_BUS.post(second);
        gone(first.getHookEntity());
        helper.assertTrue(xp(one) == FISH_XP && xp(two) == 0, "the first is settled although another came after it");
        gone(second.getHookEntity());
        helper.assertTrue(xp(one) == FISH_XP && xp(two) == FISH_XP, "and the second on its own");

        ItemFishedEvent cancelled = new ItemFishedEvent(List.of(new ItemStack(Items.COD)), 1, hook(one, spot(helper), 0, false));
        NeoForge.EVENT_BUS.post(cancelled);
        cancelled.setCanceled(true);
        gone(cancelled.getHookEntity());
        cancelled.setCanceled(false);
        NeoForge.EVENT_BUS.post(cancelled);
        gone(cancelled.getHookEntity());
        helper.assertValueEqual(xp(one), FISH_XP, "a cancelled catch is settled too: it cannot come back");

        ItemFishedEvent unloaded = new ItemFishedEvent(List.of(new ItemStack(Items.COD)), 1, hook(one, spot(helper), 0, false));
        NeoForge.EVENT_BUS.post(unloaded);
        unloaded.getHookEntity().setRemoved(Entity.RemovalReason.UNLOADED_TO_CHUNK);
        NeoForge.EVENT_BUS.post(new EntityLeaveLevelEvent(unloaded.getHookEntity(), helper.getLevel()));
        helper.assertValueEqual(xp(one), FISH_XP, "a hook that only unloads brings nothing");

        ItemFishedEvent abandoned = new ItemFishedEvent(List.of(new ItemStack(Items.COD)), 1, hook(one, spot(helper), 0, false));
        NeoForge.EVENT_BUS.post(abandoned);
        helper.runAfterDelay(2, () -> {
            gone(abandoned.getHookEntity());
            helper.assertValueEqual(xp(one), FISH_XP, "a hook left behind settles nothing later");
            helper.succeed();
        });
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void onlyARealCatchCounts(GameTestHelper helper) {
        ServerPlayer player = fisher(helper);
        ServerPlayer machine = TestSupport.fakePlayer(helper);
        inBiome(helper.getLevel(), spot(helper), Biomes.RIVER, () -> withOdds(helper, 1, () -> {
            Consumer<ItemFishedEvent> refuse = event -> {
                if (event.getEntity() == player) {
                    event.setCanceled(true);
                }
            };
            // The last one is asked after the mod's own listener, which has the same priority and was there before.
            for (EventPriority priority : List.of(EventPriority.LOW, EventPriority.LOWEST)) {
                NeoForge.EVENT_BUS.addListener(priority, false, ItemFishedEvent.class, refuse);
                try {
                    helper.assertTrue(fish(helper, player).isEmpty(), "another mod cancels the catch");
                } finally {
                    NeoForge.EVENT_BUS.unregister(refuse);
                }
            }
            player.gameMode.changeGameModeForPlayer(GameType.CREATIVE);
            noTrout(helper, fish(helper, player), "in Creative there is no trout");
            player.gameMode.changeGameModeForPlayer(GameType.SURVIVAL);
            noTrout(helper, fish(helper, machine), "nor for a machine acting as a player");
        }));
        ItemStack bought = new ItemStack(ModItems.SPOTTED_TROUT.get(), 3);
        player.getInventory().add(bought);
        player.drop(new ItemStack(Items.COD), true);
        ItemEntity gift = new ItemEntity(helper.getLevel(), player.getX(), player.getY(), player.getZ(), new ItemStack(ModItems.SPOTTED_TROUT.get()));
        gift.setNoPickUpDelay();
        gift.playerTouch(player);
        for (ServerPlayer each : List.of(player, machine)) {
            helper.assertValueEqual(xp(each), 0, "no XP");
            helper.assertTrue(FishingService.log(each).equals(PlayerCatchLog.EMPTY), "and an empty log");
        }
        helper.succeed();
    }

    /** The credit is settled within the pull itself, by the hook the game really removes: not a tick later. */
    @GameTest(template = TestSupport.EMPTY)
    public static void aCatchIsSettledBeforeAnythingElseHappens(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        BlockPos pos = spot(helper);
        inBiome(helper.getLevel(), pos, Biomes.RIVER, () -> withOdds(helper, 1, () -> {
            player.moveTo(pos.getX() + 3, pos.getY(), pos.getZ());
            for (int expected : new int[]{FISH_XP + DISCOVERY_XP, 2 * FISH_XP + DISCOVERY_XP}) {
                FishingHook hook = hook(player, pos, ONLY_FISH, false);
                helper.getLevel().addFreshEntity(hook);
                hook.retrieve(player.getMainHandItem());
                helper.assertValueEqual(xp(player), expected, "right after the pull");
            }
        }));
        helper.runAfterDelay(2, () -> {
            helper.assertValueEqual(xp(player), 2 * FISH_XP + DISCOVERY_XP, "nor later");
            helper.succeed();
        });
    }

    /**
     * Another profession with a reward for discoveries neither gets it nor uses up the fisher's while the fisher's own file is missing; and a
     * fisher at the limit, who could not be paid, gets it once a mastery.
     */
    @GameTest(template = TestSupport.EMPTY)
    public static void theDiscoveryWaitsForTheFisher(GameTestHelper helper) {
        ResourceLocation farmer = Mitofus.id("farmer");
        ServerPlayer player = player(helper);
        ServerPlayer limited = player(helper);
        inBiome(helper.getLevel(), spot(helper), Biomes.RIVER, () -> {
            try {
                Map<ResourceKey<?>, Map<ResourceLocation, JsonElement>> files = new HashMap<>();
                ReloadableDefinitions.read(helper.getLevel().getServer().getResourceManager()).forEach((key, map) -> files.put(key, new HashMap<>(map)));
                Map<ResourceLocation, JsonElement> jobs = files.get(ModDatapackRegistries.JOB_XP);
                jobs.put(farmer, jobs.remove(FISHER));
                files.get(ModDatapackRegistries.FISHING).put(BalanceData.ID, certainTrout(files.get(ModDatapackRegistries.FISHING).get(BalanceData.ID)));
                ReloadableDefinitions.apply(files, helper.getLevel().registryAccess());
                onlyTrout(helper, fish(helper, player), "a trout");
                helper.assertValueEqual(ProfessionService.get(player).xp(farmer), FISH_XP, "the farmer of this pack is paid for the fish only");
                helper.assertFalse(FishingService.log(player).species().get(TROUT).bonusEarned(), "and the discovery is still there");
            } finally {
                DefinitionOverlay.clearServer();
            }
            limited.setData(ModAttachments.PLAYER_PROFESSIONS, PlayerProfessions.EMPTY.withXp(FISHER, 25_000 - 2 * FISH_XP));
            withOdds(helper, 1, () -> {
                fish(helper, player);
                fish(helper, limited);
                helper.assertTrue(xp(limited) == 25_000 - FISH_XP && FishingService.log(limited).bonusPending(TROUT), "a discovery that does not fit whole waits");
                fish(helper, limited);
                helper.assertTrue(xp(limited) == 25_000 && FishingService.log(limited).bonusPending(TROUT), "nothing is paid at the limit, and the discovery waits");
                TestSupport.master(limited, FISHER);
                fish(helper, limited);
            });
        });
        helper.assertValueEqual(xp(player), FISH_XP + DISCOVERY_XP, "paid with the first one once the file is back");
        helper.assertValueEqual(xp(limited), 25_000 + FISH_XP + DISCOVERY_XP, "and with the first one as a mastery");
        helper.succeed();
    }

    private static JsonElement certainTrout(JsonElement shipped) {
        JsonObject changed = shipped.deepCopy().getAsJsonObject();
        changed.getAsJsonObject("spotted_trout").addProperty("base_chance", 1);
        changed.getAsJsonObject("spotted_trout").addProperty("max_chance", 1);
        return changed;
    }

    /** A saved log over the limit is kept aside whole: nothing is lost, sent or paid again. */
    @GameTest(template = TestSupport.EMPTY)
    public static void aLogThatIsTooBigIsKeptAside(GameTestHelper helper) throws Exception {
        StringBuilder species = new StringBuilder("\"mitofus:spotted_trout\": {bonus_earned: 1b}");
        for (int i = 0; i < 4000; i++) {
            species.append(", \"test:fish_").append(i).append("\": {}");
        }
        ServerPlayer player = player(helper);
        load(player, TagParser.parseTag("{\"mitofus:catch_log\": {species: {" + species + "}}, \"mitofus:player_professions\": {xp: {\"mitofus:fisher\": 0}}}"));
        login(player);
        helper.assertTrue(FishingService.log(player).equals(PlayerCatchLog.EMPTY), "the game does not load it, so it is not sent either");
        inBiome(helper.getLevel(), spot(helper), Biomes.RIVER, () -> withOdds(helper, 1, () -> fish(helper, player)));
        helper.assertValueEqual(xp(player), FISH_XP, "the fish is paid, the discovery is not paid again");
        helper.assertValueEqual(save(player).getCompound("mitofus:unreadable_attachments").getCompound("catch_log").getCompound("raw")
                .getCompound("species").size(), 4001, "and the original is saved whole");
        helper.succeed();
    }

    /** What is caught stays through death, another world, a save and an unreadable file; two players never share anything. */
    @GameTest(template = TestSupport.EMPTY)
    public static void theLogIsKeptAndIsEachPlayersOwn(GameTestHelper helper) throws Exception {
        ServerPlayer player = fisher(helper);
        ServerPlayer other = player(helper);
        inBiome(helper.getLevel(), spot(helper), Biomes.RIVER, () -> withOdds(helper, 1, () -> fish(helper, player)));
        PlayerCatchLog log = FishingService.log(player);
        helper.assertValueEqual(log.species().size(), 1, "caught");
        helper.assertTrue(FishingService.log(other).equals(PlayerCatchLog.EMPTY) && ProfessionService.get(other).equals(PlayerProfessions.EMPTY),
                "the player beside them has nothing");
        helper.assertTrue(sentTo(player, player) && !sentTo(player, other), "the log is sent to its owner only");

        long money = Wallet.totalCopper(player);
        ServerPlayer respawned = player(helper);
        respawned.restoreFrom(player, false);
        ServerPlayer travelled = TestSupport.realPlayer(helper.getLevel().getServer().getLevel(Level.NETHER), GameType.SURVIVAL);
        travelled.restoreFrom(respawned, true);
        ServerPlayer rejoined = player(helper);
        load(rejoined, save(travelled));
        login(rejoined);
        helper.assertTrue(FishingService.log(rejoined).equals(log), "kept after dying, travelling and joining again");
        helper.assertValueEqual(xp(rejoined), FISH_XP + DISCOVERY_XP, "with the XP");
        helper.assertValueEqual(Wallet.totalCopper(rejoined), money, "and fishing paid no money");
        inBiome(helper.getLevel(), spot(helper), Biomes.RIVER, () -> withOdds(helper, 1, () -> fish(helper, rejoined)));
        helper.assertValueEqual(xp(rejoined), 2 * FISH_XP + DISCOVERY_XP, "the discovery is not paid again");

        ServerPlayer damaged = fisher(helper);
        load(damaged, TagParser.parseTag("{\"mitofus:catch_log\": {species: {\"minecraft:cod\": 3}}, \"mitofus:player_professions\": {xp: {\"mitofus:fisher\": 0}}}"));
        inBiome(helper.getLevel(), spot(helper), Biomes.RIVER, () -> withOdds(helper, 1, () -> fish(helper, damaged)));
        helper.assertValueEqual(xp(damaged), FISH_XP, "the fish is paid; its discovery waits, as it could not be marked");
        helper.assertTrue(FishingService.log(damaged).equals(PlayerCatchLog.EMPTY), "nothing is written beside the original");
        helper.assertTrue(save(damaged).getCompound("mitofus:unreadable_attachments").getCompound("catch_log").getCompound("raw")
                .getCompound("species").getInt("minecraft:cod") == 3, "which is still saved");
        ModAttachments.resetAll(rejoined);
        helper.assertTrue(FishingService.log(rejoined).equals(PlayerCatchLog.EMPTY), "reset all empties it");
        helper.succeed();
    }

    /** Asks the attachment itself whether it syncs what {@code holder} has to {@code to}. */
    private static boolean sentTo(ServerPlayer holder, ServerPlayer to) throws ReflectiveOperationException {
        Field field = AttachmentType.class.getDeclaredField("syncHandler");
        field.setAccessible(true);
        return ((net.neoforged.neoforge.attachment.AttachmentSyncHandler<?>) field.get(ModAttachments.CATCH_LOG.get())).sendToPlayer(holder, to);
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void theDishIsOrdinaryFoodWithAShortWaterBreathing(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ItemStack raw = new ItemStack(ModItems.SPOTTED_TROUT.get());
        var recipe = level.getRecipeManager().getRecipeFor(RecipeType.SMELTING, new SingleRecipeInput(raw), level).orElseThrow().value();
        ItemStack cooked = recipe.assemble(new SingleRecipeInput(raw), level.registryAccess());
        helper.assertTrue(cooked.is(ModItems.COOKED_SPOTTED_TROUT.get()) && cooked.getCount() == 1 && recipe.getCookingTime() == 200, "one raw gives one cooked");

        ServerPlayer player = player(helper);
        eat(player, raw.copyWithCount(2));
        helper.assertTrue(player.getFoodData().getFoodLevel() == 2 && player.getActiveEffects().isEmpty(), "raw feeds like raw salmon, with no effect");
        helper.assertValueEqual(player.getMainHandItem().getCount(), 1, "one is eaten");
        player.getFoodData().setFoodLevel(0);
        player.getFoodData().setSaturation(0);
        eat(player, cooked.copy());
        helper.assertValueEqual(player.getFoodData().getFoodLevel(), 6, "six hunger points");
        TestSupport.assertClose(helper, 6, player.getFoodData().getSaturationLevel(), "saturation, limited by the food level as always");
        MobEffectInstance breathing = player.getEffect(MobEffects.WATER_BREATHING);
        helper.assertTrue(breathing != null && breathing.getDuration() == 15 * 20 && breathing.getAmplifier() == 0, "15 seconds: " + breathing);
        player.addEffect(new MobEffectInstance(MobEffects.WATER_BREATHING, 6000));
        eat(player, cooked.copy());
        helper.assertValueEqual(player.getEffect(MobEffects.WATER_BREATHING).getDuration(), 6000, "a longer potion is not cut short nor added to");

        try {
            reload(helper, "{\"cooked_trout\": {\"nutrition\": 3, \"water_breathing_seconds\": 0}}");
            helper.assertValueEqual(cooked.getFoodProperties(player).nutrition(), 3, "a reload changes the dish");
            helper.assertTrue(cooked.getFoodProperties(player).effects().isEmpty(), "and its effect");
        } finally {
            DefinitionOverlay.clearServer();
        }
        helper.assertTrue(TradeGoods.refusal(raw).isPresent() && TradeGoods.refusal(cooked).isPresent(), "neither can be sold in K");
        helper.assertTrue(FishingService.log(player).equals(PlayerCatchLog.EMPTY), "eating or cooking discovers nothing");
        helper.succeed();
    }

    private static void eat(ServerPlayer player, ItemStack food) {
        if (player.getFoodData().getFoodLevel() > 6) {
            player.getFoodData().setFoodLevel(0);
            player.getFoodData().setSaturation(0);
        }
        player.setItemInHand(InteractionHand.MAIN_HAND, food);
        player.setItemInHand(InteractionHand.MAIN_HAND, food.finishUsingItem(player.serverLevel(), player));
    }
}
