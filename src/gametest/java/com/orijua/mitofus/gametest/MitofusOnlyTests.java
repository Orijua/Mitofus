package com.orijua.mitofus.gametest;

import com.mojang.authlib.GameProfile;
import com.orijua.mitofus.Mitofus;
import com.orijua.mitofus.core.config.Balance;
import com.orijua.mitofus.core.registry.ModAttachments;
import com.orijua.mitofus.core.registry.ModBlocks;
import com.orijua.mitofus.core.registry.ModDataComponents;
import com.orijua.mitofus.core.registry.ModItems;
import com.orijua.mitofus.feature.equipment.ItemRating;
import com.orijua.mitofus.feature.equipment.RateEquipmentModifier;
import com.orijua.mitofus.feature.mob.MobKilledEvent;
import com.orijua.mitofus.feature.npc.ApprenticeContractItem;
import com.orijua.mitofus.feature.npc.ApprenticeSmith;
import com.orijua.mitofus.feature.npc.BlacksmithNpc;
import com.orijua.mitofus.feature.sancho.SanchoStory;
import com.orijua.mitofus.feature.sancho.ReadOrbePayload;
import com.orijua.mitofus.feature.quest.NpcQuestPayload;
import com.orijua.mitofus.feature.quest.QuestDeadlines;
import com.orijua.mitofus.feature.quest.QuestService;
import com.orijua.mitofus.feature.progression.AllocateStatPayload;
import com.orijua.mitofus.feature.progression.ClassService;
import com.orijua.mitofus.feature.progression.PlayerStats;
import com.orijua.mitofus.feature.progression.ProgressionRules;
import com.orijua.mitofus.feature.progression.ProgressionService;
import com.orijua.mitofus.feature.progression.StatType;
import com.orijua.mitofus.feature.progression.TitleService;
import com.orijua.mitofus.feature.skill.SkillService;
import com.orijua.mitofus.feature.smelting.SmelterBlockEntity;
import com.orijua.mitofus.feature.smelting.SmelterMenu;
import com.orijua.mitofus.feature.smithing.SmithingAnvilMenu;
import com.orijua.mitofus.feature.world.MitofusWorld;
import com.orijua.mitofus.feature.world.MitofusOnly;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.Level;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.loot.BuiltInLootTables;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.level.storage.loot.predicates.LootItemCondition;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.BlockSnapshot;
import net.neoforged.neoforge.common.util.TriState;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.EventHooks;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.network.handling.IPayloadContext;

import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.UUID;
import java.util.function.Consumer;

/**
 * "Hide Mitofus in the real world": the real world is any dimension that is not Mitofus. Every case runs in the real
 * world ({@link VrHelmetTests#outsideMitofus}) and in Mitofus (the test server's overworld plays it by default).
 */
@GameTestHolder(Mitofus.MODID)
@PrefixGameTestTemplate(false)
public final class MitofusOnlyTests {
    private static final ResourceLocation SANCHO_LINK = Mitofus.id("sancho_link");

    private MitofusOnlyTests() {
    }

    static void realWorld(GameTestHelper helper, Runnable body) {
        VrHelmetTests.outsideMitofus(helper, body);
    }

    private static void mitofus(GameTestHelper helper, Runnable body) {
        helper.assertTrue(MitofusWorld.is(helper.getLevel()), "the test level plays Mitofus here");
        body.run();
    }

    // ---- Infrastructure ----

    @GameTest(template = TestSupport.EMPTY)
    public static void theTestOverworldPlaysMitofusByDefaultAndGoesBackAfterwards(GameTestHelper helper) {
        helper.assertTrue(MitofusWorld.is(helper.getLevel()), "by default");
        helper.assertTrue(MitofusWorld.is(helper.getLevel().dimension()), "by key too");
        realWorld(helper, () -> helper.assertFalse(MitofusWorld.is(helper.getLevel().dimension()), "outside: the real world"));
        helper.assertTrue(MitofusWorld.is(helper.getLevel()), "and back to Mitofus after outsideMitofus");
        helper.succeed();
    }

    // ---- Progression ----

    /** Level XP and smithing XP are earned in every world (Mitofus-docs#231); smithing XP outside is scaled by outside_xp_multiplier. */
    @GameTest(template = TestSupport.EMPTY)
    public static void xpAndSmithingXpAreEarnedInEveryWorld(GameTestHelper helper) {
        ServerPlayer player = TestSupport.fakePlayer(helper);
        realWorld(helper, () -> {
            ProgressionService.awardXp(player, 50);
            ProgressionService.addSmithingXp(player, 50);
            PlayerStats stats = ProgressionService.get(player);
            PlayerStats expected = ProgressionRules.addXp(Balance.current(), PlayerStats.DEFAULT, 50).stats();
            helper.assertTrue(stats.xp() == expected.xp() && stats.level() == expected.level(), "a direct award is whole outside too: " + stats);
            int smithing = ProgressionRules.outsideXp(Balance.current(), 50);
            helper.assertTrue(smithing < 50 && stats.smithingXp() == smithing, "smithing XP outside is scaled: " + stats.smithingXp() + ", expected " + smithing);
        });
        int before = ProgressionService.get(player).smithingXp();
        mitofus(helper, () -> {
            ProgressionService.addSmithingXp(player, 50);
            helper.assertTrue(ProgressionService.get(player).smithingXp() == before + 50, "whole in Mitofus: " + ProgressionService.get(player));
        });
        helper.succeed();
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void whatWasEarnedInMitofusIsKeptInTheRealWorld(GameTestHelper helper) {
        ServerPlayer player = TestSupport.fakePlayer(helper);
        ProgressionService.awardXp(player, 80);
        ProgressionService.addSmithingXp(player, 80);
        PlayerStats earned = ProgressionService.get(player);
        helper.assertFalse(earned.equals(PlayerStats.DEFAULT), "something was earned");
        realWorld(helper, () -> {
            ProgressionService.refreshEffects(player);
            helper.assertTrue(ProgressionService.get(player).equals(earned), "the real world takes nothing");
        });
        helper.assertTrue(ProgressionService.get(player).equals(earned), "and it is all there when coming back");
        helper.succeed();
    }

    /** A quest deadline doesn't run while the player is in the real world: the check pushes it back instead of failing the quest. */
    @GameTest(template = TestSupport.EMPTY)
    public static void questDeadlinesWaitInTheRealWorld(GameTestHelper helper) {
        ServerPlayer player = TestSupport.fakePlayer(helper);
        ResourceLocation quest = SanchoStory.ANGER;
        long now = QuestDeadlines.now(player);
        player.setData(ModAttachments.PLAYER_QUESTS, QuestService.get(player).accept(quest, 0).withDeadline(quest, now - 1));
        realWorld(helper, () -> {
            QuestDeadlines.check(player);
            helper.assertFalse(QuestService.get(player).isFailed(quest), "the quest doesn't fail outside Mitofus");
            long deadline = QuestService.get(player).deadline(quest).orElseThrow();
            helper.assertTrue(deadline > now - 1, "the time outside was given back: " + deadline + " vs " + (now - 1));
        });
        helper.succeed();
    }

    /** Posts the death of a zombie killed by {@code player} and returns how many {@link MobKilledEvent} came out of it. */
    private static int killZombieForReal(GameTestHelper helper, ServerPlayer player) {
        int[] kills = {0};
        Consumer<MobKilledEvent> counter = event -> kills[0]++;
        NeoForge.EVENT_BUS.addListener(counter);
        try {
            Zombie zombie = EntityType.ZOMBIE.create(helper.getLevel());
            NeoForge.EVENT_BUS.post(new LivingDeathEvent(zombie, player.damageSources().playerAttack(player)));
        } finally {
            NeoForge.EVENT_BUS.unregister(counter);
        }
        return kills[0];
    }

    /** What a zombie kill is worth in Mitofus, before the outside multiplier. */
    private static int zombieKillXp(GameTestHelper helper) {
        Zombie sample = EntityType.ZOMBIE.create(helper.getLevel());
        return ProgressionRules.killXp(Balance.current(), com.orijua.mitofus.core.config.MobBalance.current(), new ProgressionRules.Victim(
                sample.getMaxHealth(),
                sample.getAttribute(Attributes.ATTACK_DAMAGE) != null ? sample.getAttributeValue(Attributes.ATTACK_DAMAGE) : 0.0,
                sample.getArmorValue(),
                sample.getData(ModAttachments.FROM_SPAWNER),
                sample.getData(ModAttachments.MOB_LEVEL).elite()));
    }

    /** A kill counts in every world (Mitofus-docs#231); outside Mitofus it gives the outside share of the XP. */
    @GameTest(template = TestSupport.EMPTY)
    public static void killingAMobGivesXpAndAKillInEveryWorld(GameTestHelper helper) {
        ServerPlayer player = TestSupport.fakePlayer(helper);
        int killXp = zombieKillXp(helper);
        int outsideXp = ProgressionRules.outsideXp(Balance.current(), killXp);
        helper.assertTrue(killXp > 0 && outsideXp > 0 && outsideXp < killXp, "a zombie is worth less outside: " + killXp + " vs " + outsideXp);
        realWorld(helper, () -> {
            helper.assertTrue(killZombieForReal(helper, player) == 1, "the kill counts outside");
            PlayerStats expected = ProgressionRules.addXp(Balance.current(), PlayerStats.DEFAULT, outsideXp).stats();
            PlayerStats stats = ProgressionService.get(player);
            helper.assertTrue(stats.xp() == expected.xp() && stats.level() == expected.level(), "the outside XP: " + stats + ", expected " + expected);
        });
        PlayerStats before = ProgressionService.get(player);
        mitofus(helper, () -> {
            helper.assertTrue(killZombieForReal(helper, player) == 1, "in Mitofus the kill counts");
            PlayerStats expected = ProgressionRules.addXp(Balance.current(), before, killXp).stats();
            PlayerStats stats = ProgressionService.get(player);
            helper.assertTrue(stats.xp() == expected.xp() && stats.level() == expected.level(), "the whole XP in Mitofus: " + stats + ", expected " + expected);
        });
        helper.succeed();
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void classesCanBeChosenInEveryWorld(GameTestHelper helper) {
        ServerPlayer player = TestSupport.fakePlayer(helper);
        realWorld(helper, () -> {
            helper.assertTrue(ClassService.chooseClass(player, 0, Mitofus.id("swordsman")), "chosen outside Mitofus");
            helper.assertTrue(player.getData(ModAttachments.PLAYER_CLASSES).slots().size() == 1, "one class");
        });
        helper.succeed();
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void killsInEveryWorldCountTowardsTitles(GameTestHelper helper) {
        ServerPlayer player = TestSupport.fakePlayer(helper);
        ResourceLocation hunter = Mitofus.id("zombie_hunter");
        realWorld(helper, () -> {
            for (int i = 0; i < 10; i++) {
                helper.assertTrue(killZombieForReal(helper, player) == 1, "kill " + i + " outside Mitofus counts");
            }
            TitleService.checkUnlocks(player);
            helper.assertTrue(player.getData(ModAttachments.PLAYER_IDENTITY).hasTitle(hunter), "ten kills outside earn the title");
        });
        helper.succeed();
    }

    // ---- Skills ----

    @GameTest(template = TestSupport.EMPTY)
    public static void skillsCastInEveryWorld(GameTestHelper helper) {
        ServerPlayer player = TestSupport.fakePlayer(helper);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.IRON_SWORD));
        SkillService.learn(player, SANCHO_LINK);
        player.setData(ModAttachments.MANA, 100.0f);
        realWorld(helper, () -> {
            helper.assertTrue(SkillService.use(player, 0) == SkillService.Result.SUCCESS, "it casts outside Mitofus");
            helper.assertTrue(player.getData(ModAttachments.MANA) < 100.0f, "and spends mana");
        });
        helper.succeed();
    }

    // ---- Mobs and loot ----

    private static boolean spawnedWithALevel(GameTestHelper helper) {
        return spawnedLevel(helper).isLeveled();
    }

    /** The level a zombie gets when it spawns at the test's corner (it is never added to the world). */
    private static com.orijua.mitofus.feature.mob.MobLevel spawnedLevel(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        Zombie zombie = EntityType.ZOMBIE.create(level);
        BlockPos pos = helper.absolutePos(new BlockPos(1, 1, 1));
        zombie.moveTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
        EventHooks.finalizeMobSpawn(zombie, level, level.getCurrentDifficultyAt(pos), MobSpawnType.COMMAND, null);
        return com.orijua.mitofus.feature.mob.MobLevelService.get((Mob) zombie);
    }

    /** Vanilla bosses count as bosses through the boss tag (built on c:bosses), so fear, stun and mob levels leave them alone. */
    @GameTest(template = TestSupport.EMPTY)
    public static void vanillaBossesAreBossesThroughTheTag(GameTestHelper helper) {
        helper.assertTrue(com.orijua.mitofus.feature.mob.BossMob.is(EntityType.WITHER.create(helper.getLevel())), "the Wither");
        helper.assertTrue(com.orijua.mitofus.feature.mob.BossMob.is(EntityType.ENDER_DRAGON.create(helper.getLevel())), "the Ender Dragon");
        helper.assertFalse(com.orijua.mitofus.feature.mob.BossMob.is(EntityType.ZOMBIE.create(helper.getLevel())), "not a zombie");
        helper.succeed();
    }

    /** One overworld band of exactly {@code level}, so the test does not depend on how far from spawn it runs. */
    static com.orijua.mitofus.core.config.OutsideBalance outsideAt(int level, double lootMultiplier) {
        var range = new com.orijua.mitofus.core.config.OutsideBalance.LevelRange(level, level);
        return new com.orijua.mitofus.core.config.OutsideBalance(List.of(new com.orijua.mitofus.core.config.OutsideBalance.Band(0, range)),
                range, range, 1000, lootMultiplier);
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void mobsSpawnedInTheRealWorldGetTheirZoneLevel(GameTestHelper helper) {
        realWorld(helper, () -> com.orijua.mitofus.core.config.OutsideBalance.withOverride(outsideAt(17, 0.5), () -> {
            var rolled = spawnedLevel(helper);
            helper.assertTrue(rolled.isLeveled() && rolled.level() == 17, "a hostile mob in the real world gets its zone's level: " + rolled);
        }));
        mitofus(helper, () -> helper.assertTrue(spawnedWithALevel(helper), "in Mitofus it gets a level too"));
        helper.succeed();
    }

    private static LootContext lootContext(GameTestHelper helper) {
        LootParams params = new LootParams.Builder(helper.getLevel())
                .withParameter(LootContextParams.ORIGIN, helper.absoluteVec(new Vec3(0.5, 1, 0.5)))
                .create(LootContextParamSets.CHEST);
        return new LootContext.Builder(params).withQueriedLootTableId(BuiltInLootTables.VILLAGE_WEAPONSMITH.location()).create(Optional.empty());
    }

    /** The server switch off keeps the other dimensions vanilla: no mob levels, no kill or smithing XP, no rated loot; Mitofus is unchanged. */
    @GameTest(template = TestSupport.EMPTY)
    public static void theServerSwitchTurnsTheWorldRulesOffOutside(GameTestHelper helper) {
        ServerPlayer player = TestSupport.fakePlayer(helper);
        com.orijua.mitofus.core.config.ServerSwitches.withWorldRulesOutside(false, () -> {
            realWorld(helper, () -> com.orijua.mitofus.core.config.OutsideBalance.withOverride(outsideAt(17, 1.0), () -> {
                helper.assertFalse(spawnedLevel(helper).isLeveled(), "no mob level outside with the switch off");
                helper.assertTrue(com.orijua.mitofus.feature.equipment.LootEvents.lootFactor(helper.getLevel()) == 0.0, "no rated loot outside");
                helper.assertTrue(killZombieForReal(helper, player) == 1, "the kill still counts for quests and titles");
                ProgressionService.addSmithingXp(player, 50);
                PlayerStats stats = ProgressionService.get(player);
                helper.assertTrue(stats.xp() == 0 && stats.level() == PlayerStats.DEFAULT.level() && stats.smithingXp() == 0,
                        "no kill or smithing XP outside: " + stats);
            }));
            mitofus(helper, () -> {
                helper.assertTrue(spawnedWithALevel(helper), "Mitofus keeps its mob levels");
                helper.assertTrue(com.orijua.mitofus.feature.equipment.LootEvents.lootFactor(helper.getLevel()) == 1.0, "and its loot");
                ProgressionService.addSmithingXp(player, 50);
                helper.assertTrue(ProgressionService.get(player).smithingXp() == 50, "and its smithing XP: " + ProgressionService.get(player));
            });
        });
        realWorld(helper, () -> com.orijua.mitofus.core.config.OutsideBalance.withOverride(outsideAt(17, 1.0), () ->
                helper.assertTrue(spawnedLevel(helper).level() == 17, "the switch is on again by default")));
        helper.succeed();
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void lootEquipmentIsRatedOutsideWithTheLootMultiplier(GameTestHelper helper) {
        RateEquipmentModifier modifier = new RateEquipmentModifier(new LootItemCondition[0], "chests/", 0, ItemRating.COMMON);
        realWorld(helper, () -> com.orijua.mitofus.core.config.OutsideBalance.withOverride(outsideAt(1, 0.0), () -> {
            ObjectArrayList<ItemStack> loot = new ObjectArrayList<>(List.of(new ItemStack(Items.IRON_SWORD)));
            modifier.apply(loot, lootContext(helper));
            helper.assertFalse(loot.get(0).has(ModDataComponents.ITEM_RATING), "a 0 multiplier rates nothing outside");
        }));
        realWorld(helper, () -> com.orijua.mitofus.core.config.OutsideBalance.withOverride(outsideAt(1, 1.0), () -> {
            ObjectArrayList<ItemStack> loot = new ObjectArrayList<>(List.of(new ItemStack(Items.IRON_SWORD)));
            modifier.apply(loot, lootContext(helper));
            helper.assertTrue(loot.get(0).has(ModDataComponents.ITEM_RATING), "a 1 multiplier rates every piece outside");
        }));
        mitofus(helper, () -> {
            ObjectArrayList<ItemStack> loot = new ObjectArrayList<>(List.of(new ItemStack(Items.IRON_SWORD)));
            modifier.apply(loot, lootContext(helper));
            helper.assertTrue(loot.get(0).has(ModDataComponents.ITEM_RATING), "rated in Mitofus");
        });
        helper.succeed();
    }

    /** Pieces from a real vanilla chest table, rolled {@code times} times outside Mitofus: {rated, all equipment}. */
    private static int[] rollChestOutside(GameTestHelper helper, double lootMultiplier, int times) {
        int[] counts = new int[2];
        realWorld(helper, () -> com.orijua.mitofus.core.config.OutsideBalance.withOverride(outsideAt(1, lootMultiplier), () -> {
            var table = helper.getLevel().getServer().reloadableRegistries().getLootTable(BuiltInLootTables.END_CITY_TREASURE);
            for (int i = 0; i < times; i++) {
                LootParams params = new LootParams.Builder(helper.getLevel())
                        .withParameter(LootContextParams.ORIGIN, helper.absoluteVec(new Vec3(0.5, 1, 0.5)))
                        .create(LootContextParamSets.CHEST);
                for (ItemStack stack : table.getRandomItems(params)) {
                    if (com.orijua.mitofus.feature.equipment.EquipmentService.isEquipment(stack)) {
                        counts[1]++;
                        if (stack.has(ModDataComponents.ITEM_RATING)) {
                            counts[0]++;
                        }
                    }
                }
            }
        }));
        return counts;
    }

    /** The whole path a real chest takes (the vanilla table plus the global loot modifier), outside Mitofus. */
    @GameTest(template = TestSupport.EMPTY)
    public static void realChestLootIsRatedOutside(GameTestHelper helper) {
        int[] all = rollChestOutside(helper, 1.0, 40);
        helper.assertTrue(all[1] > 0, "40 End city chests hold some equipment");
        helper.assertTrue(all[0] == all[1], "at 1 every piece is rated: " + all[0] + " of " + all[1]);
        int[] half = rollChestOutside(helper, 0.5, 40);
        helper.assertTrue(half[0] > 0 && half[0] < half[1], "at 0.5 some but not all are rated: " + half[0] + " of " + half[1]);
        helper.succeed();
    }

    // ---- Equipment and D1 (passive bonuses) ----

    private static List<String> modOnAttribute(ServerPlayer player, Holder<Attribute> attribute) {
        AttributeInstance instance = player.getAttribute(attribute);
        List<String> ids = new ArrayList<>();
        for (AttributeModifier modifier : instance.getModifiers()) {
            if (modifier.id().getNamespace().equals(Mitofus.MODID)) {
                ids.add(modifier.id().getPath());
            }
        }
        return ids;
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void ratedWeaponAndStatBonusesWorkInEveryWorld(GameTestHelper helper) {
        ServerPlayer player = TestSupport.fakePlayer(helper);
        ItemStack sword = new ItemStack(Items.IRON_SWORD);
        sword.set(ModDataComponents.ITEM_RATING, ItemRating.UNIQUE);
        player.setItemInHand(InteractionHand.MAIN_HAND, sword);
        ProgressionService.set(player, PlayerStats.DEFAULT.withProgress(15, 0, 0).with(StatType.STRENGTH, 4)); // level 15: what an iron unique piece asks for
        List<String> inMitofus = modOnAttribute(player, Attributes.ATTACK_DAMAGE);
        helper.assertTrue(inMitofus.stream().anyMatch(id -> id.startsWith("equip_")) && inMitofus.contains("stat_strength"),
                "in Mitofus: equipment and strength bonuses: " + inMitofus);
        realWorld(helper, () -> {
            ProgressionService.refreshEffects(player);
            helper.assertTrue(modOnAttribute(player, Attributes.ATTACK_DAMAGE).containsAll(inMitofus),
                    "the same bonuses outside Mitofus: " + modOnAttribute(player, Attributes.ATTACK_DAMAGE));
        });
        helper.succeed();
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void maxHealthFromStaminaHoldsInEveryWorld(GameTestHelper helper) {
        ServerPlayer player = TestSupport.fakePlayer(helper);
        double base = player.getMaxHealth();
        ProgressionService.set(player, PlayerStats.DEFAULT.with(StatType.STAMINA, 10));
        double boosted = player.getMaxHealth();
        helper.assertTrue(boosted > base, "stamina raises max health: " + base + " -> " + boosted);
        realWorld(helper, () -> {
            ProgressionService.refreshEffects(player);
            helper.assertTrue(player.getMaxHealth() == boosted, "the same maximum outside Mitofus: " + player.getMaxHealth());
        });
        helper.succeed();
    }

    // ---- Recipes ----

    private static CraftingInput grid(ItemStack... stacks) {
        return CraftingInput.of(3, 3, List.of(stacks));
    }

    private static CraftingRecipe recipe(GameTestHelper helper, String path) {
        RecipeHolder<?> holder = helper.getLevel().getRecipeManager().byKey(Mitofus.id(path)).orElseThrow();
        return (CraftingRecipe) holder.value();
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void theModsCraftingRecipesMatchInEveryWorld(GameTestHelper helper) {
        ItemStack e = ItemStack.EMPTY;
        ItemStack block = new ItemStack(Items.IRON_BLOCK);
        ItemStack mithril = new ItemStack(ModItems.MITHRIL_INGOT.get());
        CraftingInput anvilGrid = grid(block, block.copy(), block.copy(), e, mithril, e, mithril.copy(), mithril.copy(), mithril.copy());
        CraftingRecipe anvil = recipe(helper, "smithing_anvil");
        CraftingInput ledgerGrid = grid(new ItemStack(Items.BOOK), new ItemStack(Items.IRON_INGOT), e, e, e, e, e, e, e);
        realWorld(helper, () -> {
            helper.assertTrue(anvil.matches(anvilGrid, helper.getLevel()), "the anvil recipe matches outside Mitofus");
            helper.assertTrue(recipe(helper, "workshop_ledger").matches(ledgerGrid, helper.getLevel()), "and the ledger");
        });
        helper.succeed();
    }

    // ---- Placing and using ----

    private static List<net.neoforged.neoforge.registries.DeferredBlock<net.minecraft.world.level.block.Block>> oreBlocks() {
        return List.of(ModBlocks.WOLFRAM_ORE, ModBlocks.DEEPSLATE_WOLFRAM_ORE, ModBlocks.MITHRIL_ORE, ModBlocks.DEEPSLATE_MITHRIL_ORE,
                ModBlocks.AZURITE_ORE, ModBlocks.DEEPSLATE_AZURITE_ORE);
    }



    /** The three ores only generate in Mitofus: each loaded placed feature carries the mitofus_only filter. */
    @GameTest(template = TestSupport.EMPTY)
    public static void theOrePlacedFeaturesCarryTheMitofusFilter(GameTestHelper helper) {
        var registry = helper.getLevel().registryAccess().registryOrThrow(net.minecraft.core.registries.Registries.PLACED_FEATURE);
        for (String ore : List.of("ore_wolfram", "ore_mithril", "ore_azurite")) {
            var placed = registry.get(Mitofus.id(ore));
            helper.assertTrue(placed != null, ore + " is loaded");
            helper.assertTrue(placed.placement().stream().anyMatch(modifier -> modifier == com.orijua.mitofus.feature.world.MitofusOnlyPlacement.INSTANCE),
                    ore + " has the mitofus_only filter");
        }
        helper.succeed();
    }

    private static boolean placeCancelled(GameTestHelper helper, ServerPlayer player, net.minecraft.world.level.block.Block block) {
        BlockPos pos = new BlockPos(1, 1, 1);
        helper.setBlock(pos, block);
        BlockSnapshot snapshot = BlockSnapshot.create(helper.getLevel().dimension(), helper.getLevel(), helper.absolutePos(pos));
        return NeoForge.EVENT_BUS.post(new BlockEvent.EntityPlaceEvent(snapshot, net.minecraft.world.level.block.Blocks.STONE.defaultBlockState(), player)).isCanceled();
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void theModsBlocksCanBePlacedInEveryWorld(GameTestHelper helper) {
        ServerPlayer player = TestSupport.fakePlayer(helper);
        realWorld(helper, () -> {
            helper.assertFalse(placeCancelled(helper, player, ModBlocks.SMITHING_ANVIL.get()), "the anvil");
            helper.assertFalse(placeCancelled(helper, player, ModBlocks.SMELTER.get()), "the smelter");
            for (var ore : oreBlocks()) {
                helper.assertFalse(placeCancelled(helper, player, ore.get()), ore.getId().getPath());
            }
        });
        helper.succeed();
    }

    private static boolean rightClickCancelled(ServerPlayer player, ItemStack stack) {
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);
        return NeoForge.EVENT_BUS.post(new PlayerInteractEvent.RightClickItem(player, InteractionHand.MAIN_HAND)).isCanceled();
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void theModsItemsWorkOnRightClickInEveryWorld(GameTestHelper helper) {
        MenuSpy player = spy(helper);
        realWorld(helper, () -> {
            helper.assertFalse(rightClickCancelled(player, new ItemStack(ModItems.RESPEC_SCROLL.get())), "the respec scroll");
            helper.assertFalse(rightClickCancelled(player, new ItemStack(ModItems.WORKSHOP_LEDGER.get())), "the ledger");
            helper.assertFalse(player.warned(), "nobody is warned");
        });
        helper.succeed();
    }

    /** A fake player that records the menus it is asked to open (a plain fake player never opens any). */
    private static final class MenuSpy extends FakePlayer {
        int opened;
        MenuProvider last;
        Component lastMessage;
        boolean lastOverlay;

        MenuSpy(ServerLevel level) {
            super(level, new GameProfile(UUID.randomUUID(), "mitofus-menu-spy"));
        }

        @Override
        public void displayClientMessage(Component message, boolean overlay) {
            lastMessage = message;
            lastOverlay = overlay;
        }

        void clearMessage() {
            lastMessage = null;
            lastOverlay = false;
        }

        boolean warned() {
            return lastOverlay && Component.translatable(MitofusOnly.WARNING_KEY).equals(lastMessage);
        }

        @Override
        public OptionalInt openMenu(MenuProvider menu, Consumer<RegistryFriendlyByteBuf> extraDataWriter) {
            opened++;
            last = menu;
            return OptionalInt.of(opened);
        }
    }

    private static MenuSpy spy(GameTestHelper helper) {
        MenuSpy player = new MenuSpy(helper.getLevel());
        Vec3 origin = helper.absoluteVec(new Vec3(0.5, 1, 0.5));
        player.moveTo(origin.x, origin.y, origin.z, 0.0f, 0.0f);
        return player;
    }

    private static BlockHitResult hit(GameTestHelper helper, BlockPos relative) {
        BlockPos pos = helper.absolutePos(relative);
        return new BlockHitResult(Vec3.atCenterOf(pos), Direction.UP, pos, false);
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void theAnvilOpensItsMenuInEveryWorld(GameTestHelper helper) {
        MenuSpy player = spy(helper);
        BlockPos anvil = new BlockPos(1, 1, 1);
        helper.setBlock(anvil, ModBlocks.SMITHING_ANVIL.get());
        BlockState state = helper.getBlockState(anvil);
        realWorld(helper, () -> {
            state.useWithoutItem(helper.getLevel(), player, hit(helper, anvil));
            helper.assertTrue(player.opened == 1 && player.last.createMenu(1, player.getInventory(), player) instanceof SmithingAnvilMenu, "the menu opens outside Mitofus");
        });
        helper.succeed();
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void theSmelterOpensAndBurnsInEveryWorld(GameTestHelper helper) {
        MenuSpy player = spy(helper);
        BlockPos pos = new BlockPos(1, 1, 1);
        helper.setBlock(pos, ModBlocks.SMELTER.get());
        SmelterBlockEntity smelter = helper.getBlockEntity(pos);
        BlockState state = helper.getBlockState(pos);
        smelter.items().setItem(SmelterBlockEntity.INPUT, new ItemStack(Items.RAW_IRON));
        smelter.items().setItem(SmelterBlockEntity.FUEL, new ItemStack(Items.STICK, 5));
        SmelterMenu menu = new SmelterMenu(1, player.getInventory(), smelter,
                net.minecraft.world.inventory.ContainerLevelAccess.create(helper.getLevel(), helper.absolutePos(pos)));
        helper.assertTrue(menu.clickMenuButton(player, SmelterMenu.AUTO_BUTTON), "the fire is lit");
        realWorld(helper, () -> {
            state.useWithoutItem(helper.getLevel(), player, hit(helper, pos));
            helper.assertTrue(player.opened == 1 && player.last instanceof SmelterBlockEntity, "the menu opens outside Mitofus");
            for (int i = 0; i < 40; i++) {
                SmelterBlockEntity.serverTick(helper.getLevel(), helper.absolutePos(pos), helper.getLevel().getBlockState(helper.absolutePos(pos)), smelter);
            }
            helper.assertTrue(smelter.items().getItem(SmelterBlockEntity.FUEL).getCount() < 5, "and the fuel burns");
        });
        helper.succeed();
    }

    // ---- Apprentices ----

    @GameTest(template = TestSupport.EMPTY)
    public static void anApprenticeCanBeHiredInEveryWorld(GameTestHelper helper) {
        ServerPlayer player = TestSupport.fakePlayer(helper);
        ProgressionService.set(player, PlayerStats.DEFAULT.withSmithingXp(50 * 50 * 10));
        BlockPos at = helper.absolutePos(new BlockPos(1, 1, 1));
        realWorld(helper, () -> {
            Optional<ApprenticeSmith> hired = ApprenticeContractItem.hire(player, at);
            helper.assertTrue(hired.isPresent(), "hired outside Mitofus");
            hired.get().discard();
        });
        helper.succeed();
    }

    // ---- Dimension change, clicks on blocks and entities ----

    /** The player changes dimension: only the event is posted, so it is the listener (not the test) that refreshes the bonuses. */
    @GameTest(template = TestSupport.EMPTY)
    public static void changingDimensionKeepsTheBonuses(GameTestHelper helper) {
        ServerPlayer player = TestSupport.fakePlayer(helper);
        ItemStack sword = new ItemStack(Items.IRON_SWORD);
        sword.set(ModDataComponents.ITEM_RATING, ItemRating.UNIQUE);
        player.setItemInHand(InteractionHand.MAIN_HAND, sword);
        ProgressionService.set(player, PlayerStats.DEFAULT.withProgress(15, 0, 0).with(StatType.STRENGTH, 4)); // level 15: what an iron unique piece asks for
        List<String> inMitofus = modOnAttribute(player, Attributes.ATTACK_DAMAGE);
        helper.assertTrue(inMitofus.stream().anyMatch(id -> id.startsWith("equip_")) && inMitofus.contains("stat_strength"),
                "in Mitofus: equipment and strength bonuses: " + inMitofus);
        realWorld(helper, () -> {
            NeoForge.EVENT_BUS.post(new PlayerEvent.PlayerChangedDimensionEvent(player, MitofusWorld.LEVEL, Level.OVERWORLD));
            helper.assertTrue(modOnAttribute(player, Attributes.ATTACK_DAMAGE).containsAll(inMitofus),
                    "leaving Mitofus keeps the bonuses: " + modOnAttribute(player, Attributes.ATTACK_DAMAGE));
        });
        helper.succeed();
    }

    private static PlayerInteractEvent.RightClickBlock rightClickBlock(GameTestHelper helper, ServerPlayer player, ItemStack stack, BlockPos relative) {
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);
        return NeoForge.EVENT_BUS.post(new PlayerInteractEvent.RightClickBlock(player, InteractionHand.MAIN_HAND, helper.absolutePos(relative), hit(helper, relative)));
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void aModItemOnABlockIsUsedAsUsualInEveryWorld(GameTestHelper helper) {
        MenuSpy player = spy(helper);
        BlockPos pos = new BlockPos(1, 1, 1);
        realWorld(helper, () -> {
            PlayerInteractEvent.RightClickBlock scroll = rightClickBlock(helper, player, new ItemStack(ModItems.RESPEC_SCROLL.get()), pos);
            helper.assertTrue(scroll.getUseItem() == TriState.DEFAULT, "the mod item is used as usual");
            helper.assertTrue(player.lastMessage == null, "with no warning");
        });
        helper.succeed();
    }

    private static boolean entityInteractCancelled(MenuSpy player, net.minecraft.world.entity.Entity target) {
        PlayerInteractEvent.EntityInteract event = NeoForge.EVENT_BUS.post(new PlayerInteractEvent.EntityInteract(player, InteractionHand.MAIN_HAND, target));
        return event.isCanceled() && event.getCancellationResult() == InteractionResult.FAIL;
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void theModsNpcsAnswerToRightClickInEveryWorld(GameTestHelper helper) {
        MenuSpy player = spy(helper);
        BlacksmithNpc smith = TestSupport.smith(helper);
        realWorld(helper, () -> {
            helper.assertFalse(entityInteractCancelled(player, smith), "the blacksmith answers outside Mitofus");
            helper.assertTrue(player.interactOn(smith, InteractionHand.MAIN_HAND) != InteractionResult.FAIL, "interactOn is not refused");
        });
        helper.succeed();
    }

    // ---- Network ----

    private static IPayloadContext contextOf(ServerPlayer player) {
        return (IPayloadContext) Proxy.newProxyInstance(IPayloadContext.class.getClassLoader(), new Class<?>[]{IPayloadContext.class},
                (proxy, method, args) -> method.getName().equals("player") ? player : null);
    }

    /** Calls a package-private handler of ServerPayloadHandler by reflection, as the network would. */
    private static void invokeHandler(String name, Class<?> payloadType, Object payload, ServerPlayer player) {
        try {
            Method handler = Class.forName("com.orijua.mitofus.core.network.ServerPayloadHandler")
                    .getDeclaredMethod(name, payloadType, IPayloadContext.class);
            handler.setAccessible(true);
            handler.invoke(null, payload, contextOf(player));
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }



    /**
     * Stat allocation works in every world (Mitofus-docs#231). The payload goes through its stream codec first, as it
     * does on a real connection, so a codec fault cannot hide behind a direct call.
     */
    @GameTest(template = TestSupport.EMPTY)
    public static void allocatingStatPointsWorksInEveryWorld(GameTestHelper helper) {
        ServerPlayer player = TestSupport.fakePlayer(helper);
        ProgressionService.set(player, PlayerStats.DEFAULT.withProgress(1, 0, 4));
        ByteBuf buffer = Unpooled.buffer();
        AllocateStatPayload.STREAM_CODEC.encode(buffer, new AllocateStatPayload(List.of(1, 0, 0, 0, 1)));
        AllocateStatPayload payload = AllocateStatPayload.STREAM_CODEC.decode(buffer);
        helper.assertTrue(payload.amounts().equals(List.of(1, 0, 0, 0, 1)), "the codec keeps the distribution: " + payload.amounts());
        realWorld(helper, () -> {
            invokeHandler("allocateStat", AllocateStatPayload.class, payload, player);
            PlayerStats after = ProgressionService.get(player);
            helper.assertTrue(after.freePoints() == 2 && after.strength() == 1 && after.dexterity() == 1,
                    "both points are spent in the real world: " + after);
        });
        mitofus(helper, () -> {
            invokeHandler("allocateStat", AllocateStatPayload.class, payload, player);
            PlayerStats after = ProgressionService.get(player);
            helper.assertTrue(after.freePoints() == 0 && after.strength() == 2 && after.dexterity() == 2,
                    "and in Mitofus: " + after);
        });
        helper.succeed();
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void readingSanchosBookWorksInEveryWorld(GameTestHelper helper) {
        ServerPlayer player = TestSupport.fakePlayer(helper);
        ProgressionService.set(player, PlayerStats.DEFAULT.withProgress(5, 10, 7));
        player.getInventory().add(new ItemStack(ModItems.ORBE_AURIFERO.get()));
        realWorld(helper, () -> {
            invokeHandler("readOrbeAurifero", ReadOrbePayload.class, new ReadOrbePayload(), player);
            helper.assertTrue(player.getInventory().countItem(ModItems.ORBE_AURIFERO.get()) == 0, "the book is spent outside Mitofus");
            helper.assertTrue(ProgressionService.get(player).level() == 1, "and the level is 1: " + ProgressionService.get(player));
        });
        helper.succeed();
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void npcQuestsWorkInEveryWorld(GameTestHelper helper) {
        ServerPlayer player = TestSupport.fakePlayer(helper);
        BlacksmithNpc smith = TestSupport.smith(helper);
        ResourceLocation firewood = Mitofus.id("smith_firewood");
        NpcQuestPayload payload = new NpcQuestPayload(smith.getId(), firewood, NpcQuestPayload.Action.ACCEPT);
        realWorld(helper, () -> {
            invokeHandler("npcQuest", NpcQuestPayload.class, payload, player);
            helper.assertTrue(QuestService.get(player).isActive(firewood), "accepted outside Mitofus");
        });
        helper.succeed();
    }
}
