package com.orijua.mitofus.gametest;

import com.google.gson.JsonElement;
import com.orijua.mitofus.Mitofus;
import com.orijua.mitofus.core.config.ApprenticeBalance;
import com.orijua.mitofus.core.config.BalanceData;
import com.orijua.mitofus.core.config.ContestBalance;
import com.orijua.mitofus.core.config.LegendTitleBalance;
import com.orijua.mitofus.core.config.MobBalance;
import com.orijua.mitofus.core.config.ShieldBalance;
import com.orijua.mitofus.core.config.StunBalance;
import com.orijua.mitofus.core.config.TrainingBalance;
import com.orijua.mitofus.core.registry.DefinitionOverlay;
import com.orijua.mitofus.core.registry.ModDatapackRegistries;
import com.orijua.mitofus.core.registry.ModItems;
import com.orijua.mitofus.core.registry.ReloadableDefinitions;
import com.orijua.mitofus.feature.economy.Wallet;
import com.orijua.mitofus.feature.equipment.EliteDropRules;
import com.orijua.mitofus.feature.equipment.ItemRating;
import com.orijua.mitofus.feature.npc.ApprenticeContractItem;
import com.orijua.mitofus.feature.npc.ApprenticeRules;
import com.orijua.mitofus.feature.npc.ApprenticeSmith;
import com.orijua.mitofus.feature.npc.NpcGrade;
import net.minecraft.core.RegistryAccess;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.resources.RegistryOps;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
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
 * The world numbers (mobs, stun, apprentices, story, training dummy, legend title) after a {@code /reload}: both sides read the new ones, a broken or missing
 * file keeps the last good ones, and an apprentice's window never charges a wage or a number of days ahead the player did not see.
 */
@GameTestHolder(Mitofus.MODID)
@PrefixGameTestTemplate(false)
public final class WorldBalanceReloadTests {
    private static final List<ResourceKey<?>> WORLD = List.of(ModDatapackRegistries.MOB, ModDatapackRegistries.STUN,
            ModDatapackRegistries.SHIELD, ModDatapackRegistries.APPRENTICE, ModDatapackRegistries.STORY, ModDatapackRegistries.TRAINING_DUMMY,
            ModDatapackRegistries.LEGEND_TITLE);

    private WorldBalanceReloadTests() {
    }

    private static Map<ResourceKey<?>, Map<ResourceLocation, JsonElement>> changed(GameTestHelper helper) {
        Map<ResourceKey<?>, Map<ResourceLocation, JsonElement>> files = shipped(helper);
        edit(files, ModDatapackRegistries.MOB, json -> {
            json.addProperty("elite_chance", 0.5);
            json.getAsJsonObject("elite_gear").addProperty("rare_from_level", 10);
        });
        edit(files, ModDatapackRegistries.STUN, json -> json.addProperty("duration_seconds", 4));
        edit(files, ModDatapackRegistries.SHIELD, json -> json.addProperty("raise_ticks", 3));
        edit(files, ModDatapackRegistries.APPRENTICE, json -> {
            json.addProperty("daily_wage", 3);
            json.getAsJsonObject("work").addProperty("max_fail_chance", 0.2);
            json.getAsJsonObject("growth").getAsJsonObject("normal").addProperty("level_cap", 45);
        });
        edit(files, ModDatapackRegistries.STORY, json -> json.addProperty("contest_minutes", 7));
        edit(files, ModDatapackRegistries.TRAINING_DUMMY, json -> json.addProperty("round_seconds", 20));
        edit(files, ModDatapackRegistries.LEGEND_TITLE, json -> json.addProperty("save_cooldown_seconds", 60));
        return files;
    }

    private static void assertChanged(GameTestHelper helper, String when) {
        helper.assertTrue(MobBalance.current().eliteChance() == 0.5, "mob " + when);
        helper.assertTrue(EliteDropRules.minimumRating(10) == ItemRating.RARE, "elite gear " + when);
        helper.assertTrue(StunBalance.current().durationSeconds() == 4, "stun " + when);
        helper.assertTrue(ShieldBalance.current().headStart() == 2, "shield " + when);
        helper.assertTrue(ApprenticeBalance.current().dailyWage() == 3, "apprentice " + when);
        helper.assertTrue(ApprenticeRules.failChance(0) == 0.2 && NpcGrade.NORMAL.levelCap() == 45, "apprentice work and growth " + when);
        helper.assertTrue(ContestBalance.current().timeLimitMinutes() == 7, "story " + when);
        helper.assertTrue(TrainingBalance.current().roundSeconds() == 20, "training dummy " + when);
        helper.assertTrue(LegendTitleBalance.current().saveCooldownSeconds() == 60, "legend title " + when);
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void aReloadChangesTheWorldNumbersAndTheClientReceivesThem(GameTestHelper helper) {
        try {
            reload(helper, changed(helper));
            assertChanged(helper, "changed");
            helper.assertTrue(MobBalance.current().menciaLevel() == MobBalance.DEFAULT.menciaLevel(), "what was not edited stays");

            RegistryAccess access = helper.getLevel().registryAccess();
            CompoundTag sent = ReloadableDefinitions.encode(RegistryOps.create(NbtOps.INSTANCE, access));
            ReloadableDefinitions.receive(sent, access);
            for (ResourceKey<?> registry : WORLD) {
                helper.assertTrue(clientEntry(registry).equals(serverEntry(registry)), registry.location().getPath() + ": the client holds what the server uses");
            }
            helper.succeed();
        } finally {
            DefinitionOverlay.clearServer();
            DefinitionOverlay.clearClient();
        }
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void aBrokenOrMissingWorldFileKeepsTheLastGoodNumbers(GameTestHelper helper) {
        try {
            reload(helper, changed(helper));

            Map<ResourceKey<?>, Map<ResourceLocation, JsonElement>> bad = shipped(helper);
            edit(bad, ModDatapackRegistries.MOB, json -> json.addProperty("level_spread", 2.5));
            edit(bad, ModDatapackRegistries.STUN, json -> json.addProperty("life_fraction", 0.0));
            edit(bad, ModDatapackRegistries.SHIELD, json -> json.addProperty("raise_ticks", 6));
            edit(bad, ModDatapackRegistries.APPRENTICE, json -> {
                json.addProperty("slowest_seconds_per_piece", 10);
                json.addProperty("fastest_seconds_per_piece", 30);
            });
            edit(bad, ModDatapackRegistries.LEGEND_TITLE, json -> json.addProperty("resist_chance", 1.5));
            edit(bad, ModDatapackRegistries.STORY, json -> json.addProperty("contest_minutes", 0));
            edit(bad, ModDatapackRegistries.TRAINING_DUMMY, json -> json.addProperty("round_seconds", 0));
            reload(helper, bad);
            assertChanged(helper, "kept after a broken file");

            Map<ResourceKey<?>, Map<ResourceLocation, JsonElement>> missing = shipped(helper);
            WORLD.forEach(registry -> missing.get(registry).remove(BalanceData.ID));
            reload(helper, missing);
            assertChanged(helper, "kept after a missing file");
            helper.succeed();
        } finally {
            DefinitionOverlay.clearServer();
            DefinitionOverlay.clearClient();
        }
    }

    /** The window showed the old wage: paying after the reload charges nothing; paying the wage now shown works. */
    @GameTest(template = TestSupport.EMPTY)
    public static void aWageChangedByAReloadIsNotChargedUnseen(GameTestHelper helper) {
        ApprenticeSmith apprentice = null;
        try {
            ServerPlayer player = ApprenticeTests.smithOfLevel(helper, 50);
            apprentice = ApprenticeContractItem.hire(player, helper.absolutePos(ApprenticeTests.STAND)).orElseThrow();
            player.getInventory().add(new ItemStack(ModItems.GOLD_COIN.get(), 10));
            int shownWage = ApprenticeBalance.current().dailyWage();
            int daysBefore = apprentice.daysPaid();
            long balanceBefore = Wallet.balance(player);

            reload(helper, changed(helper));
            helper.assertFalse(apprentice.payDays(player, 1, shownWage, ApprenticeBalance.current().maxPaidDays()), "the old wage is refused");
            helper.assertTrue(Wallet.balance(player) == balanceBefore, "nothing was charged");
            helper.assertTrue(apprentice.daysPaid() == daysBefore, "no day was added");

            helper.assertTrue(apprentice.payDays(player, 1, ApprenticeBalance.current().dailyWage(), ApprenticeBalance.current().maxPaidDays()), "the wage now shown is paid");
            helper.assertTrue(apprentice.daysPaid() == daysBefore + 1, "one day was added");
            helper.assertTrue(balanceBefore - Wallet.balance(player) == 3L * com.orijua.mitofus.feature.economy.Money.IRON_PER_GOLD,
                    "at the new wage");
            helper.succeed();
        } finally {
            if (apprentice != null) {
                apprentice.discard();
            }
            DefinitionOverlay.clearServer();
            DefinitionOverlay.clearClient();
        }
    }

    /** The window showed 2 days ahead and a reload raised it to 10 with the same wage: a 10-day click from the old window charges nothing. */
    @GameTest(template = TestSupport.EMPTY)
    public static void daysAheadChangedByAReloadAreNotChargedUnseen(GameTestHelper helper) {
        ApprenticeSmith apprentice = null;
        try {
            Map<ResourceKey<?>, Map<ResourceLocation, JsonElement>> two = shipped(helper);
            edit(two, ModDatapackRegistries.APPRENTICE, json -> json.addProperty("max_paid_days", 2));
            reload(helper, two);
            ServerPlayer player = ApprenticeTests.smithOfLevel(helper, 50);
            apprentice = ApprenticeContractItem.hire(player, helper.absolutePos(ApprenticeTests.STAND)).orElseThrow();
            player.getInventory().add(new ItemStack(ModItems.GOLD_COIN.get(), 20));
            int wage = ApprenticeBalance.current().dailyWage();
            int shownMaxDays = ApprenticeBalance.current().maxPaidDays();
            int daysBefore = apprentice.daysPaid();
            long balanceBefore = Wallet.balance(player);

            Map<ResourceKey<?>, Map<ResourceLocation, JsonElement>> ten = shipped(helper);
            edit(ten, ModDatapackRegistries.APPRENTICE, json -> json.addProperty("max_paid_days", 10));
            reload(helper, ten);
            helper.assertTrue(ApprenticeBalance.current().dailyWage() == wage, "the wage did not change");
            helper.assertFalse(apprentice.payDays(player, 10, wage, shownMaxDays), "the old limit is refused");
            helper.assertTrue(Wallet.balance(player) == balanceBefore, "nothing was charged");
            helper.assertTrue(apprentice.daysPaid() == daysBefore, "no day was added");

            helper.assertTrue(apprentice.payDays(player, 10, wage, 10), "the limit now shown is paid");
            helper.assertTrue(apprentice.daysPaid() == 10, "up to the 10 days announced: " + apprentice.daysPaid());
            helper.assertTrue(balanceBefore - Wallet.balance(player)
                    == (long) (10 - daysBefore) * wage * com.orijua.mitofus.feature.economy.Money.IRON_PER_GOLD, "one wage per added day");
            helper.succeed();
        } finally {
            if (apprentice != null) {
                apprentice.discard();
            }
            DefinitionOverlay.clearServer();
            DefinitionOverlay.clearClient();
        }
    }
}
