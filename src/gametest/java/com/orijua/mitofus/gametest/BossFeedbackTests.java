package com.orijua.mitofus.gametest;

import com.orijua.mitofus.Mitofus;
import com.orijua.mitofus.core.config.AltamiraBalance;
import com.orijua.mitofus.core.config.BossBalance;
import com.orijua.mitofus.core.config.TarascaBalance;
import com.orijua.mitofus.core.registry.ModEntities;
import com.orijua.mitofus.feature.mob.AltamiraKeeper;
import com.orijua.mitofus.feature.mob.BoneLord;
import com.orijua.mitofus.feature.mob.Tarasca;
import com.orijua.mitofus.feature.vfx.VfxEvents;
import com.orijua.mitofus.feature.vfx.VfxPayload;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.monster.Skeleton;
import net.minecraft.world.entity.monster.Stray;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;
import net.neoforged.fml.util.ObfuscationReflectionHelper;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.List;

/** What the boss attacks show (#694): one cue for each blow that lands, none for a refused one, and the same damage as ever. */
@GameTestHolder(Mitofus.MODID)
@PrefixGameTestTemplate(false)
public final class BossFeedbackTests {
    private static final BossBalance B = BossBalance.DEFAULT;
    private static final TarascaBalance T = TarascaBalance.DEFAULT;
    private static final ResourceLocation SHADOW_IMPACT = Mitofus.id("shadow_impact");
    private static final ResourceLocation EARTH_IMPACT = Mitofus.id("earth_impact");

    private BossFeedbackTests() {
    }

    /** A survival player that takes damage (a fake player does not), {@code dx} blocks from the boss. */
    private static Player beside(GameTestHelper helper, Mob boss, double dx) {
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        player.moveTo(boss.getX() + dx, boss.getY(), boss.getZ(), 0.0f, 0.0f);
        return player;
    }

    private static List<VfxPayload> sent(Runnable body) {
        List<VfxPayload> sent = new ArrayList<>();
        VfxEvents.recording(sent::add, body);
        return sent;
    }

    private static long count(List<VfxPayload> sent, ResourceLocation cue) {
        return sent.stream().filter(payload -> payload.cue().equals(cue)).count();
    }

    /** Every mark of a boss's blow is outside the hurt player's body, on the boss's side, near the eyes, and moves with them. */
    private static void assertInSight(GameTestHelper helper, List<VfxPayload> sent, ResourceLocation cue, Mob boss, Player hurt) {
        VfxPayload mark = sent.stream().filter(p -> p.cue().equals(cue) && p.target() == hurt.getId()).findFirst().orElseThrow();
        Vec3 at = new Vec3(mark.x(), mark.y(), mark.z());
        Vec3 eyes = hurt.getEyePosition();
        Vec3 towards = boss.position().subtract(hurt.position()).multiply(1, 0, 1).normalize();
        helper.assertTrue(!hurt.getBoundingBox().contains(at), "outside the body: " + mark);
        helper.assertTrue(at.subtract(eyes).dot(towards) > hurt.getBbWidth() / 2, "on the boss's side: " + mark);
        helper.assertTrue(at.y > eyes.y && at.y < eyes.y + 0.5, "beside the head: " + mark);
        helper.assertTrue((mark.flags() & VfxPayload.FLAG_CARRIED) != 0, "it moves with the player: " + mark);
    }

    private static BoneLord boneLord(GameTestHelper helper, double health) {
        BoneLord boss = BossTests.spawnBoss(helper);
        BossTests.hitTo(helper, boss, health);
        boss.raisedGuards().forEach(Skeleton::discard);
        return boss;
    }

    private static Tarasca tarasca(GameTestHelper helper) {
        return ModEntities.TARASCA.get().spawn(helper.getLevel(), helper.absolutePos(new BlockPos(1, 1, 1)), MobSpawnType.SPAWN_EGG);
    }

    /** The frost burst marks each player it hurts, once; a refused blow or a player out of reach shows nothing. */
    @GameTest(template = TestSupport.EMPTY)
    public static void theFrostBurstMarksOnlyThoseItHurts(GameTestHelper helper) {
        Stray keeper = helper.spawn(EntityType.STRAY, 1, 1, 1);
        keeper.addTag(AltamiraKeeper.TAG);
        AltamiraKeeper.prepare(keeper);
        keeper.setNoAi(true);
        AltamiraBalance balance = AltamiraBalance.current();
        Player first = beside(helper, keeper, 1);
        Player second = beside(helper, keeper, -1);
        Player far = beside(helper, keeper, balance.burstRadius() + 2);
        List<Player> players = List.of(first, second, far);
        float full = first.getHealth();
        List<VfxPayload> landed = sent(() -> AltamiraKeeper.burstAmong(keeper, players));
        helper.assertTrue(landed.size() == 2 && count(landed, AltamiraKeeper.FROST_HIT_CUE) == 2, "one mark on each of the two hurt: " + landed);
        assertInSight(helper, landed, AltamiraKeeper.FROST_HIT_CUE, keeper, first);
        assertInSight(helper, landed, AltamiraKeeper.FROST_HIT_CUE, keeper, second);
        TestSupport.assertClose(helper, full - balance.burstDamage(), first.getHealth(), "the burst's own damage");
        TestSupport.assertClose(helper, full, far.getHealth(), "none beyond the ring");

        first.removeAllEffects();
        List<VfxPayload> refused = sent(() -> AltamiraKeeper.burstAmong(keeper, players)); // still in their hurt cooldown
        helper.assertTrue(refused.isEmpty(), "a refused blow shows nothing: " + refused);
        helper.assertTrue(first.hasEffect(MobEffects.MOVEMENT_SLOWDOWN), "and the slow lands as it always did");
        helper.succeed();
    }

    /** The Shadow wave shows itself once and one Shadow impact on each player it hurts. */
    @GameTest(template = TestSupport.EMPTY)
    public static void theShadowWaveMarksOnlyThoseItHurts(GameTestHelper helper) {
        BoneLord boss = boneLord(helper, B.phaseTwoHealth());
        Player first = beside(helper, boss, 1);
        Player second = beside(helper, boss, -1);
        Player far = beside(helper, boss, B.waveRadius() + 2);
        List<Player> players = List.of(first, second, far);
        float full = first.getHealth();
        List<VfxPayload> landed = sent(() -> boss.waveAmong(players));
        helper.assertTrue(count(landed, BoneLord.WAVE_CUE) == 1 && count(landed, SHADOW_IMPACT) == 2 && landed.size() == 3,
                "one wave and two impacts: " + landed);
        assertInSight(helper, landed, SHADOW_IMPACT, boss, first);
        assertInSight(helper, landed, SHADOW_IMPACT, boss, second);
        TestSupport.assertClose(helper, full - B.phaseTwoWaveDamage(), first.getHealth(), "the wave's own damage");
        List<VfxPayload> refused = sent(() -> boss.waveAmong(players));
        helper.assertTrue(refused.size() == 1 && count(refused, BoneLord.WAVE_CUE) == 1, "a refused wave shows only the wave: " + refused);
        BossTests.cleanUp(boss);
        helper.succeed();
    }

    /** Only the bosses' blows moved: any other cue on a target still plays at the centre of its body. */
    @GameTest(template = TestSupport.EMPTY)
    public static void otherCuesStayOnTheBody(GameTestHelper helper) {
        Stray attacker = helper.spawn(EntityType.STRAY, 1, 1, 1);
        Player target = beside(helper, attacker, 2);
        List<VfxPayload> sent = sent(() -> VfxEvents.on(attacker, EARTH_IMPACT, target));
        Vec3 centre = target.getBoundingBox().getCenter();
        helper.assertTrue(sent.size() == 1 && centre.distanceToSqr(sent.get(0).x(), sent.get(0).y(), sent.get(0).z()) < 1.0E-6
                && sent.get(0).flags() == VfxPayload.FLAG_HIT && sent.get(0).target() == VfxPayload.NO_TARGET, "the centre, as before: " + sent);
        helper.succeed();
    }

    /** A strong hit keeps its matchup cue, which already draws the impact: never both. */
    @GameTest(template = TestSupport.EMPTY)
    public static void aStrongBossHitShowsOnlyItsMatchup(GameTestHelper helper) {
        BoneLord boss = boneLord(helper, B.phaseTwoHealth());
        ServerPlayer light = TestSupport.realPlayer(helper.getLevel(), GameType.SURVIVAL);
        ObfuscationReflectionHelper.setPrivateValue(ServerPlayer.class, light, 0, "spawnInvulnerableTime");
        TestSupport.firstForm(light, "dawnblade");
        light.moveTo(boss.getX() + 1, boss.getY(), boss.getZ());
        List<VfxPayload> landed = sent(() -> boss.waveAmong(List.of(light)));
        helper.assertTrue(count(landed, Mitofus.id("matchup/strong_shadow")) == 1 && count(landed, SHADOW_IMPACT) == 0,
                "Shadow on a Light form: the strong cue alone: " + landed);
        BossTests.cleanUp(boss);
        helper.succeed();
    }

    /** The zone sounds once when it turns dangerous, not in the warning; each pulse marks only who stands in it. */
    @GameTest(template = TestSupport.EMPTY)
    public static void theShadowZoneOpensOnceAndMarksThoseInIt(GameTestHelper helper) {
        BossBalance.ShadowZone zone = B.shadowZone().orElseThrow();
        BoneLord boss = boneLord(helper, B.phaseThreeHealth());
        boss.waveAmong(List.of());
        Player inside = beside(helper, boss, 1);
        Player outside = beside(helper, boss, zone.radius() + 1);
        List<Player> players = List.of(inside, outside);
        List<VfxPayload> warning = sent(() -> zoneTicks(boss, players, zone.warningTicks() - 1));
        helper.assertTrue(count(warning, BoneLord.ZONE_OPEN_CUE) == 0 && count(warning, SHADOW_IMPACT) == 0, "nothing during the warning: " + warning);
        List<VfxPayload> opening = sent(() -> zoneTicks(boss, players, 1));
        helper.assertTrue(count(opening, BoneLord.ZONE_OPEN_CUE) == 1, "it opens when the warning ends: " + opening);
        List<VfxPayload> active = sent(() -> zoneTicks(boss, players, zone.durationTicks()));
        helper.assertTrue(count(active, BoneLord.ZONE_OPEN_CUE) == 0, "and only then");
        long pulses = count(active, BoneLord.ZONE_PULSE_CUE);
        helper.assertTrue(pulses == 4 && count(active, SHADOW_IMPACT) == pulses, "one impact per pulse, on the one inside: " + active);
        helper.assertTrue(boss.shadowZoneCentre().isEmpty(), "it lasts as long as before");

        boss.waveAmong(List.of());
        boss.kill(); // during the warning
        helper.assertTrue(sent(() -> zoneTicks(boss, players, zone.lifeTicks())).isEmpty(), "a zone cut short never opens");
        BossTests.cleanUp(boss);
        helper.succeed();
    }

    private static void zoneTicks(BoneLord boss, List<Player> players, int ticks) {
        for (int i = 0; i < ticks; i++) {
            players.forEach(player -> {
                player.invulnerableTime = 0;
                player.setHealth(player.getMaxHealth());
            });
            boss.tickShadowZone(players);
        }
    }

    /** A charge marks who it hurts; a shield that stops the damage shows no impact, though the throw stays. */
    @GameTest(template = TestSupport.EMPTY)
    public static void theChargeMarksAHitButNotABlock(GameTestHelper helper) {
        Tarasca boss = tarasca(helper);
        Player hit = beside(helper, boss, 3);
        float full = hit.getHealth();
        boss.startCharge(T, hit);
        List<VfxPayload> landed = sent(() -> boss.strike(hit, T.charge().damage(), T.charge().knockback()));
        helper.assertTrue(landed.size() == 1 && count(landed, EARTH_IMPACT) == 1, "one Earth impact: " + landed);
        assertInSight(helper, landed, EARTH_IMPACT, boss, hit);
        TestSupport.assertClose(helper, full - T.charge().damage(), hit.getHealth(), "the charge's own damage");

        // Another player: a blow this strong stuns the one it hurts, and a stunned player cannot raise a shield.
        Player blocker = beside(helper, boss, 3);
        blocker.moveTo(blocker.getX(), blocker.getY(), blocker.getZ(), 90.0f, 0.0f); // facing her
        blocker.setYHeadRot(90.0f);
        blocker.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(Items.SHIELD));
        blocker.startUsingItem(InteractionHand.OFF_HAND);
        int remaining = ObfuscationReflectionHelper.getPrivateValue(LivingEntity.class, blocker, "useItemRemaining");
        ObfuscationReflectionHelper.setPrivateValue(LivingEntity.class, blocker, remaining - 10, "useItemRemaining");
        helper.assertTrue(blocker.isBlocking(), "shield raised");
        List<VfxPayload> blocked = sent(() -> boss.strike(blocker, T.charge().damage(), T.charge().knockback()));
        TestSupport.assertClose(helper, full, blocker.getHealth(), "the shield stops the damage");
        helper.assertTrue(blocked.isEmpty(), "a blocked blow shows no impact: " + blocked);
        helper.assertTrue(blocker.getDeltaMovement().x > 0.3, "and still throws back: " + blocker.getDeltaMovement());
        boss.discard();
        helper.succeed();
    }

    /** Rubble marks who it hurts, and a blow on the shell shows its clank and nothing else. */
    @GameTest(template = TestSupport.EMPTY)
    public static void rubbleMarksAHitAndTheShellOnlyClanks(GameTestHelper helper) {
        Tarasca boss = tarasca(helper);
        Player near = beside(helper, boss, 1);
        Player far = beside(helper, boss, T.rubble().radius() + 2);
        List<VfxPayload> rubble = sent(() -> boss.rubbleAmong(List.of(near, far)));
        helper.assertTrue(count(rubble, Tarasca.RUBBLE_CUE) == 1 && count(rubble, EARTH_IMPACT) == 1 && rubble.size() == 2,
                "one ring and one impact: " + rubble);
        boss.startRoll(T);
        List<VfxPayload> shell = sent(() -> boss.hurt(boss.damageSources().playerAttack(near), 5.0f));
        helper.assertTrue(shell.size() == 1 && count(shell, Tarasca.CLANK_CUE) == 1, "the clank alone: " + shell);
        boss.discard();
        helper.succeed();
    }

    /** The end of her daze shows once, on the tick it always ended; if she dies dazed it never shows. */
    @GameTest(template = TestSupport.EMPTY)
    public static void theEndOfTheDazeShowsOnce(GameTestHelper helper) {
        int daze = T.charge().dazeSeconds() * 20;
        Tarasca boss = tarasca(helper);
        boss.endMove(T);
        List<VfxPayload> dazed = sent(() -> tick(boss, daze - 1));
        helper.assertTrue(boss.isDazed() && count(dazed, Tarasca.RECOVER_CUE) == 0, "still dazed, no cue: " + dazed);
        List<VfxPayload> recovered = sent(() -> tick(boss, 1));
        helper.assertTrue(boss.state() == Tarasca.State.WALK && count(recovered, Tarasca.RECOVER_CUE) == 1, "up again, one cue: " + recovered);
        helper.assertTrue(count(sent(() -> tick(boss, 5)), Tarasca.RECOVER_CUE) == 0, "and no more");
        boss.discard();

        Tarasca killed = tarasca(helper);
        killed.endMove(T);
        killed.kill();
        helper.assertTrue(count(sent(() -> tick(killed, 15)), Tarasca.RECOVER_CUE) == 0, "a dead boss does not recover");
        killed.discard();
        helper.succeed();
    }

    private static void tick(Tarasca boss, int ticks) {
        for (int i = 0; i < ticks; i++) {
            boss.tick();
        }
    }
}
