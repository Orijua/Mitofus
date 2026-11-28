package com.orijua.mitofus.gametest;

import com.mojang.authlib.GameProfile;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.orijua.mitofus.Mitofus;
import com.orijua.mitofus.core.config.FatigueBalance;
import com.orijua.mitofus.core.registry.ModAttachments;
import com.orijua.mitofus.feature.character.CharacterSnapshot;
import com.orijua.mitofus.feature.character.CharacterVault;
import com.orijua.mitofus.feature.character.Characters;
import com.orijua.mitofus.feature.character.WorldSide;
import com.orijua.mitofus.feature.fatigue.FatigueService;
import com.orijua.mitofus.feature.vrhelmet.VrHelmetService;
import com.orijua.mitofus.feature.vrhelmet.VrHelmetState;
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
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.network.handling.ServerPayloadContext;

import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Consumer;

@GameTestHolder(Mitofus.MODID)
@PrefixGameTestTemplate(false)
public final class CharacterTravelRecoveryTests {
    private CharacterTravelRecoveryTests() {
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
                "effects:[{id:'minecraft:missing_effect',duration:30}]",
                "food:{foodLevel:'invalid'}",
                "health:'invalid'"
        }) {
            CompoundTag raw = TagParser.parseTag("{inventory:[],ender_chest:[]," + data + "}");
            helper.assertFalse(CharacterSnapshot.isReadable(raw, player.registryAccess()), "refuse malformed vitals " + data);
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
        player.getInventory().setItem(0, new ItemStack(Items.APPLE, 4));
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
            });
        } finally {
            Characters.applierForTests(null);
            NeoForge.EVENT_BUS.unregister(denyReturn);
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
                throw new IllegalStateException("test: outgoing effect restoration failed");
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
                helper.assertTrue(Characters.settle(player) == Characters.Result.FAILED, "the two failures are reported");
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

    private static VrHelmetState connected(ServerLevel outside) {
        GlobalPos exit = GlobalPos.of(outside.dimension(), outside.getSharedSpawnPos());
        return VrHelmetState.EMPTY.connected(exit, exit);
    }

    /** A real ServerPlayer for dimension events, with an embedded connection that consumes outgoing packets. */
    private static ServerPlayer travelPlayer(GameTestHelper helper, int[] disconnects) {
        return travelPlayer(helper, disconnects, new AtomicBoolean());
    }

    private static ServerPlayer travelPlayer(GameTestHelper helper, int[] disconnects, AtomicBoolean failHealth) {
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
