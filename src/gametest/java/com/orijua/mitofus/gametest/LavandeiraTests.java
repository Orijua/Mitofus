package com.orijua.mitofus.gametest;

import com.orijua.mitofus.Mitofus;
import com.orijua.mitofus.core.config.RegionMobBalance;
import com.orijua.mitofus.core.registry.ModEffects;
import com.orijua.mitofus.core.registry.ModEntities;
import com.orijua.mitofus.feature.mob.MobLevelService;
import com.orijua.mitofus.feature.quest.goal.GoalTracker;
import com.orijua.mitofus.feature.region.Lavandeira;
import com.orijua.mitofus.feature.region.LavandeiraNight;
import com.orijua.mitofus.feature.world.WashingPlace;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Marker;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.animal.Pig;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.event.EventHooks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.List;
import java.util.Optional;

/** The lavandeira: her sheet, her blessing, her fight and her nights. She is ticked by hand, so nothing depends on the clock. */
@GameTestHolder(Mitofus.MODID)
@PrefixGameTestTemplate(false)
public final class LavandeiraTests {
    private static final RegionMobBalance.Lavandeira L = RegionMobBalance.Lavandeira.DEFAULT;

    private LavandeiraTests() {
    }

    /** She stands in the middle and is not moved by anything but the test. */
    private static Lavandeira washer(GameTestHelper helper) {
        Lavandeira washer = helper.spawn(ModEntities.LAVANDEIRA.get(), 1, 1, 1);
        washer.setNoGravity(true);
        return washer;
    }

    /** A player two blocks south of her. */
    private static ServerPlayer passerBy(GameTestHelper helper, Lavandeira washer) {
        ServerPlayer player = TestSupport.fakePlayer(helper);
        player.setPos(washer.position().add(0, 0, 2));
        return player;
    }

    private static void tick(Lavandeira washer, double seconds) {
        for (int i = 0; i < Math.round(seconds * 20) && !washer.isRemoved(); i++) {
            washer.tick();
        }
    }

    /** Takes the sheet and waits until she leans, to {@code side}, and an answer counts. She looks south: her left is east. */
    private static void wring(GameTestHelper helper, Lavandeira washer, ServerPlayer player, int side) {
        helper.assertTrue(washer.state() == Lavandeira.State.WASHING, "she washes until she is asked");
        washer.interact(player, InteractionHand.MAIN_HAND);
        helper.assertTrue(washer.state() == Lavandeira.State.OFFERING, "she holds out one end of the sheet");
        tick(washer, L.offerSeconds());
        helper.assertTrue(washer.state() == Lavandeira.State.LEANING, "she leans");
        washer.leanTo(side, player);
        tick(washer, L.readSeconds());
        helper.assertTrue(washer.state() == Lavandeira.State.LEANING && washer.leanSide() == side, "she waits for the answer");
    }

    private static void step(ServerPlayer player, double east, double south) {
        player.setPos(player.position().add(east, 0, south));
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void againstHerLeanSheBlessesAndFades(GameTestHelper helper) {
        for (int side : new int[]{1, -1}) {
            Lavandeira washer = washer(helper);
            ServerPlayer player = passerBy(helper, washer);
            wring(helper, washer, player, side);
            step(player, -side, 0);
            tick(washer, 0.05);
            helper.assertTrue(washer.state() == Lavandeira.State.NODDING, "she nods, side " + side + ": " + washer.state());
            helper.assertFalse(player.hasEffect(MobEffects.ABSORPTION), "not blessed yet");
            tick(washer, L.nodSeconds());
            MobEffectInstance blessing = player.getEffect(MobEffects.ABSORPTION);
            helper.assertTrue(blessing != null && blessing.getAmplifier() == 0 && blessing.getDuration() == 6000, "two golden hearts, 5 minutes: " + blessing);
            helper.assertTrue(washer.isRemoved(), "she fades");
            helper.assertTrue(GoalTracker.milestones(player, Lavandeira.MET) == 1, "met once: the rumor is solved");
            player.removeAllEffects();
        }
        helper.succeed();
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void withHerLeanSheFights(GameTestHelper helper) {
        for (int side : new int[]{1, -1}) {
            Lavandeira washer = washer(helper);
            ServerPlayer player = passerBy(helper, washer);
            wring(helper, washer, player, side);
            step(player, side, 0);
            tick(washer, 0.05);
            helper.assertTrue(washer.state().fighting(), "she fights, side " + side + ": " + washer.state());
            helper.assertTrue(washer.getTarget() == player, "the one who twisted with her");
            helper.assertFalse(player.hasEffect(MobEffects.ABSORPTION), "no blessing");
            washer.discard();
        }
        helper.succeed();
    }

    /** Letting go in any way is safe, leaves nothing on the player, and she can be asked again. */
    @GameTest(template = TestSupport.EMPTY)
    public static void leavingOrNotAnsweringIsSafe(GameTestHelper helper) {
        Lavandeira washer = washer(helper);
        ServerPlayer player = passerBy(helper, washer);
        wring(helper, washer, player, 1);
        tick(washer, L.leanSeconds() + L.answerSeconds());
        helper.assertTrue(washer.state() == Lavandeira.State.WASHING, "no answer: she washes again, not " + washer.state());

        wring(helper, washer, player, 1);
        step(player, 0.8, 1.5);
        tick(washer, 0.05);
        helper.assertTrue(washer.state() == Lavandeira.State.LEANING, "walking away is not an answer, even a little to her side");
        step(player, 0, 8);
        tick(washer, 0.05);
        helper.assertTrue(washer.state() == Lavandeira.State.WASHING, "gone: she washes again");
        helper.assertTrue(player.getActiveEffects().isEmpty(), "nothing stays on the player");

        step(player, -0.8, -9.5);
        wring(helper, washer, player, -1);
        player.setHealth(0);
        tick(washer, 0.05);
        helper.assertTrue(washer.state() == Lavandeira.State.WASHING, "a dead player holds no sheet");
        washer.discard();
        helper.succeed();
    }

    /** Slowed, stunned or riding, a step to her side is not a wrong answer. */
    @GameTest(template = TestSupport.EMPTY)
    public static void aPlayerWhoCannotStepFreelyIsNeverWrong(GameTestHelper helper) {
        for (var held : List.of(ModEffects.SLOWED, ModEffects.STUNNED)) {
            Lavandeira washer = washer(helper);
            ServerPlayer player = passerBy(helper, washer);
            wring(helper, washer, player, 1);
            player.addEffect(new MobEffectInstance(held, 200));
            step(player, 1, 0);
            tick(washer, 0.05);
            helper.assertTrue(washer.state() == Lavandeira.State.LEANING, "held by " + held.getRegisteredName() + ": " + washer.state());
            washer.discard();
        }
        Lavandeira washer = washer(helper);
        ServerPlayer rider = TestSupport.realPlayer(helper.getLevel(), GameType.SURVIVAL); // a fake one cannot ride
        rider.setPos(washer.position().add(0, 0, 2));
        wring(helper, washer, rider, 1);
        Pig pig = helper.spawnWithNoFreeWill(EntityType.PIG, 1, 1, 2);
        helper.assertTrue(rider.startRiding(pig, true), "the player rides");
        step(rider, 1, 0);
        tick(washer, 0.05);
        helper.assertTrue(washer.state() == Lavandeira.State.LEANING, "riding: " + washer.state());
        rider.stopRiding();
        pig.discard();
        washer.discard();
        helper.succeed();
    }

    /** Only one player holds the sheet, and a blow from anyone ends it: no blessing, even if she was already nodding. */
    @GameTest(template = TestSupport.EMPTY)
    public static void aBlowFromAnyoneStartsTheFight(GameTestHelper helper) {
        for (boolean nodding : new boolean[]{false, true}) {
            Lavandeira washer = washer(helper);
            ServerPlayer player = passerBy(helper, washer);
            ServerPlayer other = passerBy(helper, washer);
            wring(helper, washer, player, 1);
            washer.interact(other, InteractionHand.MAIN_HAND);
            helper.assertTrue(washer.state() == Lavandeira.State.LEANING, "a second player cannot take the sheet");
            if (nodding) {
                step(player, -1, 0);
                tick(washer, 0.05);
                helper.assertTrue(washer.state() == Lavandeira.State.NODDING, "she nods");
            }
            washer.hurt(washer.damageSources().playerAttack(other), 1.0f);
            helper.assertTrue(washer.state().fighting() && washer.getTarget() == other, "she turns on the one who hit her");
            tick(washer, L.nodSeconds() + 0.1);
            helper.assertFalse(player.hasEffect(MobEffects.ABSORPTION), "no blessing");
            washer.discard();
        }
        helper.succeed();
    }

    /** The crack lands only after its warning, only in front of her, and slows for 2 s; then she stands still for a moment. */
    @GameTest(template = TestSupport.EMPTY)
    public static void theSheetCracksInFrontAfterItsWarning(GameTestHelper helper) {
        Lavandeira washer = washer(helper);
        washer.hurt(washer.damageSources().playerAttack(TestSupport.fakePlayer(helper)), 1.0f);
        Pig front = pigAt(helper, washer, 0, 1.2);
        Pig behind = pigAt(helper, washer, 0, -1.2);
        Pig aside = pigAt(helper, washer, 1.2, 0);
        washer.setTarget(front);
        tick(washer, 0.05);
        helper.assertTrue(washer.state() == Lavandeira.State.WARNING, "in reach she warns: " + washer.state());
        tick(washer, L.whip().warningSeconds() - 0.05);
        helper.assertTrue(washer.state() == Lavandeira.State.WARNING && front.getHealth() == front.getMaxHealth(), "nothing before the warning ends");
        tick(washer, 0.05);
        helper.assertTrue(washer.state() == Lavandeira.State.RECOVERING, "then it lands: " + washer.state());
        helper.assertTrue(front.getHealth() < front.getMaxHealth(), "it hurts what is in front");
        MobEffectInstance slow = front.getEffect(ModEffects.SLOWED);
        helper.assertTrue(slow != null && slow.getDuration() == 40, "and slows it for 2 s: " + slow);
        for (Pig missed : List.of(behind, aside)) {
            helper.assertTrue(missed.getHealth() == missed.getMaxHealth() && !missed.hasEffect(ModEffects.SLOWED), "behind and beside her it misses");
        }

        // The next one: the target leaves its line during the warning.
        front.setHealth(front.getMaxHealth());
        front.removeAllEffects();
        tick(washer, L.whip().recoverySeconds());
        tick(washer, 0.05);
        helper.assertTrue(washer.state() == Lavandeira.State.WARNING, "she warns again: " + washer.state());
        front.setPos(washer.position().add(-1.2, 0, 0));
        tick(washer, L.whip().warningSeconds());
        helper.assertTrue(washer.state() == Lavandeira.State.RECOVERING && front.getHealth() == front.getMaxHealth(), "a step aside avoids it");
        List.of(front, behind, aside, washer).forEach(net.minecraft.world.entity.Entity::discard);
        helper.succeed();
    }

    /** Inside the test's cell: its walls would hide anything farther from her. */
    private static Pig pigAt(GameTestHelper helper, Lavandeira washer, double east, double south) {
        Pig pig = helper.spawnWithNoFreeWill(EntityType.PIG, 1, 1, 1);
        pig.setNoGravity(true);
        pig.setPos(washer.position().add(east, 0, south));
        return pig;
    }

    /** With nobody left to fight she does not stay: she fades. */
    @GameTest(template = TestSupport.EMPTY)
    public static void leftAloneInAFightSheFades(GameTestHelper helper) {
        Lavandeira washer = washer(helper);
        ServerPlayer player = passerBy(helper, washer);
        washer.hurt(washer.damageSources().playerAttack(player), 1.0f);
        step(player, 0, 60);
        tick(washer, L.aloneSeconds() - 0.5);
        helper.assertFalse(washer.isRemoved(), "she looks for them first");
        tick(washer, 1.0);
        helper.assertTrue(washer.isRemoved(), "then she goes");
        helper.succeed();
    }

    /** One a night at her place: not after she is gone, not after a reload, not for a creative player and never in Peaceful. */
    @GameTest(template = TestSupport.EMPTY)
    public static void sheComesOnceANight(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        Marker basin = helper.spawn(EntityType.MARKER, new BlockPos(1, 1, 1));
        basin.addTag(WashingPlace.BASIN_TAG);
        basin.setYRot(180.0f);
        ServerPlayer player = TestSupport.fakePlayer(helper);
        ServerPlayer second = TestSupport.fakePlayer(helper);

        player.setGameMode(GameType.CREATIVE);
        LavandeiraNight.tick(level, List.of(player), 3);
        helper.assertTrue(washers(level, basin).isEmpty(), "not for a creative player alone");
        player.setGameMode(GameType.SURVIVAL);
        Difficulty before = level.getDifficulty();
        level.getServer().setDifficulty(Difficulty.PEACEFUL, true);
        LavandeiraNight.tick(level, List.of(player), 3);
        level.getServer().setDifficulty(before, true);
        helper.assertTrue(washers(level, basin).isEmpty(), "never in Peaceful");

        LavandeiraNight.tick(level, List.of(player, second), 3);
        LavandeiraNight.tick(level, List.of(player, second), 3);
        helper.assertTrue(washers(level, basin).size() == 1, "one, with two players near");
        Lavandeira washer = washers(level, basin).getFirst();
        TestSupport.assertClose(helper, 0, net.minecraft.util.Mth.degreesDifference(washer.getYRot(), 180.0f), "she looks at the water");
        washer.discard();
        CompoundTag saved = basin.saveWithoutId(new CompoundTag());
        basin.getPersistentData().remove("mitofus_last_night");
        basin.load(saved);
        LavandeiraNight.tick(level, List.of(player), 3);
        helper.assertTrue(washers(level, basin).isEmpty(), "no second one that night, also after a reload");
        LavandeiraNight.tick(level, List.of(player), 4);
        helper.assertTrue(washers(level, basin).size() == 1, "she is back the next night");
        washers(level, basin).forEach(Lavandeira::discard);
        basin.discard();
        helper.succeed();
    }

    private static List<Lavandeira> washers(ServerLevel level, Marker basin) {
        return level.getEntitiesOfClass(Lavandeira.class, AABB.ofSize(basin.position(), 3, 3, 3));
    }

    /** She fades at dawn, also when dawn passed while she was not loaded; a reload cuts the wringing and keeps her night. */
    @GameTest(template = TestSupport.EMPTY)
    public static void sheFadesAtDawn(GameTestHelper helper) {
        Lavandeira washer = washer(helper);
        ServerPlayer player = passerBy(helper, washer);
        wring(helper, washer, player, 1);
        washer.bindTo(3, 0);
        CompoundTag saved = washer.saveWithoutId(new CompoundTag());
        washer.discard();
        Lavandeira reloaded = ModEntities.LAVANDEIRA.get().create(helper.getLevel());
        reloaded.load(saved);
        helper.assertTrue(reloaded.state() == Lavandeira.State.WASHING, "nobody holds the sheet after a reload");
        reloaded.fadeAtDawn(true, 3);
        helper.assertFalse(reloaded.isRemoved(), "still her night");
        reloaded.fadeAtDawn(true, 4);
        helper.assertTrue(reloaded.isRemoved(), "loaded again in a later night, she is gone");

        Lavandeira other = washer(helper);
        other.bindTo(3, 0);
        other.fadeAtDawn(false, 3);
        helper.assertTrue(other.isRemoved(), "at dawn she fades");
        Lavandeira placed = washer(helper);
        placed.fadeAtDawn(false, 0);
        helper.assertFalse(placed.isRemoved(), "one placed by day with an egg stays");
        placed.discard();
        helper.succeed();
    }

    /** She is Water wherever she stands, with an ordinary level on top of her own numbers. */
    @GameTest(template = TestSupport.EMPTY)
    public static void sheIsWaterWithAnOrdinaryLevel(GameTestHelper helper) {
        Lavandeira washer = washer(helper);
        EventHooks.finalizeMobSpawn(washer, helper.getLevel(), helper.getLevel().getCurrentDifficultyAt(washer.blockPosition()), MobSpawnType.EVENT, null);
        helper.assertTrue(MobLevelService.get(washer).isLeveled(), "she has a level");
        helper.assertTrue(MobLevelService.get(washer).element().equals(Optional.of(Mitofus.id("water"))), "Water: " + MobLevelService.get(washer).element());
        var health = washer.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH);
        TestSupport.assertClose(helper, L.health(), health.getBaseValue(), "18 health before her level");
        helper.assertTrue(washer.getHealth() == washer.getMaxHealth(), "whole");
        helper.assertFalse(washer.removeWhenFarAway(10_000), "she does not despawn by distance");
        washer.discard();
        helper.succeed();
    }
}
