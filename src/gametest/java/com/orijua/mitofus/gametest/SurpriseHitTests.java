package com.orijua.mitofus.gametest;

import com.orijua.mitofus.Mitofus;
import com.orijua.mitofus.core.config.SurpriseHitBalance;
import com.orijua.mitofus.core.registry.ModAttachments;
import com.orijua.mitofus.feature.effect.AreaDamageEffect;
import com.orijua.mitofus.feature.effect.EffectContext;
import com.orijua.mitofus.feature.effect.EffectSource;
import com.orijua.mitofus.feature.effect.SurpriseHits;
import com.orijua.mitofus.feature.progression.ClassService;
import com.orijua.mitofus.feature.progression.PlayerStats;
import com.orijua.mitofus.feature.talent.TalentRules;
import com.orijua.mitofus.feature.talent.TalentService;
import com.orijua.mitofus.feature.vfx.ImpactSounds;
import com.orijua.mitofus.feature.vfx.VfxEvents;
import com.orijua.mitofus.feature.vfx.VfxPayload;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.Connection;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.protocol.common.ClientboundCustomPayloadPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ChunkMap;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.server.network.ServerPlayerConnection;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.fml.util.ObfuscationReflectionHelper;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;

/** The private sign of the bonus against the unaware: only when that bonus really hurt, and not on every hit. */
@GameTestHolder(Mitofus.MODID)
@PrefixGameTestTemplate(false)
public final class SurpriseHitTests {
    private SurpriseHitTests() {
    }

    private static ServerPlayer with(ServerPlayer player, String... passives) {
        for (String passive : passives) {
            player.setData(ModAttachments.PASSIVE_OVERRIDES, player.getData(ModAttachments.PASSIVE_OVERRIDES).give(Mitofus.id(passive)));
        }
        return player;
    }

    private static ServerPlayer veiled(GameTestHelper helper) {
        return with(TestSupport.fakePlayer(helper), "dusk_veil");
    }

    private static <T extends Mob> T still(GameTestHelper helper, EntityType<T> type, double x) {
        T mob = helper.spawnWithNoFreeWill(type, new Vec3(x, 1, 2.5));
        mob.setNoAi(true);
        mob.getAttribute(Attributes.MAX_HEALTH).setBaseValue(100);
        mob.setHealth(100);
        return mob;
    }

    private static List<VfxPayload> record(Runnable body) {
        List<VfxPayload> sent = new ArrayList<>();
        VfxEvents.recording(sent::add, body);
        return sent;
    }

    private static List<VfxPayload> signs(List<VfxPayload> sent) {
        return sent.stream().filter(payload -> payload.cue().equals(VfxEvents.SURPRISE_HIT)).toList();
    }

    private static DamageSource blow(ServerPlayer player) {
        return player.damageSources().playerAttack(player);
    }

    /** One hit of 4 on a target that is ready to take it, and the signs it sent. */
    private static int hit(LivingEntity target, DamageSource source) {
        target.invulnerableTime = 0;
        return signs(record(() -> target.hurt(source, 4))).size();
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void aSurpriseHitShowsItsSignOnTheTarget(GameTestHelper helper) {
        ServerPlayer player = veiled(helper);
        Mob zombie = still(helper, EntityType.ZOMBIE, 0.5);
        zombie.getAttribute(Attributes.ARMOR).setBaseValue(0);
        List<VfxPayload> sent = signs(record(() -> zombie.hurt(blow(player), 4)));
        helper.assertTrue(sent.size() == 1 && sent.get(0).source() == player.getId() && sent.get(0).target() == zombie.getId(), "one sign: " + sent);
        helper.assertTrue(sent.get(0).z() == zombie.getZ() && sent.get(0).y() == zombie.getEyeY(), "at its eyes");
        helper.assertTrue(Math.abs(zombie.getHealth() - (100 - 4 * 1.15f)) < 0.001, "the bonus is still 15 %: " + zombie.getHealth());
        helper.succeed();
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void withoutTheBonusThereIsNoSign(GameTestHelper helper) {
        Mob zombie = still(helper, EntityType.ZOMBIE, 0.5);
        helper.assertValueEqual(hit(zombie, blow(TestSupport.fakePlayer(helper))), 0, "a player without the passive");
        ServerPlayer player = veiled(helper);
        zombie.setTarget(player);
        helper.assertValueEqual(hit(zombie, blow(player)), 0, "a creature that targets the player");
        zombie.setTarget(null);
        helper.assertValueEqual(hit(zombie, blow(player)), 1, "and neither started the wait");
        helper.succeed();
    }

    /** {@code stop} keeps the first hit from hurting; the one after {@code release} shows the sign, so the wait had not started. */
    private static void assertStoppedHitIsSilent(GameTestHelper helper, Consumer<Mob> stop, Consumer<Mob> release) {
        ServerPlayer player = veiled(helper);
        Mob zombie = still(helper, EntityType.ZOMBIE, 0.5);
        stop.accept(zombie);
        float before = zombie.getHealth();
        List<VfxPayload> stopped = signs(record(() -> zombie.hurt(blow(player), 4)));
        helper.assertTrue(zombie.getHealth() == before, "the hit did no damage");
        helper.assertTrue(stopped.isEmpty() && !SurpriseHits.remembers(player.getUUID()), "no sign and no wait: " + stopped);
        release.accept(zombie);
        zombie.setTarget(null);
        helper.assertValueEqual(hit(zombie, blow(player)), 1, "signs of the next one that hurts");
        helper.succeed();
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void aBlockedSurpriseHitShowsNothing(GameTestHelper helper) {
        assertStoppedHitIsSilent(helper, zombie -> {
            zombie.setYRot(180);
            zombie.setYHeadRot(180);
            zombie.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(Items.SHIELD));
            zombie.startUsingItem(InteractionHand.OFF_HAND);
            ObfuscationReflectionHelper.setPrivateValue(LivingEntity.class, zombie, zombie.getUseItem().getUseDuration(zombie) - 10, "useItemRemaining");
            helper.assertTrue(zombie.isBlocking(), "the shield is raised");
        }, Mob::stopUsingItem);
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void aSurpriseHitOnATargetStillImmuneShowsNothing(GameTestHelper helper) {
        assertStoppedHitIsSilent(helper, zombie -> zombie.hurt(helper.getLevel().damageSources().generic(), 20), zombie -> {
        });
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void aFullyAbsorbedSurpriseHitShowsNothing(GameTestHelper helper) {
        assertStoppedHitIsSilent(helper, zombie -> {
            zombie.getAttribute(Attributes.MAX_ABSORPTION).setBaseValue(20);
            zombie.setAbsorptionAmount(20);
        }, zombie -> zombie.setAbsorptionAmount(0));
    }

    /** A cow never targets the player, so every hit on it gets the bonus. */
    @GameTest(template = TestSupport.EMPTY)
    public static void theSignDoesNotRepeatUntilItsWaitIsOver(GameTestHelper helper) {
        ServerPlayer player = veiled(helper);
        Mob cow = still(helper, EntityType.COW, 0.5);
        Mob other = still(helper, EntityType.COW, 1.8);
        SurpriseHitBalance second = new SurpriseHitBalance(1);
        SurpriseHitBalance.withOverride(second, () -> {
            helper.assertValueEqual(hit(cow, blow(player)), 1, "signs of the first hit");
            float before = cow.getHealth();
            helper.assertValueEqual(hit(cow, blow(player)), 0, "signs of the second hit");
            helper.assertTrue(Math.abs(before - cow.getHealth() - 4 * 1.15f) < 0.001, "which still gets the bonus");
            helper.assertValueEqual(hit(other, blow(player)), 1, "signs on another cow");
        });
        helper.runAfterDelay(25, () -> {
            SurpriseHitBalance.withOverride(second, () -> helper.assertValueEqual(hit(cow, blow(player)), 1, "signs after the wait"));
            helper.succeed();
        });
    }

    /** Dusk Veil with Steady Aim's critical, on a hit that hurts and on one that kills. */
    @GameTest(template = TestSupport.EMPTY)
    public static void aSurpriseCriticalShowsBothSignsOnceEvenIfItKills(GameTestHelper helper) {
        for (boolean kill : new boolean[]{false, true}) {
            ServerPlayer player = with(veiled(helper), "steady_aim");
            Mob zombie = still(helper, EntityType.ZOMBIE, 0.5);
            if (kill) {
                zombie.setHealth(1);
            }
            long seed = -1;
            do {
                player.getRandom().setSeed(++seed);
            } while (player.getRandom().nextDouble() >= 0.05);
            player.getRandom().setSeed(seed);
            List<VfxPayload> sent = record(() -> zombie.hurt(blow(player), 4));
            helper.assertTrue(zombie.isDeadOrDying() == kill, "kills: " + kill);
            helper.assertValueEqual(signs(sent).size(), 1, "surprise signs, kill " + kill);
            helper.assertValueEqual(sent.stream().filter(payload -> payload.cue().equals(VfxEvents.MELEE_CRIT)).count(), 1L, "criticals, kill " + kill);
            zombie.discard();
        }
        helper.succeed();
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void anAreaSkillSignsEachCreatureWithOneSharedSound(GameTestHelper helper) {
        ServerPlayer player = veiled(helper);
        Set<Integer> targets = Set.of(still(helper, EntityType.ZOMBIE, 0.5).getId(), still(helper, EntityType.ZOMBIE, 1.5).getId(),
                still(helper, EntityType.ZOMBIE, 2.5).getId());
        AreaDamageEffect skill = new AreaDamageEffect(5, 360, 1.0, 0, 0, List.of(), 0.0);
        List<VfxPayload> sent = signs(record(() -> skill.apply(EffectContext.of(player,
                EffectSource.skill(Mitofus.id("test"), Component.literal("test")), PlayerStats.DEFAULT))));
        helper.assertTrue(sent.size() == 3 && sent.stream().map(VfxPayload::target).collect(java.util.stream.Collectors.toSet()).equals(targets),
                "one sign each: " + sent);
        ImpactSounds sounds = new ImpactSounds();
        sent.forEach(sign -> {
            helper.assertTrue(ImpactSounds.coalesces(sign), "its sound waits for the others");
            sounds.add(sign, 0, 0, 0);
        });
        helper.assertValueEqual(sounds.drain().size(), 1, "sounds");
        helper.succeed();
    }

    /** The archer's talent uses the same bonus; whether the target is unaware counts when the arrow lands. */
    @GameTest(template = TestSupport.EMPTY)
    public static void theArchersUnseenShowsTheSameSign(GameTestHelper helper) {
        ServerPlayer player = TestSupport.fakePlayer(helper);
        TestSupport.characterLevel(player, 50);
        ClassService.chooseClass(player, 0, Mitofus.id("archer"));
        ClassService.setClassLevel(player, 0, 20);
        Arrow arrow = new Arrow(helper.getLevel(), player, new ItemStack(Items.ARROW), null);
        DamageSource shot = player.damageSources().arrow(arrow, player);
        Mob zombie = still(helper, EntityType.ZOMBIE, 0.5);
        helper.assertValueEqual(hit(zombie, shot), 0, "signs before the talent");
        for (ResourceLocation node : path(player, Mitofus.id("archer_unseen"))) {
            helper.assertTrue(TalentService.buy(player, 0, node) == TalentRules.Buy.OK, node + " is bought");
        }
        zombie.setTarget(player);
        helper.assertValueEqual(hit(zombie, shot), 0, "signs once the zombie saw the archer");
        zombie.setTarget(null);
        helper.assertValueEqual(hit(zombie, shot), 1, "signs unseen");
        helper.succeed();
    }

    /** {@code node} after everything it requires; the root of the tree comes with the class. */
    private static List<ResourceLocation> path(ServerPlayer player, ResourceLocation node) {
        List<ResourceLocation> path = new ArrayList<>();
        var talent = TalentService.all(player.level()).get(node);
        talent.requires().forEach(required -> path.addAll(path(player, required)));
        if (!talent.requires().isEmpty()) {
            path.add(node);
        }
        return path;
    }

    /** Swaps the connection of a fake player for one that keeps the cues it is sent. */
    private static List<ResourceLocation> received(ServerPlayer player) {
        List<ResourceLocation> sent = new ArrayList<>();
        new ServerGamePacketListenerImpl(player.server, new Connection(PacketFlow.CLIENTBOUND), player,
                CommonListenerCookie.createInitial(player.getGameProfile(), false)) {
            @Override
            public void send(Packet<?> packet) {
                if (packet instanceof ClientboundCustomPayloadPacket custom && custom.payload() instanceof VfxPayload payload) {
                    sent.add(payload.cue());
                }
            }
        };
        return sent;
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void onlyTheAttackerReceivesTheSign(GameTestHelper helper) throws ReflectiveOperationException {
        ServerPlayer player = veiled(helper);
        ServerPlayer onlooker = TestSupport.fakePlayer(helper);
        Mob zombie = still(helper, EntityType.ZOMBIE, 0.5);
        List<ResourceLocation> own = received(player);
        List<ResourceLocation> others = received(onlooker);
        Map<Integer, ?> tracked = ObfuscationReflectionHelper.getPrivateValue(ChunkMap.class, helper.getLevel().getChunkSource().chunkMap, "entityMap");
        Object tracker = tracked.get(zombie.getId());
        var seenBy = tracker.getClass().getDeclaredField("seenBy");
        seenBy.setAccessible(true);
        @SuppressWarnings("unchecked")
        Set<ServerPlayerConnection> watching = (Set<ServerPlayerConnection>) seenBy.get(tracker);
        watching.add(onlooker.connection);
        try {
            zombie.hurt(blow(player), 4);
            helper.assertValueEqual(own.stream().filter(VfxEvents.SURPRISE_HIT::equals).count(), 1L, "signs the attacker receives");
            helper.assertFalse(others.contains(VfxEvents.SURPRISE_HIT), "the onlooker receives none");
            VfxEvents.on(zombie, VfxEvents.HEAL_ON_KILL, zombie);
            helper.assertTrue(others.contains(VfxEvents.HEAL_ON_KILL), "though they do receive the public cues on the zombie");
        } finally {
            watching.remove(onlooker.connection);
        }
        helper.succeed();
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void leavingDyingOrChangingDimensionForgetsTheWaits(GameTestHelper helper) {
        ServerPlayer player = veiled(helper);
        Mob cow = still(helper, EntityType.COW, 0.5);
        for (var event : List.of(new PlayerEvent.PlayerLoggedOutEvent(player),
                new PlayerEvent.PlayerChangedDimensionEvent(player, Level.OVERWORLD, Level.NETHER),
                new LivingDeathEvent(player, player.damageSources().generic()))) {
            helper.assertValueEqual(hit(cow, blow(player)), 1, "signs before " + event.getClass().getSimpleName());
            helper.assertTrue(SurpriseHits.remembers(player.getUUID()), "the wait is kept");
            post(event);
            helper.assertFalse(SurpriseHits.remembers(player.getUUID()), "nothing is kept after " + event.getClass().getSimpleName());
        }
        helper.succeed();
    }

    private static void post(net.neoforged.bus.api.Event event) {
        NeoForge.EVENT_BUS.post(event);
    }

    /** The archer left for another world while the arrow flew: the target's place means nothing there. */
    @GameTest(template = TestSupport.EMPTY)
    public static void anArrowThatLandsInAnotherWorldShowsNothing(GameTestHelper helper) {
        ServerPlayer gone = with(TestSupport.fakePlayerIn(helper.getLevel().getServer().getLevel(Level.NETHER)), "dusk_veil");
        Mob zombie = still(helper, EntityType.ZOMBIE, 0.5);
        helper.assertValueEqual(hit(zombie, blow(gone)), 0, "signs");
        helper.assertTrue(zombie.getHealth() < 100 && !SurpriseHits.remembers(gone.getUUID()), "it hurt and left nothing behind");
        helper.succeed();
    }
}
