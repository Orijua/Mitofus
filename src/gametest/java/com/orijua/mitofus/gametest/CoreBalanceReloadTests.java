package com.orijua.mitofus.gametest;

import com.google.gson.JsonElement;
import com.orijua.mitofus.Mitofus;
import com.orijua.mitofus.core.config.Balance;
import com.orijua.mitofus.core.config.BalanceData;
import com.orijua.mitofus.core.config.PassiveXpBalance;
import com.orijua.mitofus.core.config.SkillBalance;
import com.orijua.mitofus.core.config.SkillMasteryBalance;
import com.orijua.mitofus.core.registry.DefinitionOverlay;
import com.orijua.mitofus.core.registry.ModAttachments;
import com.orijua.mitofus.core.registry.ModDatapackRegistries;
import com.orijua.mitofus.core.registry.ReloadableDefinitions;
import com.orijua.mitofus.feature.progression.PlayerStats;
import com.orijua.mitofus.feature.progression.ProgressionService;
import com.orijua.mitofus.feature.skill.MasteryRules;
import com.orijua.mitofus.feature.skill.SkillService;
import net.minecraft.core.RegistryAccess;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.resources.RegistryOps;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.List;
import java.util.Map;

import static com.orijua.mitofus.gametest.BalanceReloadTests.clientEntry;
import static com.orijua.mitofus.gametest.BalanceReloadTests.edit;
import static com.orijua.mitofus.gametest.BalanceReloadTests.reload;
import static com.orijua.mitofus.gametest.BalanceReloadTests.serverEntry;
import static com.orijua.mitofus.gametest.BalanceReloadTests.shipped;

/**
 * The RPG core numbers (progression and mana, peaceful-mob XP, casting, skill mastery) after a {@code /reload}: both sides read the new ones,
 * a broken or missing file keeps the last good ones, and a reload never adds or takes XP, stat points or mana, nor ends a
 * running skill cooldown.
 */
@GameTestHolder(Mitofus.MODID)
@PrefixGameTestTemplate(false)
public final class CoreBalanceReloadTests {
    private static final List<ResourceKey<?>> CORE = List.of(ModDatapackRegistries.PROGRESSION, ModDatapackRegistries.PASSIVE_XP,
            ModDatapackRegistries.SKILL_CAST, ModDatapackRegistries.SKILL_MASTERY);

    private CoreBalanceReloadTests() {
    }

    private static Map<ResourceKey<?>, Map<ResourceLocation, JsonElement>> changed(GameTestHelper helper) {
        Map<ResourceKey<?>, Map<ResourceLocation, JsonElement>> files = shipped(helper);
        edit(files, ModDatapackRegistries.PROGRESSION, json -> {
            json.addProperty("xp_base", 10);
            json.addProperty("stat_points_per_level", 4);
            json.addProperty("base_mana", 5.0);
        });
        edit(files, ModDatapackRegistries.PASSIVE_XP, json -> json.addProperty("one_xp_from_level", 40));
        edit(files, ModDatapackRegistries.SKILL_CAST, json -> json.addProperty("global_cooldown_ticks", 20));
        edit(files, ModDatapackRegistries.SKILL_MASTERY, json -> json.addProperty("first_step_uses", 50));
        return files;
    }

    private static void assertChanged(GameTestHelper helper, String when) {
        helper.assertTrue(Balance.current().xpBase() == 10, "progression " + when);
        helper.assertTrue(PassiveXpBalance.current().oneXpFromLevel() == 40, "passive xp " + when);
        helper.assertTrue(SkillBalance.current().globalCooldownTicks() == 20, "skill cast " + when);
        helper.assertTrue(MasteryRules.usesToReach(2) == 50, "skill mastery " + when);
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void theShippedCoreFilesAreInForceBeforeAnyReload(GameTestHelper helper) {
        helper.assertTrue(Balance.current().equals(Balance.DEFAULT), "progression");
        helper.assertTrue(PassiveXpBalance.current().equals(PassiveXpBalance.DEFAULT), "passive xp");
        helper.assertTrue(SkillBalance.current().equals(SkillBalance.DEFAULT), "skill cast");
        helper.assertTrue(SkillMasteryBalance.current().equals(SkillMasteryBalance.DEFAULT), "skill mastery");
        helper.succeed();
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void aReloadChangesTheCoreNumbersAndTheClientReceivesThem(GameTestHelper helper) {
        try {
            reload(helper, changed(helper));
            assertChanged(helper, "changed");
            helper.assertTrue(Balance.current().xpPerLevel() == Balance.DEFAULT.xpPerLevel(), "what was not edited stays");

            RegistryAccess access = helper.getLevel().registryAccess();
            CompoundTag sent = ReloadableDefinitions.encode(RegistryOps.create(NbtOps.INSTANCE, access));
            ReloadableDefinitions.receive(sent, access);
            for (ResourceKey<?> registry : CORE) {
                helper.assertTrue(clientEntry(registry).equals(serverEntry(registry)), registry.location().getPath() + ": the client holds what the server uses");
            }
            helper.succeed();
        } finally {
            DefinitionOverlay.clearServer();
            DefinitionOverlay.clearClient();
        }
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void aBrokenOrMissingCoreFileKeepsTheLastGoodNumbers(GameTestHelper helper) {
        try {
            reload(helper, changed(helper));

            Map<ResourceKey<?>, Map<ResourceLocation, JsonElement>> bad = shipped(helper);
            edit(bad, ModDatapackRegistries.PROGRESSION, json -> json.addProperty("spawner_xp_multiplier", 1.5));
            edit(bad, ModDatapackRegistries.PASSIVE_XP, json -> json.addProperty("full_xp_until_level", 10.5));
            edit(bad, ModDatapackRegistries.SKILL_CAST, json -> json.addProperty("global_cooldown_ticks", SkillBalance.MAX_TICKS + 1));
            edit(bad, ModDatapackRegistries.SKILL_MASTERY, json -> json.addProperty("growth", 0.5));
            reload(helper, bad);
            assertChanged(helper, "kept after a broken file");

            // A mana number just over its limit (equal to it once rounded to a float) refuses the whole file, XP edits included.
            Map<ResourceKey<?>, Map<ResourceLocation, JsonElement>> overMana = shipped(helper);
            edit(overMana, ModDatapackRegistries.PROGRESSION, json -> {
                json.addProperty("base_mana", 10_000.0001);
                json.addProperty("xp_base", 99);
            });
            reload(helper, overMana);
            helper.assertTrue(Balance.current().xpBase() == 10 && Balance.current().baseMana() == 5f,
                    "progression kept after a mana number over its limit");
            reload(helper, changed(helper));

            Map<ResourceKey<?>, Map<ResourceLocation, JsonElement>> missing = shipped(helper);
            CORE.forEach(registry -> missing.get(registry).remove(BalanceData.ID));
            reload(helper, missing);
            assertChanged(helper, "kept after a missing file");
            helper.succeed();
        } finally {
            DefinitionOverlay.clearServer();
            DefinitionOverlay.clearClient();
        }
    }

    /**
     * The reload itself leaves level, XP, free points and mana as they were, even when the player already holds more XP than
     * the new requirement; the next XP gain levels up once, with the points per level now in force.
     */
    @GameTest(template = TestSupport.EMPTY)
    public static void aReloadNeitherAddsNorTakesXpPointsOrMana(GameTestHelper helper) {
        try {
            ServerPlayer player = TestSupport.fakePlayer(helper);
            PlayerStats before = PlayerStats.DEFAULT.withProgress(1, 40, 3);
            ProgressionService.set(player, before);
            player.setData(ModAttachments.MANA, 15f);

            reload(helper, changed(helper));
            helper.assertTrue(ProgressionService.get(player).equals(before), "level, XP and points untouched by the reload");
            helper.assertTrue(player.getData(ModAttachments.MANA) == 15f, "mana untouched by the reload");

            TestSupport.inWorld(helper, true, () -> ProgressionService.awardXp(player, 1));
            PlayerStats after = ProgressionService.get(player);
            helper.assertTrue(after.level() == 2, "one level from 41 XP against 10 + 25: " + after.level());
            helper.assertTrue(after.xp() == 6, "the rest of the XP is kept: " + after.xp());
            helper.assertTrue(after.freePoints() == 3 + 4, "the points per level now in force, once: " + after.freePoints());
            helper.succeed();
        } finally {
            DefinitionOverlay.clearServer();
            DefinitionOverlay.clearClient();
        }
    }

    /** A reload, even one that removes the pause between casts, does not end the cooldown of a skill already cast. */
    @GameTest(template = TestSupport.EMPTY)
    public static void aReloadDoesNotEndARunningSkillCooldown(GameTestHelper helper) {
        try {
            ServerPlayer player = TestSupport.armedPlayer(helper);
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.IRON_SWORD));
            ResourceLocation skill = Mitofus.id("sancho_link");
            SkillService.learn(player, skill);
            player.setData(ModAttachments.MANA, 1000f);
            helper.assertTrue(SkillService.use(player, 0) == SkillService.Result.SUCCESS, "the first cast");
            long remaining = SkillService.get(player).cooldownRemaining(skill, helper.getLevel().getGameTime());

            Map<ResourceKey<?>, Map<ResourceLocation, JsonElement>> noPause = shipped(helper);
            edit(noPause, ModDatapackRegistries.SKILL_CAST, json -> json.addProperty("global_cooldown_ticks", 0));
            reload(helper, noPause);
            helper.assertTrue(SkillService.get(player).cooldownRemaining(skill, helper.getLevel().getGameTime()) == remaining,
                    "the cooldown left is the same");
            helper.assertTrue(SkillService.use(player, 0) == SkillService.Result.ON_COOLDOWN, "and the skill still rests");
            helper.succeed();
        } finally {
            DefinitionOverlay.clearServer();
            DefinitionOverlay.clearClient();
        }
    }
}
