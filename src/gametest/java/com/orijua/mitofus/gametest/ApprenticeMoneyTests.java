package com.orijua.mitofus.gametest;

import com.orijua.mitofus.Mitofus;
import com.orijua.mitofus.core.config.ApprenticeBalance;
import com.orijua.mitofus.core.config.TradeBalance;
import com.orijua.mitofus.core.registry.ModAttachments;
import com.orijua.mitofus.core.registry.ModDataComponents;
import com.orijua.mitofus.feature.economy.TradeGoods;
import com.orijua.mitofus.feature.economy.TradeRules;
import com.orijua.mitofus.feature.economy.TradeService;
import com.orijua.mitofus.feature.economy.TradeService.Result;
import com.orijua.mitofus.feature.equipment.ItemRating;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Unit;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Apprentice money (#113): his pieces sell at the apprentice share and within the master's daily limit. */
@GameTestHolder(Mitofus.MODID)
@PrefixGameTestTemplate(false)
public final class ApprenticeMoneyTests {
    private static final TradeBalance B = TradeBalances.preGold();

    private ApprenticeMoneyTests() {
    }

    /** An epic iron sword of +10 (reference 49 gold in the pre-gold scale), optionally an apprentice's. */
    private static ItemStack sword(boolean apprentice) {
        ItemStack stack = new ItemStack(Items.IRON_SWORD);
        stack.set(ModDataComponents.ITEM_RATING, ItemRating.EPIC);
        stack.set(ModDataComponents.ENHANCEMENT, 10);
        if (apprentice) {
            stack.set(ModDataComponents.APPRENTICE_MADE, Unit.INSTANCE);
        }
        return stack;
    }

    /** The default numbers with another daily limit per apprentice. */
    private static ApprenticeBalance withCap(int gold) {
        ApprenticeBalance d = ApprenticeBalance.DEFAULT;
        return new ApprenticeBalance(d.firstLevel(), d.levelsPerApprentice(), d.maxApprentices(), d.dailyWage(), d.maxPaidDays(),
                d.contractPrice(), d.slowestSecondsPerPiece(), d.fastestSecondsPerPiece(), d.namedChance(), d.semiNamedChance(),
                d.wageLevelStep(), d.wagePerStep(), d.sellShare(), gold);
    }

    private static void run(ApprenticeBalance apprentice, Runnable body) {
        TradeBalance.withOverride(B, () -> ApprenticeBalance.withOverride(apprentice, body));
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void anApprenticePieceSellsAtTheApprenticeShare(GameTestHelper helper) {
        run(withCap(1000), () -> {
            ServerPlayer player = TestSupport.fakePlayer(helper);
            ItemStack own = sword(false);
            ItemStack his = sword(true);
            long reference = TradeGoods.reference(his, B);
            long expected = TradeRules.sellPriceIron(reference, ApprenticeBalance.DEFAULT.sellShare(), 0, B);
            helper.assertTrue(TradeGoods.price(his, TradeService.saturation(player), 0, B) == expected, "the shown price uses his share");
            helper.assertTrue(expected < TradeGoods.price(own, TradeService.saturation(player), 0, B), "and pays less than the master's piece");
            player.getInventory().setItem(0, his);
            TradeService.Outcome outcome = TradeService.sell(player, 0, 0);
            helper.assertTrue(outcome.result() == Result.SOLD && outcome.paid() == expected, "sold for " + expected + ": " + outcome);
            helper.assertTrue(player.getData(ModAttachments.APPRENTICE_SALES).earnedOn(0) == expected, "counted against today's limit");
        });
        helper.succeed();
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void apprenticeSalesStopAtTheDailyLimitAndResetTheNextDay(GameTestHelper helper) {
        // 20 gold for a master with no apprentice hired (counted as one): one sword of about 14.7 gold fits, a second does not.
        run(withCap(20), () -> {
            ServerPlayer player = TestSupport.fakePlayer(helper);
            player.getInventory().setItem(0, sword(true));
            player.getInventory().setItem(1, sword(true));
            player.getInventory().setItem(2, sword(false));
            helper.assertTrue(TradeService.sell(player, 0, 0).result() == Result.SOLD, "the first fits");
            TradeService.Outcome second = TradeService.sell(player, 1, 0);
            helper.assertTrue(second.result() == Result.REFUSED
                    && second.refusal().orElse(null) == TradeRules.Refusal.APPRENTICE_LIMIT, "the second passes the limit: " + second);
            helper.assertTrue(player.getInventory().getItem(1).has(ModDataComponents.APPRENTICE_MADE), "and stays in the inventory");
            helper.assertTrue(TradeService.sell(player, 2, 0).result() == Result.SOLD, "the master's own pieces have no limit");
            helper.assertTrue(TradeService.sell(player, 1, 1).result() == Result.SOLD, "the next day it sells");
        });
        helper.succeed();
    }
}
