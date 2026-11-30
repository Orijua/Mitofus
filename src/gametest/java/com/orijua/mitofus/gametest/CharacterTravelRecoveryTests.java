package com.orijua.mitofus.gametest;

import com.mojang.authlib.GameProfile;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.orijua.mitofus.Mitofus;
import java.util.List;
import net.minecraft.world.item.component.ItemContainerContents;
import com.orijua.mitofus.feature.progression.ProgressionService;
import com.orijua.mitofus.feature.progression.PlayerStats;
import com.orijua.mitofus.core.registry.ModDataComponents;
import com.orijua.mitofus.feature.quest.PlayerQuests;
import com.orijua.mitofus.feature.quest.QuestService;
import com.orijua.mitofus.feature.vrhelmet.LogoutRules;
import com.orijua.mitofus.feature.vrhelmet.LogoutService;
import net.minecraft.resources.ResourceLocation;
import com.orijua.mitofus.core.config.FatigueBalance;
import com.orijua.mitofus.core.registry.ModAttachments;
import com.orijua.mitofus.feature.character.CharacterSnapshot;
import com.orijua.mitofus.feature.character.CharacterVault;
import com.orijua.mitofus.feature.character.Characters;
import com.orijua.mitofus.feature.character.WorldSide;
import com.orijua.mitofus.feature.fatigue.FatigueService;
import com.orijua.mitofus.feature.vrhelmet.VrHelmetService;
import com.orijua.mitofus.feature.vrhelmet.VrHelmetState;
import com.orijua.mitofus.feature.vrhelmet.WorldSeparation;
import io.netty.channel.embedded.EmbeddedChannel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.TagParser;
import net.minecraft.network.Connection;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.protocol.game.ClientboundContainerSetContentPacket;
import net.minecraft.network.protocol.game.ServerboundPlayerActionPacket;
import net.minecraft.server.level.ClientInformation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.EntityTravelToDimensionEvent;
import net.neoforged.neoforge.event.entity.living.MobEffectEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.network.handling.ServerPayloadContext;

import java.util.UUID;
import java.util.ArrayList;
import java.util.function.Supplier;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Consumer;

@GameTestHolder(Mitofus.MODID)
@PrefixGameTestTemplate(false)
public final class CharacterTravelRecoveryTests {
    private CharacterTravelRecoveryTests() {
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void travelCallbacksKeepTheirOutgoingInventoryChanges(GameTestHelper helper) {
        ServerLevel outside = VrHelmetTests.otherLevel(helper);
        helper.assertTrue(outside != null, "the test requires a second dimension");
        ServerPlayer player = travelPlayer(helper, new int[1]);
        player.setData(ModAttachments.CHARACTER_VAULT.get(), CharacterVault.of(WorldSide.MITOFUS, CharacterSnapshot.empty()));
        player.setData(ModAttachments.VR_HELMET.get(), connected(outside));
        player.getInventory().setItem(8, new ItemStack(Items.APPLE, 4));
        CompoundTag[] afterCallback = new CompoundTag[1];
        Consumer<PlayerEvent.PlayerChangedDimensionEvent> mutate = event -> {
            if (event.getEntity() == player && event.getTo().equals(outside.dimension())) {
                player.getInventory().setItem(8, ItemStack.EMPTY);
                player.getInventory().setItem(9, new ItemStack(Items.GOLD_INGOT, 2));
                player.getEnderChestInventory().setItem(26, new ItemStack(Items.AMETHYST_SHARD, 3));
                afterCallback[0] = CharacterSnapshot.capture(player);
            }
        };
        NeoForge.EVENT_BUS.addListener(mutate);
        try {
            VrHelmetTests.inMitofus(helper, player.blockPosition(), () -> {
                helper.assertTrue(VrHelmetService.disconnect(player, VrHelmetService.Reason.MANUAL), "the trip succeeds");
                helper.assertTrue(afterCallback[0] != null, "the real dimension callback ran");
                helper.assertTrue(Characters.vault(player).stored().orElseThrow().equals(afterCallback[0]),
                        "the outgoing snapshot preserves additions and removals during the callback");
                helper.assertFalse(player.getInventory().contains(new ItemStack(Items.GOLD_INGOT)),
                        "an outgoing grant must not appear in the real inventory");
            });
        } finally {
            NeoForge.EVENT_BUS.unregister(mutate);
            player.discard();
        }
        helper.succeed();
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void silentApplyMismatchCannotCommit(GameTestHelper helper) {
        ServerLevel outside = VrHelmetTests.otherLevel(helper);
        helper.assertTrue(outside != null, "the test requires a second dimension");
        ServerPlayer player = travelPlayer(helper, new int[1]);
        CharacterVault vault = CharacterVault.of(WorldSide.MITOFUS, CharacterSnapshot.empty());
        player.setData(ModAttachments.CHARACTER_VAULT.get(), vault);
        player.setData(ModAttachments.VR_HELMET.get(), connected(outside));
        player.getInventory().setItem(0, new ItemStack(Items.APPLE, 4));
        CompoundTag outgoing = CharacterSnapshot.capture(player);
        Characters.applierForTests((target, tag) -> target.getInventory().setItem(0, new ItemStack(Items.DIRT)));
        try {
            VrHelmetTests.inMitofus(helper, player.blockPosition(), () -> {
                helper.assertFalse(VrHelmetService.disconnect(player, VrHelmetService.Reason.MANUAL),
                        "a successful return from apply cannot publish the wrong inventory");
                helper.assertTrue(vault.equals(Characters.vault(player)), "the inactive raw tag survived");
                helper.assertTrue(outgoing.equals(CharacterSnapshot.capture(player)), "the outgoing player was restored");
            });
        } finally {
            Characters.applierForTests(null);
            player.discard();
        }
        helper.succeed();
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void unknownEffectDoesNotInvalidateEssentialState(GameTestHelper helper) throws CommandSyntaxException {
        ServerPlayer player = TestSupport.fakePlayer(helper);
        CompoundTag raw = TagParser.parseTag("""
                {inventory:[{Slot:0b,id:'minecraft:apple',count:4}],ender_chest:[{Slot:26b,id:'minecraft:emerald',count:2}],
                 effects:[{id:'minecraft:missing_effect',duration:30}]}
                """);
        helper.assertTrue(CharacterSnapshot.isReadable(raw, player.registryAccess()), "the missing effect is optional");
        CharacterSnapshot.apply(player, raw);
        helper.assertTrue(player.getInventory().countItem(Items.APPLE) == 4
                        && player.getEnderChestInventory().countItem(Items.EMERALD) == 2,
                "inventory and Ender Chest remain readable");
        helper.succeed();
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void vetoedEffectIsSkippedButAnUnsafeResidualCannotCross(GameTestHelper helper) {
        ServerLevel outside = VrHelmetTests.otherLevel(helper);
        helper.assertTrue(outside != null, "the test requires a second dimension");
        ServerPlayer player = travelPlayer(helper, new int[1]);
        ServerPlayer snapshotPlayer = TestSupport.fakePlayer(helper);
        snapshotPlayer.addEffect(new MobEffectInstance(MobEffects.NIGHT_VISION, 200));
        snapshotPlayer.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 120));
        CharacterVault vault = CharacterVault.of(WorldSide.MITOFUS, CharacterSnapshot.capture(snapshotPlayer));
        player.setData(ModAttachments.CHARACTER_VAULT.get(), vault);
        player.setData(ModAttachments.VR_HELMET.get(), connected(outside));
        player.addEffect(new MobEffectInstance(MobEffects.DIG_SPEED, 180));
        Consumer<MobEffectEvent.Remove> refuseRemoval = event -> {
            if (event.getEntity() == player && event.getEffect() == MobEffects.DIG_SPEED) {
                event.setCanceled(true);
            }
        };
        Consumer<MobEffectEvent.Applicable> refuseAddition = event -> {
            if (event.getEntity() == player && event.getEffectInstance().getEffect() == MobEffects.NIGHT_VISION) {
                event.setResult(MobEffectEvent.Applicable.Result.DO_NOT_APPLY);
            }
        };
        try {
            VrHelmetTests.inMitofus(helper, player.blockPosition(), () -> {
                NeoForge.EVENT_BUS.addListener(refuseRemoval);
                try {
                    helper.assertFalse(VrHelmetService.disconnect(player, VrHelmetService.Reason.MANUAL), "the residual effect cannot cross");
                    helper.assertTrue(!Characters.unsettled(player) && player.hasEffect(MobEffects.DIG_SPEED),
                            "rollback can keep the exact expected effect without removing it");
                    helper.assertTrue(vault.equals(Characters.vault(player)), "the inactive snapshot was not changed");
                } finally {
                    NeoForge.EVENT_BUS.unregister(refuseRemoval);
                }
                NeoForge.EVENT_BUS.addListener(refuseAddition);
                try {
                    helper.assertTrue(VrHelmetService.disconnect(player, VrHelmetService.Reason.MANUAL), "a refused addition does not block travel");
                    helper.assertTrue(player.hasEffect(MobEffects.MOVEMENT_SPEED) && !player.hasEffect(MobEffects.NIGHT_VISION)
                            && !player.hasEffect(MobEffects.DIG_SPEED), "only accepted incoming effects are active");
                } finally {
                    NeoForge.EVENT_BUS.unregister(refuseAddition);
                }
            });
        } finally {
            player.discard();
        }
        helper.succeed();
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void exhaustedPlayerCannotUseMitofusItemsOutside(GameTestHelper helper) {
        ServerLevel outside = VrHelmetTests.otherLevel(helper);
        helper.assertTrue(outside != null, "the test requires a second dimension");
        int[] disconnects = {0};
        ServerPlayer player = travelPlayer(helper, disconnects);
        CompoundTag unreadable = new CompoundTag();
        unreadable.putString("inventory", "unreadable");
        CharacterVault original = CharacterVault.of(WorldSide.MITOFUS, unreadable);
        player.setData(ModAttachments.CHARACTER_VAULT.get(), original);
        player.getInventory().setItem(0, new ItemStack(Items.APPLE, 4));
        player.setData(ModAttachments.VR_HELMET.get(), connected(outside));

        try {
            TestSupport.inFatigue(helper, true, () -> {
                FatigueService.setEnergy(player, 0);
                for (int i = 0; i <= FatigueBalance.DEFAULT.graceSeconds(); i++) {
                    FatigueService.tickSecond(player);
                }
                helper.assertTrue(Characters.vault(player).stored().orElseThrow().equals(unreadable),
                        "the original unreadable real character is preserved");
                helper.assertTrue(player.level() == helper.getLevel(), "unreadable real snapshot prevents physical exit");
                helper.assertTrue(disconnects[0] == 1 && Characters.unsettled(player), "forced exit suspends the session");
                ItemEntity item = new ItemEntity(player.level(), player.getX(), player.getY(), player.getZ(), new ItemStack(Items.DIAMOND));
                item.playerTouch(player);
                helper.assertTrue(rightClickDenied(player) && player.getInventory().countItem(Items.DIAMOND) == 0,
                        "item use and pickup are both blocked during recovery");
                var drop = new ServerboundPlayerActionPacket(ServerboundPlayerActionPacket.Action.DROP_ITEM,
                        BlockPos.ZERO, Direction.DOWN);
                helper.assertFalse(player.connection.shouldHandleMessage(drop), "pending recovery blocks inventory packets");
                var context = new ServerPayloadContext(player.connection, Mitofus.id("recovery_test"));
                context.enqueueWork(() -> player.getInventory().clearContent()).join();
                helper.assertTrue(player.getInventory().countItem(Items.APPLE) == 4, "queued play payloads cannot touch the inventory");
                Supplier<ItemStack> actionWithResult = () -> player.getInventory().removeItem(0, 4);
                helper.assertTrue(context.enqueueWork(actionWithResult).isCompletedExceptionally()
                                && player.getInventory().countItem(Items.APPLE) == 4,
                        "a blocked result is cancelled rather than returning a null success");
                helper.assertTrue(NeoForge.EVENT_BUS.post(new LivingDeathEvent(player, player.damageSources().generic())).isCanceled(),
                        "pending recovery cannot lose the provisional inventory via death");
                FatigueService.tickSecond(player);
                helper.assertTrue(disconnects[0] == 1, "ticking cannot trigger another forced exit");
            });
        } finally {
            player.discard();
        }
        helper.succeed();
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void forcedExitRetriesOnlyOnLoginAndDoesNotRefillFatigue(GameTestHelper helper) {
        ServerLevel outside = VrHelmetTests.otherLevel(helper);
        helper.assertTrue(outside != null, "the test requires a second dimension");
        int[] disconnects = {0};
        ServerPlayer player = travelPlayer(helper, disconnects);
        player.setData(ModAttachments.CHARACTER_VAULT.get(), CharacterVault.of(WorldSide.MITOFUS, CharacterSnapshot.empty()));
        player.getInventory().setItem(0, new ItemStack(Items.EMERALD, 4));
        player.setData(ModAttachments.VR_HELMET.get(), connected(outside));
        int[] denied = {0};
        Consumer<EntityTravelToDimensionEvent> refuse = event -> {
            if (event.getEntity().getUUID().equals(player.getUUID())) {
                denied[0]++;
                event.setCanceled(true);
            }
        };
        try {
            TestSupport.inFatigue(helper, true, () -> {
                NeoForge.EVENT_BUS.addListener(refuse);
                try {
                    helper.assertFalse(VrHelmetService.disconnect(player, VrHelmetService.Reason.FATIGUE), "the first exit is refused");
                    FatigueService.tickSecond(player);
                    helper.assertTrue(denied[0] == 1 && disconnects[0] == 1, "ticking cannot repeat the refused exit");
                    CompoundTag saved = player.saveWithoutId(new CompoundTag());
                    player.load(saved);
                    helper.assertFalse(Characters.recoverOnLogin(player), "the blocked exit refuses admission");
                    helper.assertTrue(denied[0] == 2 && Characters.unsettled(player), "one failed attempt in this admission");
                } finally {
                    NeoForge.EVENT_BUS.unregister(refuse);
                }
                FatigueService.setEnergy(player, 0);
                player.setData(ModAttachments.FATIGUE_AWAY_SINCE.get(), 1L);
                helper.assertTrue(Characters.recoverOnLogin(player), "admission succeeds once travel is possible");
                FatigueService.onLogin(player);
                helper.assertTrue(FatigueService.energy(player) == 0, "offline time in Mitofus does not refill fatigue");
                helper.assertTrue(player.level() == outside && !Characters.unsettled(player), "the forced exit commits on the real side");
                helper.assertTrue(player.getInventory().countItem(Items.EMERALD) == 0,
                        "Mitofus items are not exposed in the real world after the helmet is returned");
                helper.assertTrue(Characters.vault(player).stored().orElseThrow().getList("inventory", 10).size() == 1,
                        "the outgoing inventory was preserved");
            });
        } finally {
            player.discard();
        }
        helper.succeed();
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void unreadableVitalsAreRejectedBeforeAnyStackMoves(GameTestHelper helper) throws CommandSyntaxException {
        var player = TestSupport.fakePlayer(helper);
        for (String data : new String[]{
                "effects:['invalid']",
                "food:{foodLevel:'invalid'}",
                "food:{foodLevel:12.5d}",
                "health:'invalid'"
        }) {
            CompoundTag raw = TagParser.parseTag("{inventory:[],ender_chest:[]," + data + "}");
            helper.assertFalse(CharacterSnapshot.isReadable(raw, player.registryAccess()), "refuse malformed vitals " + data);
        }
        helper.succeed();
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void ambiguousChangesDuringAReturnRemainProtectedAfterReload(GameTestHelper helper) {
        ServerLevel outside = VrHelmetTests.otherLevel(helper);
        helper.assertTrue(outside != null, "the test requires a second dimension");
        ServerPlayer player = travelPlayer(helper, new int[1]);
        CharacterVault vault = CharacterVault.of(WorldSide.MITOFUS, CharacterSnapshot.empty());
        player.setData(ModAttachments.CHARACTER_VAULT.get(), vault);
        player.setData(ModAttachments.VR_HELMET.get(), connected(outside));
        player.getInventory().setItem(0, new ItemStack(Items.APPLE, 4));
        CompoundTag outgoing = CharacterSnapshot.capture(player);
        Consumer<PlayerEvent.PlayerChangedDimensionEvent> mutate = event -> {
            if (event.getEntity() == player && event.getTo().equals(helper.getLevel().dimension())) {
                player.getInventory().setItem(8, new ItemStack(Items.GOLD_INGOT, 2));
            }
        };
        NeoForge.EVENT_BUS.addListener(mutate);
        Characters.applierForTests((target, tag) -> {
            target.getInventory().setItem(0, new ItemStack(Items.DIRT));
            throw new IllegalStateException("test: partial apply before return");
        });
        try {
            VrHelmetTests.inMitofus(helper, player.blockPosition(), () -> {
                helper.assertFalse(VrHelmetService.disconnect(player, VrHelmetService.Reason.MANUAL), "a mixed change cannot commit");
                helper.assertTrue(player.level() == helper.getLevel() && Characters.unsettled(player), "physical return did not release the player");
                CompoundTag state = (CompoundTag) Characters.vault(player).recovery().orElseThrow();
                helper.assertTrue(state.getBoolean("requires_review") && state.getCompound("outgoing").equals(outgoing),
                        "the original remains authoritative pending operator review");
                helper.assertTrue(vault.stored().equals(Characters.vault(player).stored()), "the inactive tag is also preserved");
                ServerPlayer fresh = travelPlayer(helper, new int[1]);
                try {
                    fresh.load(player.saveWithoutId(new CompoundTag()));
                    helper.assertFalse(Characters.recoverOnLogin(fresh), "one login cannot discard unattributed changes");
                    helper.assertTrue(fresh.getInventory().countItem(Items.GOLD_INGOT) == 2,
                            "the observed item survives in the protected live save");
                } finally {
                    fresh.discard();
                }
            });
        } finally {
            Characters.applierForTests(null);
            NeoForge.EVENT_BUS.unregister(mutate);
            player.discard();
        }
        helper.succeed();
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void healthFailureRollsBackBeforePublishingEitherCharacter(GameTestHelper helper) {
        ServerLevel outside = VrHelmetTests.otherLevel(helper);
        helper.assertTrue(outside != null, "the test requires a second dimension");
        int[] disconnects = {0};
        AtomicBoolean failHealth = new AtomicBoolean();
        ServerPlayer player = travelPlayer(helper, disconnects, failHealth);
        ItemStack named = new ItemStack(Items.IRON_PICKAXE);
        named.set(DataComponents.CUSTOM_NAME, Component.literal("Travel pickaxe"));
        named.setDamageValue(7);
        player.getInventory().setItem(8, named);
        player.getEnderChestInventory().setItem(26, new ItemStack(Items.EMERALD, 4));
        player.setHealth(9.0f);
        player.setRemainingFireTicks(42);
        player.getFoodData().setFoodLevel(8);
        player.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 123));
        player.experienceLevel = 5;
        player.experienceProgress = 0.5f;
        player.totalExperience = 68;
        CompoundTag outgoing = CharacterSnapshot.capture(player);
        CompoundTag incoming = CharacterSnapshot.empty();
        incoming.putFloat("health", 6.0f);
        CharacterVault vault = CharacterVault.of(WorldSide.MITOFUS, incoming);
        player.setData(ModAttachments.CHARACTER_VAULT.get(), vault);
        VrHelmetState helmet = connected(outside);
        player.setData(ModAttachments.VR_HELMET.get(), helmet);
        Vec3 origin = player.position();
        try {
            VrHelmetTests.inMitofus(helper, player.blockPosition(), () -> {
                failHealth.set(true);
                helper.assertFalse(VrHelmetService.disconnect(player, VrHelmetService.Reason.MANUAL),
                        "a failure after applying the incoming inventory must fail the trip");
                helper.assertFalse(failHealth.get(), "the apply reached the failing health write");
                helper.assertTrue(player.serverLevel() == helper.getLevel() && player.position().equals(origin),
                        "the player returned to the exact source location");
                helper.assertTrue(CharacterSnapshot.capture(player).equals(outgoing), "all outgoing items and vitals were restored");
                helper.assertTrue(Characters.vault(player).equals(vault), "the original inactive tag survived");
                helper.assertTrue(VrHelmetService.state(player).equals(helmet), "the helmet state stayed connected");
                helper.assertTrue(!Characters.unsettled(player) && disconnects[0] == 0, "a verified rollback permits play");
            });
        } finally {
            player.discard();
        }
        helper.succeed();
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void refusedReturnDoesNotRepeatSettlementOrExposeTheInventory(GameTestHelper helper) {
        ServerLevel outside = VrHelmetTests.otherLevel(helper);
        helper.assertTrue(outside != null, "the test requires a second dimension");
        int[] disconnects = {0};
        ServerPlayer player = travelPlayer(helper, disconnects);
        CharacterVault original = CharacterVault.of(WorldSide.MITOFUS, CharacterSnapshot.empty());
        player.setData(ModAttachments.CHARACTER_VAULT.get(), original);
        ItemStack named = new ItemStack(Items.APPLE, 4);
        named.set(DataComponents.CUSTOM_NAME, Component.literal("Outgoing apples"));
        player.getInventory().setItem(0, named);
        player.getEnderChestInventory().setItem(26, new ItemStack(Items.EMERALD, 3));
        player.setHealth(9);
        player.getFoodData().setFoodLevel(7);
        player.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 123));
        player.experienceLevel = 7;
        CompoundTag outgoing = CharacterSnapshot.capture(player);
        Vec3 origin = player.position();
        player.setData(ModAttachments.VR_HELMET.get(), connected(outside));
        int[] attempts = {0, 0};
        Consumer<EntityTravelToDimensionEvent> denyReturn = event -> {
            if (event.getEntity() == player && event.getDimension().equals(helper.getLevel().dimension())) {
                attempts[1]++;
                event.setCanceled(true);
            }
        };
        NeoForge.EVENT_BUS.addListener(denyReturn);
        Characters.applierForTests((target, tag) -> {
            if (target == player) {
                attempts[0]++;
                player.getInventory().clearContent();
                player.getEnderChestInventory().clearContent();
                player.removeAllEffects();
                throw new IllegalStateException("test: incoming apply failed");
            }
        });
        try {
            VrHelmetTests.inMitofus(helper, player.blockPosition(), () -> {
                helper.assertFalse(VrHelmetService.disconnect(player, VrHelmetService.Reason.MANUAL), "the failed swap is not a logout");
                boolean interactionDenied = rightClickDenied(player);
                helper.assertTrue(attempts[0] == 1 && attempts[1] == 1 && interactionDenied && disconnects[0] == 1,
                        "expected one apply, one return, and interaction denial; applies=" + attempts[0]
                                + ", returns=" + attempts[1] + ", interaction denied=" + interactionDenied);
                ItemStack reserved = new ItemStack(com.orijua.mitofus.core.registry.ModItems.HELMET.get());
                reserved.set(DataComponents.CUSTOM_NAME, Component.literal("Reserved helmet"));
                helper.assertTrue(Characters.deferRefund(player, reserved), "the failed travel can stage the exact refund");
                CompoundTag saved = player.saveWithoutId(new CompoundTag());
                ServerPlayer fresh = travelPlayer(helper, new int[1]);
                player.discard();
                try {
                    fresh.load(saved);
                    fresh.setServerLevel(outside);
                    Consumer<MobEffectEvent.Added> moveDuringRestore = event -> {
                        if (event.getEntity() == fresh) {
                            fresh.setPos(origin.add(2, 0, 0));
                        }
                    };
                    NeoForge.EVENT_BUS.addListener(moveDuringRestore);
                    try {
                        helper.assertFalse(Characters.recoverOnLogin(fresh), "restoration must finish at the saved origin");
                        helper.assertTrue(Characters.vault(fresh).recovering() && fresh.getInventory().countItem(reserved.getItem()) == 0,
                                "the origin change leaves the staged refund untouched");
                    } finally {
                        NeoForge.EVENT_BUS.unregister(moveDuringRestore);
                    }
                    helper.assertTrue(Characters.recoverOnLogin(fresh), "the saved origin allows a deliberate return");
                    helper.assertTrue(fresh.level() == helper.getLevel() && fresh.position().equals(origin), "returns to the saved origin");
                    helper.assertTrue(ItemStack.matches(fresh.getInventory().getItem(1), reserved), "the exact refund is restored once");
                    fresh.getInventory().setItem(1, ItemStack.EMPTY);
                    helper.assertTrue(CharacterSnapshot.capture(fresh).equals(outgoing), "all original stacks, Ender Chest and vitals are restored");
                    helper.assertTrue(Characters.vault(fresh).equals(original), "only the recovery record was cleared");
                    helper.assertTrue(Characters.recoverOnLogin(fresh)
                                    && fresh.getInventory().countItem(reserved.getItem()) == 0,
                            "a subsequent admission does not issue another refund");
                } finally {
                    fresh.discard();
                }
            });
        } finally {
            Characters.applierForTests(null);
            NeoForge.EVENT_BUS.unregister(denyReturn);
            player.discard();
        }
        helper.succeed();
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void aConfirmedLogoutThatEntersRecoveryKeepsTheQuestAndItsLoanOnce(GameTestHelper helper) {
        ServerLevel outside = VrHelmetTests.otherLevel(helper);
        helper.assertTrue(outside != null, "the test requires a second dimension");
        int[] disconnects = {0};
        ServerPlayer player = travelPlayer(helper, disconnects);
        ResourceLocation quest = Mitofus.id("nuno_anger");
        CharacterVault original = CharacterVault.of(WorldSide.MITOFUS, CharacterSnapshot.empty());
        player.setData(ModAttachments.CHARACTER_VAULT.get(), original);
        player.setData(ModAttachments.PLAYER_QUESTS.get(), PlayerQuests.EMPTY.accept(quest, 3).withDeadline(quest, 10_000_000L));
        ItemStack loan = new ItemStack(Items.STICK);
        loan.set(ModDataComponents.LOANED_FOR, quest);
        // The worst case for giving anything back: a full main inventory and the loan in the Ender chest.
        for (int slot = 0; slot < player.getInventory().items.size(); slot++) {
            player.getInventory().setItem(slot, new ItemStack(Items.APPLE, 4));
        }
        player.getEnderChestInventory().setItem(5, loan.copy());
        player.setData(ModAttachments.VR_HELMET.get(), connected(outside));
        Consumer<EntityTravelToDimensionEvent> denyReturn = event -> {
            if (event.getEntity() == player && event.getDimension().equals(helper.getLevel().dimension())) {
                event.setCanceled(true);
            }
        };
        NeoForge.EVENT_BUS.addListener(denyReturn);
        Characters.applierForTests((target, tag) -> {
            if (target == player) {
                player.getInventory().clearContent();
                throw new IllegalStateException("test: incoming apply failed");
            }
        });
        try {
            VrHelmetTests.inMitofus(helper, player.blockPosition(), () -> {
                helper.assertTrue(LogoutService.start(player, true) == LogoutService.Start.STARTED, "the forced countdown starts");
                TestSupport.tickMany(player, LogoutRules.COUNTDOWN_TICKS + 2, LogoutService::tick);
                helper.assertTrue(Characters.vault(player).recovering(), "the failure after the capture leaves a recovery record");
                helper.assertTrue(QuestService.get(player).isActive(quest) && !QuestService.get(player).isFailed(quest),
                        "the quest is neither failed nor closed");
                CompoundTag saved = player.saveWithoutId(new CompoundTag());
                ServerPlayer fresh = travelPlayer(helper, new int[1]);
                try {
                    NeoForge.EVENT_BUS.unregister(denyReturn);
                    Characters.applierForTests(null);
                    fresh.load(saved);
                    fresh.setServerLevel(outside);
                    helper.assertTrue(Characters.recoverOnLogin(fresh), "the recovery completes");
                    int loans = 0;
                    for (ItemStack stack : fresh.getEnderChestInventory().getItems()) {
                        if (quest.equals(stack.get(ModDataComponents.LOANED_FOR))) {
                            loans += stack.getCount();
                        }
                    }
                    for (ItemStack stack : fresh.getInventory().items) {
                        if (quest.equals(stack.get(ModDataComponents.LOANED_FOR))) {
                            loans += stack.getCount();
                        }
                    }
                    helper.assertTrue(loans == 1, "the loan stays in the Ender chest exactly once, found " + loans);
                    helper.assertTrue(fresh.getInventory().countItem(Items.APPLE) == 4 * 36, "the rest of the character is intact");
                    helper.assertTrue(QuestService.get(fresh).isActive(quest) && QuestService.get(fresh).active().get(quest) == 3,
                            "the quest keeps its progress");
                } finally {
                    fresh.discard();
                }
            });
        } finally {
            Characters.applierForTests(null);
            NeoForge.EVENT_BUS.unregister(denyReturn);
            LogoutService.forget(player);
            player.discard();
        }
        helper.succeed();
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void aSettledConfirmedLogoutTakesTheLoansFromTheCharacterThatLeft(GameTestHelper helper) {
        ServerLevel outside = VrHelmetTests.otherLevel(helper);
        helper.assertTrue(outside != null, "the test requires a second dimension");
        ServerPlayer player = travelPlayer(helper, new int[1]);
        ResourceLocation quest = Mitofus.id("nuno_anger");
        player.setData(ModAttachments.CHARACTER_VAULT.get(), CharacterVault.of(WorldSide.MITOFUS, CharacterSnapshot.empty()));
        player.setData(ModAttachments.PLAYER_QUESTS.get(), PlayerQuests.EMPTY.accept(quest, 3).withDeadline(quest, 10_000_000L));
        ProgressionService.set(player, PlayerStats.DEFAULT.withProgress(6, 0, 0));
        ItemStack loan = new ItemStack(Items.STICK);
        loan.set(ModDataComponents.LOANED_FOR, quest);
        ItemStack box = new ItemStack(Items.SHULKER_BOX);
        box.set(DataComponents.CONTAINER, ItemContainerContents.fromItems(List.of(loan.copy(), new ItemStack(Items.EMERALD, 2))));
        player.getInventory().setItem(0, loan.copy());
        player.getInventory().setItem(1, box);
        player.getInventory().setItem(2, new ItemStack(Items.APPLE, 4));
        player.getEnderChestInventory().setItem(5, loan.copy());
        player.setData(ModAttachments.VR_HELMET.get(), connected(outside));
        try {
            VrHelmetTests.inMitofus(helper, player.blockPosition(), () -> {
                helper.assertTrue(LogoutService.start(player, true) == LogoutService.Start.STARTED, "the forced countdown starts");
                TestSupport.tickMany(player, LogoutRules.COUNTDOWN_TICKS + 2, LogoutService::tick);
                helper.assertTrue(player.level() == outside, "the exit settled");
                String stored = Characters.vault(player).stored().orElseThrow().toString();
                helper.assertFalse(stored.contains("loaned_for"), "no loan is left in the character that left, wherever it was kept");
                helper.assertTrue(stored.contains("minecraft:apple") && stored.contains("minecraft:emerald"),
                        "the rest of that character, including the box's other contents, is intact");
                helper.assertTrue(QuestService.get(player).isFailed(quest), "the quest failed");
                helper.assertTrue(ProgressionService.get(player).level() == 4, "its penalty was applied once");
            });
        } finally {
            LogoutService.forget(player);
            player.discard();
        }
        helper.succeed();
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void failedUndoCannotReplaceTheOriginalOutgoingSnapshot(GameTestHelper helper) {
        ServerPlayer player = TestSupport.fakePlayer(helper);
        player.getInventory().setItem(0, new ItemStack(Items.APPLE, 4));
        player.getEnderChestInventory().setItem(26, new ItemStack(Items.EMERALD, 3));
        player.setHealth(9.0f);
        player.getFoodData().setFoodLevel(7);
        player.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 123));
        CompoundTag outgoing = CharacterSnapshot.capture(player);
        CharacterVault original = CharacterVault.of(WorldSide.REAL, CharacterSnapshot.empty());
        player.setData(ModAttachments.CHARACTER_VAULT.get(), original);
        Consumer<MobEffectEvent.Added> failUndo = event -> {
            if (event.getEntity() == player) {
                player.getEnderChestInventory().setItem(26, new ItemStack(Items.DIRT));
            }
        };
        VrHelmetTests.inMitofus(helper, player.blockPosition(), () -> {
            Characters.applierForTests((target, tag) -> {
                if (target == player) {
                    target.getInventory().setItem(0, new ItemStack(Items.DIRT));
                    target.getEnderChestInventory().clearContent();
                    target.setHealth(4.0f);
                    target.getFoodData().setFoodLevel(2);
                    throw new IllegalStateException("test: incoming apply failed after mutation");
                }
            });
            NeoForge.EVENT_BUS.addListener(failUndo);
            try {
                helper.assertTrue(Characters.settle(player) == Characters.Result.FAILED, "the application failure is reported");
                helper.assertTrue(Characters.vault(player).recovering(), "the silent undo mismatch retains the recovery record");
                helper.assertTrue(Characters.vault(player).stored().orElseThrow().equals(original.stored().orElseThrow()),
                        "the original inactive snapshot survives the apply and undo failures");
            } finally {
                Characters.applierForTests(null);
                NeoForge.EVENT_BUS.unregister(failUndo);
            }
            CompoundTag save = player.saveWithoutId(new CompoundTag());
            ServerPlayer reloaded = TestSupport.fakePlayer(helper);
            reloaded.load(save);
            helper.assertTrue(Characters.settle(reloaded) == Characters.Result.FAILED, "a safety net leaves the staged copy alone");
            helper.assertTrue(Characters.recoverOnLogin(reloaded), "deliberate recovery retries the authoritative snapshot");
            CompoundTag stored = Characters.vault(reloaded).stored().orElseThrow();
            helper.assertTrue(stored.equals(outgoing), "retry after NBT reload stored the damaged live state: saved health="
                    + stored.getFloat("health") + ", outgoing health=" + outgoing.getFloat("health"));
        });
        helper.succeed();
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void lifecycleFailuresWithholdInventoryAndKeepBothCopies(GameTestHelper helper) {
        ServerLevel outside = VrHelmetTests.otherLevel(helper);
        helper.assertTrue(outside != null, "the test requires a second dimension");
        VrHelmetTests.inMitofus(helper, helper.absolutePos(BlockPos.ZERO), () -> {
            for (boolean respawn : new boolean[]{false, true}) {
                int[] disconnects = {0};
                var inventoryPackets = new ArrayList<ClientboundContainerSetContentPacket>();
                ServerPlayer player = travelPlayer(helper, disconnects, new AtomicBoolean(), packet -> {
                    if (packet instanceof ClientboundContainerSetContentPacket content) {
                        inventoryPackets.add(content);
                    }
                });
                CompoundTag bad = new CompoundTag();
                bad.putString("ender_chest", "invalid");
                CharacterVault vault = CharacterVault.of(WorldSide.MITOFUS, bad);
                player.getInventory().setItem(0, new ItemStack(Items.APPLE, 4));
                player.setData(ModAttachments.CHARACTER_VAULT.get(), vault);
                try {
                    if (respawn) {
                        player.setServerLevel(outside);
                        player.initInventoryMenu();
                        NeoForge.EVENT_BUS.post(new PlayerEvent.PlayerRespawnEvent(player, false));
                    } else {
                        var target = outside.getSharedSpawnPos();
                        WorldSeparation.crossing(() ->
                                player.teleportTo(outside, target.getX(), target.getY(), target.getZ(), 0.0f, 0.0f));
                    }
                    helper.assertTrue(disconnects[0] == 1 && Characters.unsettled(player), "an unsafe lifecycle settlement disconnects");
                    Characters.disconnectForRecovery(player);
                    helper.assertTrue(disconnects[0] == 1, "the same connection receives a single disconnect");
                    helper.assertTrue(Characters.vault(player).equals(vault), "the failed settlement did not replace the raw inactive tag");
                    helper.assertTrue(player.getInventory().countItem(Items.APPLE) == 4 && rightClickDenied(player),
                            "the outgoing items stay present but inaccessible");
                    helper.assertTrue(inventoryPackets.isEmpty(), "no inventory menu contents were published");
                } finally {
                    player.discard();
                }
            }
        });
        helper.succeed();
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void verifiedRespawnPublishesOnlyTheNewSide(GameTestHelper helper) {
        ServerLevel outside = VrHelmetTests.otherLevel(helper);
        helper.assertTrue(outside != null, "the test requires a second dimension");
        var inventoryPackets = new ArrayList<ClientboundContainerSetContentPacket>();
        ServerPlayer player = travelPlayer(helper, new int[1], new AtomicBoolean(), packet -> {
            if (packet instanceof ClientboundContainerSetContentPacket content) {
                inventoryPackets.add(content);
            }
        });
        ServerPlayer snapshotPlayer = TestSupport.fakePlayer(helper);
        snapshotPlayer.getInventory().setItem(0, new ItemStack(Items.GOLD_INGOT, 4));
        player.getInventory().setItem(0, new ItemStack(Items.APPLE, 4));
        player.setData(ModAttachments.CHARACTER_VAULT.get(),
                CharacterVault.of(WorldSide.MITOFUS, CharacterSnapshot.capture(snapshotPlayer)));
        try {
            VrHelmetTests.inMitofus(helper, player.blockPosition(), () -> {
                player.setServerLevel(outside);
                player.initInventoryMenu();
                helper.assertTrue(inventoryPackets.isEmpty(), "ordinary respawn sync is withheld until settlement");
                NeoForge.EVENT_BUS.post(new PlayerEvent.PlayerRespawnEvent(player, false));
                helper.assertTrue(inventoryPackets.size() == 1, "verified settlement initializes the menu once");
                var contents = inventoryPackets.getFirst().getItems();
                helper.assertTrue(contents.stream().anyMatch(item -> item.is(Items.GOLD_INGOT) && item.getCount() == 4)
                                && contents.stream().noneMatch(item -> item.is(Items.APPLE)),
                        "the packet contains only the verified real inventory");
            });
        } finally {
            player.discard();
        }
        helper.succeed();
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void blockedRealAdmissionDoesNotEraseOfflineRest(GameTestHelper helper) {
        ServerPlayer player = TestSupport.fakePlayer(helper);
        VrHelmetTests.outsideMitofus(helper, () -> FatigueBalance.withOverride(FatigueBalance.DEFAULT, () -> {
            player.setData(ModAttachments.CHARACTER_VAULT.get(), CharacterVault.of(WorldSide.MITOFUS, new CompoundTag()));
            FatigueService.setEnergy(player, 0);
            player.setData(ModAttachments.FATIGUE_AWAY_SINCE.get(), 1_000L);
            FatigueService.setClock(() -> 301_000L);
            try {
                helper.assertFalse(Characters.recoverOnLogin(player), "the unreadable save blocks admission");
                FatigueService.onLogout(player);
                helper.assertTrue(player.getData(ModAttachments.FATIGUE_AWAY_SINCE.get()) == 1_000L,
                        "the blocked attempt did not restart the offline clock");
                player.setData(ModAttachments.CHARACTER_VAULT.get(), Characters.vault(player).withStored(CharacterSnapshot.empty()));
                helper.assertTrue(Characters.recoverOnLogin(player), "repair allows admission");
                TestSupport.assertClose(helper, 0.5, FatigueService.energy(player), "all five minutes of real rest are credited");
            } finally {
                FatigueService.restoreClock();
            }
        }));
        helper.succeed();
    }

    private static VrHelmetState connected(ServerLevel outside) {
        GlobalPos exit = GlobalPos.of(outside.dimension(), outside.getSharedSpawnPos());
        return VrHelmetState.EMPTY.connected(exit, exit);
    }

    /** A real ServerPlayer for dimension events, with an embedded connection that consumes outgoing packets. */
    private static ServerPlayer travelPlayer(GameTestHelper helper, int[] disconnects) {
        return travelPlayer(helper, disconnects, new AtomicBoolean());
    }

    private static ServerPlayer travelPlayer(GameTestHelper helper, int[] disconnects, AtomicBoolean failHealth) {
        return travelPlayer(helper, disconnects, failHealth, packet -> { });
    }

    private static ServerPlayer travelPlayer(GameTestHelper helper, int[] disconnects, AtomicBoolean failHealth,
                                             Consumer<Packet<?>> sent) {
        ServerLevel level = helper.getLevel();
        GameProfile profile = new GameProfile(UUID.randomUUID(), "travel-test");
        ServerPlayer player = new ServerPlayer(level.getServer(), level, profile, ClientInformation.createDefault()) {
            @Override
            public void setHealth(float health) {
                if (health == 6.0f && failHealth.compareAndSet(true, false)) {
                    throw new IllegalStateException("test: incoming health write failed");
                }
                super.setHealth(health);
            }
        };
        Connection connection = new Connection(PacketFlow.SERVERBOUND);
        new EmbeddedChannel(connection);
        new ServerGamePacketListenerImpl(level.getServer(), connection, player, CommonListenerCookie.createInitial(profile, false)) {
            @Override
            public void send(Packet<?> packet) {
                sent.accept(packet);
            }

            @Override
            public void disconnect(Component message) {
                disconnects[0]++;
            }
        };
        Vec3 origin = helper.absoluteVec(new Vec3(0.5, 1, 0.5));
        player.moveTo(origin.x, origin.y, origin.z, 0.0f, 0.0f);
        return player;
    }

    private static boolean rightClickDenied(ServerPlayer player) {
        var event = new PlayerInteractEvent.RightClickItem(player, InteractionHand.MAIN_HAND);
        return NeoForge.EVENT_BUS.post(event).isCanceled();
    }
}
