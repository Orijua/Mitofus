package com.orijua.mitofus.gametest;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.orijua.mitofus.Mitofus;
import com.orijua.mitofus.core.config.BalanceData;
import com.orijua.mitofus.core.config.CookingBalance;
import com.orijua.mitofus.core.config.MaterialRank;
import com.orijua.mitofus.core.registry.DefinitionOverlay;
import com.orijua.mitofus.core.registry.ModAttachments;
import com.orijua.mitofus.core.registry.ModBlocks;
import com.orijua.mitofus.core.registry.ModDatapackRegistries;
import com.orijua.mitofus.core.registry.ModItems;
import com.orijua.mitofus.core.registry.ReloadableDefinitions;
import com.orijua.mitofus.feature.cooking.Cooking;
import com.orijua.mitofus.feature.cooking.CookingMenu;
import com.orijua.mitofus.feature.progression.PlayerProfessions;
import com.orijua.mitofus.feature.progression.ProfessionService;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.HopperBlockEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BiConsumer;
import java.util.function.Consumer;

/**
 * The cooking pot: one meal takes its ingredients once and gives one stew and one payment, and whatever stops it leaves the ingredients.
 * The clock of these windows is the test's own ({@link Pot}); one test cooks with the real one.
 */
@GameTestHolder(Mitofus.MODID)
@PrefixGameTestTemplate(false)
public final class CookingTests {
    private static final int BY_HAND_XP = 40;
    private static final int AUTOMATIC_XP = 20;
    private static final List<Item> INGREDIENTS = List.of(Items.SALMON, Items.CARROT, Items.POTATO, Items.BOWL, Items.STICK);

    private CookingTests() {
    }

    /** The window of the pot with a clock that moves only when the test says so. */
    private static final class Pot extends CookingMenu {
        private long time;

        private Pot(ServerPlayer cook, BlockPos pos) {
            super(77, cook.getInventory(), ContainerLevelAccess.create(cook.level(), pos));
        }

        @Override
        protected long now() {
            return time;
        }

        /** Server ticks, with the window told twice in each, as happens when a slot changes. */
        private void pass(int ticks) {
            for (int i = 0; i < ticks; i++) {
                time++;
                broadcastChanges();
                broadcastChanges();
            }
        }
    }

    private static BlockPos spot(GameTestHelper helper) {
        return helper.absolutePos(new BlockPos(1, 2, 1));
    }

    private static ServerPlayer cook(GameTestHelper helper, GameType mode) {
        helper.getLevel().setBlockAndUpdate(spot(helper), ModBlocks.COOKING_POT.get().defaultBlockState());
        ServerPlayer player = TestSupport.realPlayer(helper.getLevel(), mode);
        stand(helper, player);
        return player;
    }

    private static void stand(GameTestHelper helper, ServerPlayer player) {
        player.moveTo(spot(helper).getX() + 0.5, spot(helper).getY(), spot(helper).getZ() - 0.5, 0, 0);
    }

    private static Pot open(GameTestHelper helper, ServerPlayer player) {
        Pot pot = new Pot(player, spot(helper));
        player.containerMenu = pot;
        return pot;
    }

    private static void stock(ServerPlayer player, int meals) {
        INGREDIENTS.forEach(item -> player.getInventory().add(new ItemStack(item, meals)));
    }

    private static Pot stocked(GameTestHelper helper, ServerPlayer player, int meals) {
        stock(player, meals);
        return open(helper, player);
    }

    private static boolean press(ServerPlayer player, int button) {
        return player.containerMenu.clickMenuButton(player, button);
    }

    /** Plays well: keeps the heat and takes the pot off in time. */
    private static void cookWell(GameTestHelper helper, ServerPlayer player, Pot pot) {
        helper.assertTrue(press(player, CookingMenu.BY_HAND_BUTTON), "it starts by hand");
        while (pot.ticks() < CookingBalance.current().byHand().readyFrom()) {
            int wanted = pot.heat() < 65 ? Cooking.MAX_FIRE : Cooking.STEADY_FIRE;
            while (pot.fire() != wanted) {
                helper.assertTrue(press(player, pot.fire() < wanted ? CookingMenu.MORE_FIRE_BUTTON : CookingMenu.LESS_FIRE_BUTTON), "the fire turns");
            }
            pot.pass(1);
        }
        helper.assertTrue(press(player, CookingMenu.TAKE_OFF_BUTTON), "it is taken off");
    }

    private static int count(ServerPlayer player, Item item) {
        return player.getInventory().countItem(item);
    }

    private static int stews(ServerPlayer player) {
        return count(player, ModItems.FISH_AND_VEGETABLE_STEW.get())
                + ModItems.RANKED_FISH_AND_VEGETABLE_STEWS.values().stream().mapToInt(stew -> count(player, stew.get())).sum();
    }

    private static int xp(ServerPlayer player) {
        return ProfessionService.get(player).xp(CookingMenu.COOK);
    }

    private static void level(ServerPlayer player, int level, boolean mastery) {
        player.setData(ModAttachments.PLAYER_PROFESSIONS, new PlayerProfessions(Map.of(CookingMenu.COOK, 10 * level * level),
                mastery ? List.of(CookingMenu.COOK) : List.of(), List.of(), 0));
    }

    private static void assertState(GameTestHelper helper, ServerPlayer player, int left, int stews, int xp, String what) {
        for (Item item : INGREDIENTS) {
            helper.assertValueEqual(count(player, item), left, what + ": " + item);
        }
        helper.assertValueEqual(stews(player), stews, what + ": stews");
        helper.assertValueEqual(xp(player), xp, what + ": XP");
    }

    private static void reload(GameTestHelper helper, Consumer<JsonObject> edit) {
        Map<ResourceKey<?>, Map<ResourceLocation, JsonElement>> files = new HashMap<>();
        ReloadableDefinitions.read(helper.getLevel().getServer().getResourceManager()).forEach((key, map) -> files.put(key, new HashMap<>(map)));
        edit.accept(files.get(ModDatapackRegistries.COOKING).get(BalanceData.ID).getAsJsonObject());
        ReloadableDefinitions.apply(files, helper.getLevel().registryAccess());
    }

    /** Runs {@code body} with a certain chance at every level that has one. */
    private static void withCertainRanks(GameTestHelper helper, Runnable body) {
        try {
            reload(helper, json -> {
                json.getAsJsonObject("quality").addProperty("max_chance", 100);
                json.getAsJsonObject("quality").add("bands", JsonParser.parseString("[{\"level\": 1, \"rank\": \"fine\", \"chance\": 100}, "
                        + "{\"level\": 25, \"rank\": \"select\", \"chance\": 100}, {\"level\": 50, \"rank\": \"superior\", \"chance\": 100}, "
                        + "{\"level\": 100, \"rank\": \"masterwork\", \"chance\": 100}]"));
            });
            body.run();
        } finally {
            DefinitionOverlay.clearServer();
        }
    }

    // ---- One meal ----

    @GameTest(template = TestSupport.EMPTY)
    public static void aMealOnItsOwnTakesOnceAndGivesOnce(GameTestHelper helper) {
        ServerPlayer player = cook(helper, GameType.SURVIVAL);
        Pot pot = stocked(helper, player, 3);
        helper.assertTrue(press(player, CookingMenu.AUTOMATIC_BUTTON), "it starts");
        for (int button = 0; button <= 6; button++) {
            helper.assertFalse(press(player, button), "nothing to press while it works: " + button);
        }
        pot.pass(239);
        assertState(helper, player, 3, 0, 0, "a tick before");
        pot.pass(1);
        assertState(helper, player, 2, 1, AUTOMATIC_XP, "done");
        pot.pass(400);
        helper.assertFalse(press(player, CookingMenu.TAKE_OFF_BUTTON) || pot.cooking(), "it does not go on by itself");
        assertState(helper, player, 2, 1, AUTOMATIC_XP, "long after");
        helper.succeed();
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void aMealByHandPaysDoubleHoweverItGoes(GameTestHelper helper) {
        ServerPlayer player = cook(helper, GameType.SURVIVAL);
        Pot pot = stocked(helper, player, 3);
        cookWell(helper, player, pot);
        assertState(helper, player, 2, 1, BY_HAND_XP, "cooked well");
        helper.assertValueEqual(pot.lastPrecision().orElse(-1), 100, "a perfect one");
        helper.assertFalse(press(player, CookingMenu.TAKE_OFF_BUTTON) || press(player, CookingMenu.MORE_FIRE_BUTTON), "a repeated press does nothing");

        helper.assertTrue(press(player, CookingMenu.BY_HAND_BUTTON), "another one");
        pot.pass(199);
        helper.assertFalse(press(player, CookingMenu.TAKE_OFF_BUTTON), "too early to take it off");
        pot.pass(1);
        helper.assertTrue(press(player, CookingMenu.TAKE_OFF_BUTTON), "as soon as it can be");
        assertState(helper, player, 1, 2, 2 * BY_HAND_XP, "cooked badly");
        helper.assertValueEqual(pot.lastPrecision().orElse(-1), 0, "a poor one");

        helper.assertTrue(press(player, CookingMenu.BY_HAND_BUTTON), "and one nobody takes off");
        pot.pass(600);
        assertState(helper, player, 0, 3, 3 * BY_HAND_XP, "forgotten");
        helper.assertFalse(press(player, CookingMenu.BY_HAND_BUTTON) || press(player, CookingMenu.AUTOMATIC_BUTTON), "nothing left to cook");
        helper.succeed();
    }

    /** From the click on the block to the stew, with the game's own clock. */
    @GameTest(template = TestSupport.EMPTY, timeoutTicks = 400)
    public static void theBlockOpensItAndTheGameRunsIt(GameTestHelper helper) {
        ServerPlayer player = cook(helper, GameType.SURVIVAL);
        stock(player, 1);
        player.gameMode.useItemOn(player, helper.getLevel(), ItemStack.EMPTY, InteractionHand.MAIN_HAND,
                new BlockHitResult(Vec3.atCenterOf(spot(helper)), Direction.NORTH, spot(helper), false));
        helper.assertTrue(player.containerMenu instanceof CookingMenu, "the window opens");
        helper.assertTrue(press(player, CookingMenu.AUTOMATIC_BUTTON), "it starts");
        long start = helper.getLevel().getGameTime();
        helper.onEachTick(() -> player.containerMenu.broadcastChanges());
        helper.succeedWhen(() -> {
            helper.assertTrue(stews(player) == 1, "not yet");
            helper.assertTrue(Math.abs(helper.getLevel().getGameTime() - start - 240) <= 2, "twelve seconds");
            assertState(helper, player, 0, 1, AUTOMATIC_XP, "done");
        });
    }

    // ---- What stops it ----

    /** Cooks each way almost to the end, stops it with {@code how} and lets more than its time go by. */
    private static void interrupted(GameTestHelper helper, String what, BiConsumer<ServerPlayer, Pot> how) {
        for (int button : new int[]{CookingMenu.AUTOMATIC_BUTTON, CookingMenu.BY_HAND_BUTTON}) {
            ServerPlayer player = cook(helper, GameType.SURVIVAL);
            Pot pot = stocked(helper, player, 1);
            helper.assertTrue(press(player, button), what + ": it starts");
            pot.pass(230);
            how.accept(player, pot);
            pot.clickMenuButton(player, CookingMenu.TAKE_OFF_BUTTON);
            pot.pass(200);
            helper.assertFalse(pot.cooking(), what + ": it stopped");
            assertState(helper, player, 1, 0, 0, what);
        }
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void everyInterruptionLeavesTheIngredients(GameTestHelper helper) {
        interrupted(helper, "closed", (player, pot) -> player.doCloseContainer());
        interrupted(helper, "another window", (player, pot) -> {
            player.doCloseContainer();
            open(helper, player);
        });
        interrupted(helper, "walked away", (player, pot) -> player.moveTo(player.getX() + 30, player.getY(), player.getZ()));
        interrupted(helper, "the pot broken", (player, pot) -> helper.getLevel().setBlockAndUpdate(spot(helper), Blocks.AIR.defaultBlockState()));
        interrupted(helper, "left the game or the dimension", (player, pot) -> player.remove(Entity.RemovalReason.CHANGED_DIMENSION));
        interrupted(helper, "turned into a spectator", (player, pot) -> player.gameMode.changeGameModeForPlayer(GameType.SPECTATOR));
        helper.succeed();
    }

    /** The window of a dead player goes on for a second, so dying has a check of its own. */
    @GameTest(template = TestSupport.EMPTY)
    public static void aDeadCookFinishesNothing(GameTestHelper helper) {
        interrupted(helper, "no health left", (player, pot) -> player.setHealth(0));
        GameRules.BooleanValue rule = helper.getLevel().getGameRules().getRule(GameRules.RULE_KEEPINVENTORY);
        boolean before = rule.get();
        try {
            for (boolean keep : new boolean[]{true, false}) {
                rule.set(keep, helper.getLevel().getServer());
                ServerPlayer player = cook(helper, GameType.SURVIVAL);
                Pot pot = stocked(helper, player, 1);
                helper.assertTrue(press(player, CookingMenu.AUTOMATIC_BUTTON), "it starts");
                pot.pass(235);
                player.setHealth(0);
                player.die(player.damageSources().generic());
                pot.pass(20);
                List<ItemEntity> dropped = helper.getLevel().getEntitiesOfClass(ItemEntity.class, new AABB(player.blockPosition()).inflate(4));
                for (Item item : INGREDIENTS) {
                    int onTheFloor = dropped.stream().filter(drop -> drop.getItem().is(item)).mapToInt(drop -> drop.getItem().getCount()).sum();
                    helper.assertValueEqual(count(player, item) + onTheFloor, 1, "keepInventory " + keep + ": " + item);
                }
                helper.assertTrue(stews(player) == 0 && dropped.stream().noneMatch(drop -> drop.getItem().is(ModItems.FISH_AND_VEGETABLE_STEW.get())), "no stew");
                helper.assertValueEqual(xp(player), 0, "no XP");
                dropped.forEach(ItemEntity::discard);
            }
        } finally {
            rule.set(before, helper.getLevel().getServer());
        }
        helper.succeed();
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void aMissingIngredientOrAReloadStopsIt(GameTestHelper helper) {
        for (Item item : INGREDIENTS) {
            ServerPlayer player = cook(helper, GameType.SURVIVAL);
            Pot pot = stocked(helper, player, 1);
            press(player, CookingMenu.BY_HAND_BUTTON);
            pot.pass(235);
            int slot = pot.slots.stream().filter(one -> one.getItem().is(item)).findFirst().orElseThrow().index;
            pot.clicked(slot, 0, ClickType.THROW, player);
            helper.assertFalse(press(player, CookingMenu.TAKE_OFF_BUTTON), "without its " + item);
            helper.assertValueEqual(stews(player) + xp(player), 0, "no stew without its " + item);
            helper.assertValueEqual(INGREDIENTS.stream().mapToInt(one -> count(player, one)).sum(), 4, "and the rest stays");
        }
        ServerPlayer player = cook(helper, GameType.SURVIVAL);
        Pot pot = stocked(helper, player, 1);
        try {
            press(player, CookingMenu.AUTOMATIC_BUTTON);
            pot.pass(100);
            reload(helper, json -> json.addProperty("automatic_ticks", 100));
            pot.pass(300);
            helper.assertFalse(pot.cooking(), "a changed file stops it");
            assertState(helper, player, 1, 0, 0, "reload");
            press(player, CookingMenu.AUTOMATIC_BUTTON);
            pot.pass(100);
            assertState(helper, player, 0, 1, AUTOMATIC_XP, "and the next one follows it");
        } finally {
            DefinitionOverlay.clearServer();
        }
        helper.succeed();
    }

    /** What a crash or a stop leaves: the player as saved in the middle, with every ingredient; and a character from before the cook. */
    @GameTest(template = TestSupport.EMPTY)
    public static void aSaveInTheMiddleHasTheIngredients(GameTestHelper helper) {
        ServerPlayer player = cook(helper, GameType.SURVIVAL);
        Pot pot = stocked(helper, player, 1);
        press(player, CookingMenu.AUTOMATIC_BUTTON);
        pot.pass(239);
        CompoundTag saved = player.saveWithoutId(new CompoundTag());
        ServerPlayer rejoined = TestSupport.realPlayer(helper.getLevel(), GameType.SURVIVAL);
        rejoined.load(saved);
        assertState(helper, rejoined, 1, 0, 0, "after the restart");

        ServerPlayer old = cook(helper, GameType.SURVIVAL);
        old.setData(ModAttachments.PLAYER_PROFESSIONS, new PlayerProfessions(Map.of(Mitofus.id("farmer"), 640), List.of(), List.of(), 0));
        ServerPlayer loaded = TestSupport.realPlayer(helper.getLevel(), GameType.SURVIVAL);
        loaded.load(old.saveWithoutId(new CompoundTag()));
        stand(helper, loaded);
        Pot again = stocked(helper, loaded, 1);
        press(loaded, CookingMenu.AUTOMATIC_BUTTON);
        again.pass(240);
        assertState(helper, loaded, 0, 1, AUTOMATIC_XP, "an old character cooks");
        helper.assertValueEqual(ProfessionService.get(loaded).xp(Mitofus.id("farmer")), 640, "and keeps the rest");
        helper.succeed();
    }

    // ---- Room, company and machines ----

    @GameTest(template = TestSupport.EMPTY)
    public static void theStewNeedsRoom(GameTestHelper helper) {
        for (int meals = 1; meals <= 2; meals++) {
            ServerPlayer player = cook(helper, GameType.SURVIVAL);
            Pot pot = stocked(helper, player, meals);
            player.getInventory().items.replaceAll(stack -> stack.isEmpty() ? new ItemStack(Items.DIRT, 64) : stack);
            helper.assertValueEqual(press(player, CookingMenu.AUTOMATIC_BUTTON), meals == 1, "the last ingredients make room for it themselves");
            pot.pass(300);
            assertState(helper, player, 1 - (meals == 1 ? 1 : -1), meals == 1 ? 1 : 0, meals == 1 ? AUTOMATIC_XP : 0, meals + " meals in a full inventory");
        }
        ServerPlayer player = cook(helper, GameType.SURVIVAL);
        Pot pot = stocked(helper, player, 2);
        helper.assertTrue(press(player, CookingMenu.AUTOMATIC_BUTTON), "it starts with room");
        pot.pass(200);
        player.getInventory().items.replaceAll(stack -> stack.isEmpty() ? new ItemStack(Items.DIRT, 64) : stack);
        pot.pass(100);
        assertState(helper, player, 2, 0, 0, "filled up in the meantime");
        helper.succeed();
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void twoCooksShareAPot(GameTestHelper helper) {
        ServerPlayer first = cook(helper, GameType.SURVIVAL);
        ServerPlayer second = cook(helper, GameType.SURVIVAL);
        Pot firstPot = stocked(helper, first, 1);
        Pot secondPot = stocked(helper, second, 1);
        helper.assertTrue(press(first, CookingMenu.AUTOMATIC_BUTTON) && press(second, CookingMenu.AUTOMATIC_BUTTON), "both start");
        firstPot.pass(100);
        first.doCloseContainer();
        secondPot.pass(240);
        assertState(helper, first, 1, 0, 0, "the one who left");
        assertState(helper, second, 0, 1, AUTOMATIC_XP, "the one who stayed");
        helper.succeed();
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void machinesAndCreativeEarnNothing(GameTestHelper helper) {
        BlockPos pos = spot(helper);
        cook(helper, GameType.SURVIVAL);
        helper.assertTrue(HopperBlockEntity.getContainerAt(helper.getLevel(), pos) == null, "a hopper finds no container");
        for (Direction side : Direction.values()) {
            helper.assertTrue(helper.getLevel().getCapability(Capabilities.ItemHandler.BLOCK, pos, side) == null, "nor any other machine");
        }
        withCertainRanks(helper, () -> {
            for (ServerPlayer player : List.of(TestSupport.fakePlayer(helper), cook(helper, GameType.CREATIVE))) {
                player.getInventory().clearContent();
                stand(helper, player);
                level(player, 100, true);
                int before = xp(player);
                Pot pot = stocked(helper, player, 1);
                press(player, CookingMenu.AUTOMATIC_BUTTON);
                pot.pass(300);
                assertState(helper, player, 0, 1, before, "no XP");
                helper.assertValueEqual(count(player, ModItems.FISH_AND_VEGETABLE_STEW.get()), 1, "an ordinary one");
                player.getInventory().clearContent();
                player.setData(ModAttachments.PLAYER_PROFESSIONS, PlayerProfessions.EMPTY);
            }
        });
        helper.succeed();
    }

    // ---- Ranks ----

    @GameTest(template = TestSupport.EMPTY)
    public static void theRankIsThatOfTheWorkingLevel(GameTestHelper helper) {
        withCertainRanks(helper, () -> {
            Object[][] cases = {{0, false, null}, {1, false, MaterialRank.FINE}, {25, false, MaterialRank.SELECT}, {50, false, MaterialRank.SUPERIOR},
                    {100, false, MaterialRank.SUPERIOR}, {100, true, MaterialRank.MASTERWORK}};
            for (Object[] one : cases) {
                ServerPlayer player = cook(helper, GameType.SURVIVAL);
                level(player, (int) one[0], (boolean) one[1]);
                Pot pot = stocked(helper, player, 1);
                press(player, CookingMenu.AUTOMATIC_BUTTON);
                pot.pass(240);
                Item expected = one[2] == null ? ModItems.FISH_AND_VEGETABLE_STEW.get() : ModItems.RANKED_FISH_AND_VEGETABLE_STEWS.get((MaterialRank) one[2]).get();
                helper.assertTrue(count(player, expected) == 1 && stews(player) == 1, "level " + one[0] + ", mastery " + one[1] + " gives " + expected);
            }
        });
        helper.succeed();
    }

    /** The cook chooses the potato; that one is used and no other, and an ordinary one goes first. */
    @GameTest(template = TestSupport.EMPTY)
    public static void theChosenPotatoIsTheOneUsed(GameTestHelper helper) {
        ServerPlayer player = cook(helper, GameType.SURVIVAL);
        Item fine = ModItems.RANKED_POTATOES.get(MaterialRank.FINE).get();
        Item best = ModItems.RANKED_POTATOES.get(MaterialRank.MASTERWORK).get();
        player.getInventory().add(new ItemStack(best));
        player.getInventory().add(new ItemStack(fine));
        Pot pot = stocked(helper, player, 2);
        helper.assertTrue(pot.potatoRank() == null, "the ordinary one first");
        helper.assertTrue(press(player, CookingMenu.POTATO_BUTTON) && pot.potatoRank() == MaterialRank.FINE, "then the next kind carried");
        helper.assertTrue(press(player, CookingMenu.POTATO_BUTTON) && pot.potatoRank() == MaterialRank.MASTERWORK, "skipping those not carried");
        press(player, CookingMenu.AUTOMATIC_BUTTON);
        helper.assertFalse(press(player, CookingMenu.POTATO_BUTTON), "it is fixed once it starts");
        pot.pass(240);
        helper.assertTrue(stews(player) == 1 && count(player, best) == 0 && count(player, fine) == 1 && count(player, Items.POTATO) == 2, "only the chosen one");
        helper.assertFalse(press(player, CookingMenu.AUTOMATIC_BUTTON), "with none left of it, no other is used in its place");
        helper.assertTrue(press(player, CookingMenu.POTATO_BUTTON) && pot.potatoRank() == null, "until another is chosen");
        helper.succeed();
    }

    // ---- Eating ----

    private static void eat(ServerPlayer player) {
        player.setItemInHand(InteractionHand.MAIN_HAND, player.getMainHandItem().finishUsingItem(player.level(), player));
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void theBowlComesBackOnceAndEatingPaysNothing(GameTestHelper helper) {
        List<Item> stews = new java.util.ArrayList<>(List.of(ModItems.FISH_AND_VEGETABLE_STEW.get()));
        ModItems.RANKED_FISH_AND_VEGETABLE_STEWS.values().forEach(stew -> stews.add(stew.get()));
        for (Item stew : stews) {
            for (boolean full : new boolean[]{false, true}) {
                ServerPlayer player = cook(helper, GameType.SURVIVAL);
                if (full) {
                    player.getInventory().items.replaceAll(stack -> new ItemStack(Items.DIRT, 64));
                }
                player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(stew));
                helper.assertValueEqual(player.getMainHandItem().getMaxStackSize(), 1, "one per slot");
                player.getFoodData().setFoodLevel(10);
                player.getFoodData().setSaturation(0);
                eat(player);
                helper.assertValueEqual(player.getFoodData().getFoodLevel(), 16, "it feeds 6");
                TestSupport.assertClose(helper, 7.2, player.getFoodData().getSaturationLevel(), "saturation");
                helper.assertTrue(count(player, Items.BOWL) == 1 && stews(player) == 0, "one bowl back: " + stew);
                helper.assertTrue(player.getActiveEffects().isEmpty(), "and no effect yet");
                helper.assertValueEqual(xp(player), 0, "eating is no work");
            }
        }
        helper.succeed();
    }
}
