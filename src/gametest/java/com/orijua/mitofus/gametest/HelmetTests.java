package com.orijua.mitofus.gametest;

import com.orijua.mitofus.Mitofus;
import com.orijua.mitofus.core.registry.ModBlocks;
import com.orijua.mitofus.core.registry.ModAttachments;
import com.orijua.mitofus.core.registry.ModDataComponents;
import com.orijua.mitofus.core.registry.ModItems;
import com.orijua.mitofus.feature.character.CharacterSnapshot;
import com.orijua.mitofus.feature.character.CharacterVault;
import com.orijua.mitofus.feature.character.Characters;
import com.orijua.mitofus.feature.character.WorldSide;
import com.orijua.mitofus.feature.vrhelmet.VrHelmetRules;
import com.orijua.mitofus.feature.vrhelmet.VrHelmetService;
import com.orijua.mitofus.feature.vrhelmet.VrHelmetService.Begin;
import com.orijua.mitofus.feature.vrhelmet.VrHelmetTier;
import com.orijua.mitofus.feature.fatigue.FatigueService;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.Optional;
import java.util.UUID;

/** The connection helmet: putting it on lays the body down where you stand, and the body goes away (returning the helmet) when you leave. */
@GameTestHolder(Mitofus.MODID)
@PrefixGameTestTemplate(false)
public final class HelmetTests {
    private HelmetTests() {
    }

    /** The real world is the test level and another level plays Mitofus, so putting the helmet on is possible. */
    private static void lying(GameTestHelper helper, Runnable body) {
        net.minecraft.server.level.ServerLevel other = VrHelmetTests.otherLevel(helper);
        if (other == null) {
            helper.fail("BLOCKED: no second level to play Mitofus");
            return;
        }
        try {
            com.orijua.mitofus.feature.world.MitofusWorld.standIn(other);
            TestSupport.withAllDefaults(body);
        } finally {
            com.orijua.mitofus.feature.world.MitofusWorld.restoreStandIn();
        }
    }

    private static BlockPos bodyPos(GameTestHelper helper, ServerPlayer player) {
        return player.blockPosition();
    }

    private static void onSolidGround(GameTestHelper helper, ServerPlayer player) {
        helper.getLevel().setBlock(player.blockPosition().below(), Blocks.STONE.defaultBlockState(), 3);
        helper.getLevel().setBlock(player.blockPosition(), Blocks.AIR.defaultBlockState(), 3);
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void theBodyIsNotPlacedDuringTheWait(GameTestHelper helper) {
        ServerPlayer player = TestSupport.fakePlayer(helper);
        onSolidGround(helper, player);
        FatigueService.setEnergy(player, 1.0);
        lying(helper, () -> {
            ItemStack helmet = new ItemStack(ModItems.ADVANCED_HELMET.get());
            BlockPos pos = bodyPos(helper, player);
            helper.assertTrue(VrHelmetService.putOn(player, helmet, VrHelmetTier.ADVANCED) == Begin.STARTED, "the connection starts");
            helper.assertTrue(helmet.isEmpty(), "the helmet is held during the wait");
            helper.assertFalse(TestSupport.hasBody(helper, pos), "no body during the wait: it would push the player");
            VrHelmetTests.tickMany(player, VrHelmetRules.CONNECT_TICKS - 1);
            helper.assertTrue(VrHelmetService.isConnecting(player) && !TestSupport.hasBody(helper, pos), "still no body one tick before the end");
            // The body appearing after the real dimension crossing needs a real connection (a fake player has none): manual test.
            VrHelmetService.cancel(player, false);
            helper.assertTrue(player.getInventory().countItem(ModItems.ADVANCED_HELMET.get()) == 1, "cancelling gives the helmet back");
        });
        helper.succeed();
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void disconnectingTakesTheBodyAwayAndGivesTheHelmetBack(GameTestHelper helper) {
        ServerPlayer player = TestSupport.fakePlayer(helper);
        BlockPos at = new BlockPos(0, 1, 1);
        com.orijua.mitofus.feature.vrhelmet.SleepingBody.spawn(helper.getLevel(), helper.absolutePos(at), VrHelmetTier.ADVANCED, player.getUUID(), 0.0f);
        player.setData(com.orijua.mitofus.core.registry.ModAttachments.VR_HELMET_TIER.get(), VrHelmetTier.ADVANCED);
        FatigueService.setEnergy(player, 1.0);
        BlockPos landing = helper.absolutePos(new BlockPos(1, 1, 1));
        VrHelmetTests.inMitofus(helper, landing, () -> TestSupport.withAllDefaults(() -> {
            helper.assertTrue(VrHelmetService.connect(player, net.minecraft.core.GlobalPos.of(helper.getLevel().dimension(), helper.absolutePos(at))), "it connects");
            helper.assertTrue(VrHelmetService.disconnect(player, VrHelmetService.Reason.MANUAL), "disconnecting works");
            helper.assertFalse(TestSupport.hasBody(helper, helper.absolutePos(at)), "the body is gone");
            helper.assertTrue(player.getInventory().countItem(ModItems.ADVANCED_HELMET.get()) == 1, "the helmet is back in the inventory");
            ItemStack back = ItemStack.EMPTY;
            for (ItemStack stack : player.getInventory().items) {
                if (stack.is(ModItems.ADVANCED_HELMET.get())) {
                    back = stack;
                }
            }
            helper.assertTrue(player.getUUID().equals(back.get(ModDataComponents.VR_HELMET_OWNER.get())), "still bound to its owner");
        }));
        helper.succeed();
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void cancellingTheWaitGivesTheHelmetBack(GameTestHelper helper) {
        ServerPlayer player = TestSupport.fakePlayer(helper);
        onSolidGround(helper, player);
        FatigueService.setEnergy(player, 1.0);
        lying(helper, () -> {
            ItemStack helmet = new ItemStack(ModItems.HELMET.get());
            BlockPos pos = bodyPos(helper, player);
            helper.assertTrue(VrHelmetService.putOn(player, helmet, VrHelmetTier.BASIC) == Begin.STARTED, "the connection starts");
            VrHelmetService.cancel(player, false);
            helper.assertFalse(VrHelmetService.isConnecting(player), "the wait is over");
            helper.assertFalse(TestSupport.hasBody(helper, pos), "the body is gone");
            helper.assertTrue(player.getInventory().countItem(ModItems.HELMET.get()) == 1, "and the helmet is back");
        });
        helper.succeed();
    }

    /** A bound, named helmet in hand, as a player would hold it. */
    private static ItemStack boundNamedHelmet(ServerPlayer player) {
        ItemStack helmet = new ItemStack(ModItems.HELMET.get());
        helmet.set(DataComponents.CUSTOM_NAME, Component.literal("Personal helmet"));
        helmet.set(ModDataComponents.VR_HELMET_OWNER.get(), player.getUUID());
        player.getInventory().setItem(player.getInventory().selected, helmet);
        return helmet;
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void cancellingReturnsTheExactHelmetOnlyOnce(GameTestHelper helper) {
        ServerPlayer player = TestSupport.fakePlayer(helper);
        onSolidGround(helper, player);
        FatigueService.setEnergy(player, 1.0);
        ItemStack helmet = boundNamedHelmet(player);
        CompoundTag before = CharacterSnapshot.capture(player);
        lying(helper, () -> {
            helper.assertTrue(VrHelmetService.putOn(player, helmet, VrHelmetTier.BASIC) == Begin.STARTED, "the connection starts");
            VrHelmetService.cancel(player, false);
            VrHelmetService.cancel(player, false);
            helper.assertTrue(CharacterSnapshot.capture(player).equals(before), "the same helmet, name and owner included, is back once");
        });
        helper.succeed();
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void stoppingTheServerReturnsTheHeldHelmetBeforeTheSave(GameTestHelper helper) {
        ServerPlayer player = TestSupport.fakePlayer(helper);
        onSolidGround(helper, player);
        FatigueService.setEnergy(player, 1.0);
        ItemStack helmet = boundNamedHelmet(player);
        CompoundTag before = CharacterSnapshot.capture(player);
        lying(helper, () -> {
            helper.assertTrue(VrHelmetService.putOn(player, helmet, VrHelmetTier.BASIC) == Begin.STARTED, "the connection starts");
            helper.assertFalse(CharacterSnapshot.capture(player).equals(before), "the helmet is held during the wait");
            VrHelmetService.refundPendingHelmets(java.util.List.of(player));
            VrHelmetService.forgetAllConnections();
            helper.assertFalse(VrHelmetService.isConnecting(player), "the wait is over");
            helper.assertTrue(CharacterSnapshot.capture(player).equals(before), "what the final save would write holds the exact helmet");
            VrHelmetService.refundPendingHelmets(java.util.List.of(player));
            VrHelmetService.cancel(player, false);
            helper.assertTrue(CharacterSnapshot.capture(player).equals(before), "nothing is returned twice");
        });
        helper.succeed();
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void loggingOutReturnsTheHeldHelmetOnce(GameTestHelper helper) {
        ServerPlayer player = TestSupport.fakePlayer(helper);
        onSolidGround(helper, player);
        FatigueService.setEnergy(player, 1.0);
        ItemStack helmet = boundNamedHelmet(player);
        CompoundTag before = CharacterSnapshot.capture(player);
        lying(helper, () -> {
            helper.assertTrue(VrHelmetService.putOn(player, helmet, VrHelmetTier.BASIC) == Begin.STARTED, "the connection starts");
            net.neoforged.neoforge.common.NeoForge.EVENT_BUS.post(new net.neoforged.neoforge.event.entity.player.PlayerEvent.PlayerLoggedOutEvent(player));
            VrHelmetService.refundPendingHelmets(java.util.List.of(player));
            helper.assertTrue(CharacterSnapshot.capture(player).equals(before), "the exact helmet is back once");
        });
        helper.succeed();
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void aFullInventoryDropsTheExactHelmetOnStop(GameTestHelper helper) {
        ServerPlayer player = TestSupport.fakePlayer(helper);
        onSolidGround(helper, player);
        FatigueService.setEnergy(player, 1.0);
        ItemStack helmet = boundNamedHelmet(player);
        lying(helper, () -> {
            helper.assertTrue(VrHelmetService.putOn(player, helmet, VrHelmetTier.BASIC) == Begin.STARTED, "the connection starts");
            for (int slot = 0; slot < player.getInventory().items.size(); slot++) {
                if (player.getInventory().items.get(slot).isEmpty()) {
                    player.getInventory().items.set(slot, new ItemStack(Blocks.DIRT));
                }
            }
            VrHelmetService.refundPendingHelmets(java.util.List.of(player));
            helper.assertTrue(player.getInventory().countItem(ModItems.HELMET.get()) == 0, "no room in the inventory");
            java.util.List<net.minecraft.world.entity.item.ItemEntity> dropped = helper.getLevel().getEntitiesOfClass(
                    net.minecraft.world.entity.item.ItemEntity.class, new net.minecraft.world.phys.AABB(player.blockPosition()).inflate(4),
                    e -> e.getItem().is(ModItems.HELMET.get()));
            helper.assertTrue(dropped.size() == 1, "exactly one helmet is dropped");
            ItemStack item = dropped.get(0).getItem();
            helper.assertTrue(item.getCount() == 1 && Component.literal("Personal helmet").equals(item.get(DataComponents.CUSTOM_NAME))
                    && player.getUUID().equals(item.get(ModDataComponents.VR_HELMET_OWNER.get())), "with its name and owner");
            dropped.get(0).discard();
        });
        helper.succeed();
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void anUnreadableCharacterLeavesTheExactHelmetInHand(GameTestHelper helper) {
        ServerPlayer player = TestSupport.fakePlayer(helper);
        onSolidGround(helper, player);
        FatigueService.setEnergy(player, 1.0);
        ItemStack helmet = new ItemStack(ModItems.HELMET.get());
        helmet.set(DataComponents.CUSTOM_NAME, Component.literal("Personal helmet"));
        player.getInventory().setItem(player.getInventory().selected, helmet);
        CompoundTag live = CharacterSnapshot.capture(player);
        ListTag invalid = new ListTag();
        invalid.add(StringTag.valueOf("unreadable entry"));
        CompoundTag malformed = live.copy();
        malformed.put("inventory", invalid);
        CharacterVault vault = CharacterVault.of(WorldSide.REAL, malformed);
        player.setData(ModAttachments.CHARACTER_VAULT.get(), vault);

        lying(helper, () -> {
            try {
                helper.assertTrue(VrHelmetService.putOn(player, helmet, VrHelmetTier.BASIC) == Begin.UNREADABLE_CHARACTER,
                        "preflight refuses before taking the helmet");
                helper.assertFalse(VrHelmetService.isConnecting(player), "no countdown starts");
                helper.assertFalse(TestSupport.hasBody(helper, bodyPos(helper, player)), "no body is placed");
                helper.assertTrue(CharacterSnapshot.capture(player).equals(live), "the named helmet is still in hand");
                helper.assertTrue(Characters.vault(player).equals(vault), "preflight keeps the raw stored character");
            } finally {
                VrHelmetService.cancel(player, false);
            }
        });
        helper.succeed();
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void aHelmetOfAnotherPlayerDoesNothing(GameTestHelper helper) {
        ServerPlayer player = TestSupport.fakePlayer(helper);
        onSolidGround(helper, player);
        FatigueService.setEnergy(player, 1.0);
        lying(helper, () -> {
            ItemStack helmet = new ItemStack(ModItems.HELMET.get());
            helmet.set(ModDataComponents.VR_HELMET_OWNER.get(), UUID.randomUUID());
            helper.assertTrue(VrHelmetService.putOn(player, helmet, VrHelmetTier.BASIC) == Begin.NOT_YOURS, "it is not theirs");
            helper.assertTrue(helmet.getCount() == 1, "the helmet stays in hand");
            helper.assertFalse(TestSupport.hasBody(helper, bodyPos(helper, player)), "and no body is left");
            helper.assertFalse(VrHelmetService.isConnecting(player), "nothing starts");
        });
        helper.succeed();
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void thereMustBeRoomToLieDown(GameTestHelper helper) {
        ServerPlayer player = TestSupport.fakePlayer(helper);
        onSolidGround(helper, player);
        FatigueService.setEnergy(player, 1.0);
        lying(helper, () -> {
            helper.getLevel().setBlock(bodyPos(helper, player), Blocks.STONE.defaultBlockState(), 3);
            ItemStack helmet = new ItemStack(ModItems.HELMET.get());
            helper.assertTrue(VrHelmetService.putOn(player, helmet, VrHelmetTier.BASIC) == Begin.NO_ROOM, "no room in a solid block");
            helper.assertTrue(helmet.getCount() == 1, "the helmet stays in hand");
        });
        helper.succeed();
    }
}
