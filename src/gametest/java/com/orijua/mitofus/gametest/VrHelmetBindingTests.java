package com.orijua.mitofus.gametest;

import com.orijua.mitofus.Mitofus;
import com.orijua.mitofus.core.config.VrHelmetBalance;
import com.orijua.mitofus.core.registry.ModAttachments;
import com.orijua.mitofus.core.registry.ModDataComponents;
import com.orijua.mitofus.core.registry.ModItems;
import com.orijua.mitofus.feature.character.CharacterVault;
import com.orijua.mitofus.feature.character.WorldSide;
import com.orijua.mitofus.feature.economy.VrHelmetUnbind;
import com.orijua.mitofus.feature.economy.VrHelmetUnbind.Result;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.Optional;

/** VrHelmets bound to their owner: bound on the first use, closed to everybody else, kept in the item, unbound at the terminal. */
@GameTestHolder(Mitofus.MODID)
@PrefixGameTestTemplate(false)
public final class VrHelmetBindingTests {
    private VrHelmetBindingTests() {
    }

    private static ServerPlayer terminalUser(GameTestHelper helper, long iron) {
        ServerPlayer player = TestSupport.fakePlayer(helper);
        player.setData(ModAttachments.CHARACTER_VAULT.get(), new CharacterVault(Optional.of(WorldSide.REAL), Optional.empty()));
        TestSupport.setIron(player, iron);
        return player;
    }

    private static ItemStack bound(net.minecraft.world.item.Item item) {
        ItemStack stack = new ItemStack(item);
        stack.set(ModDataComponents.VR_HELMET_OWNER.get(), java.util.UUID.randomUUID());
        return stack;
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void unbindingChargesThePriceAndLeavesItWithoutOwner(GameTestHelper helper) {
        VrHelmetTests.outsideMitofus(helper, () -> {
            ServerPlayer player = terminalUser(helper, 10_000L);
            ItemStack helmet = bound(ModItems.HELMET.get());
            helper.assertTrue(VrHelmetUnbind.unbind(player, helmet, VrHelmetBalance.DEFAULT) == Result.UNBOUND, "unbound");
            helper.assertTrue(com.orijua.mitofus.feature.economy.Wallet.purse(player).iron() == 10_000L - 700L, "200 % of the price of 350");
            helper.assertFalse(helmet.has(ModDataComponents.VR_HELMET_OWNER.get()), "no owner left");
            helper.assertTrue(VrHelmetUnbind.unbind(player, helmet, VrHelmetBalance.DEFAULT) == Result.NOT_BOUND, "an unbound one is not charged");
            helper.assertTrue(com.orijua.mitofus.feature.economy.Wallet.purse(player).iron() == 10_000L - 700L, "nothing more charged");
        });
        helper.succeed();
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void unbindingNeedsTheMoneyAndIsFreeAtZeroPercent(GameTestHelper helper) {
        VrHelmetTests.outsideMitofus(helper, () -> {
            ServerPlayer poor = terminalUser(helper, 699L);
            ItemStack helmet = bound(ModItems.HELMET.get());
            helper.assertTrue(VrHelmetUnbind.unbind(poor, helmet, VrHelmetBalance.DEFAULT) == Result.NOT_ENOUGH, "one iron short");
            helper.assertTrue(helmet.has(ModDataComponents.VR_HELMET_OWNER.get()) && com.orijua.mitofus.feature.economy.Wallet.purse(poor).iron() == 699L, "nothing changed");
            VrHelmetBalance free = new VrHelmetBalance(0, 1000);
            helper.assertTrue(VrHelmetUnbind.unbind(poor, helmet, free) == Result.UNBOUND && com.orijua.mitofus.feature.economy.Wallet.purse(poor).iron() == 699L, "free at 0 %");
        });
        helper.succeed();
    }
}
