package com.orijua.mitofus.gametest;

import com.orijua.mitofus.Mitofus;
import com.orijua.mitofus.core.config.SkillBalance;
import com.orijua.mitofus.core.config.TrainingBalance;
import com.orijua.mitofus.core.registry.ModAttachments;
import com.orijua.mitofus.core.registry.ModDataComponents;
import com.orijua.mitofus.core.registry.ModEffects;
import com.orijua.mitofus.core.registry.ModEntities;
import com.orijua.mitofus.core.registry.ModItems;
import com.orijua.mitofus.feature.effect.EffectTargets;
import com.orijua.mitofus.feature.effect.MirrorArrow;
import com.orijua.mitofus.feature.effect.ProjectileElement;
import com.orijua.mitofus.feature.effect.SpellBolt;
import com.orijua.mitofus.feature.equipment.option.RolledOption;
import com.orijua.mitofus.feature.form.FormService;
import com.orijua.mitofus.feature.mob.MobElements;
import com.orijua.mitofus.feature.progression.ProgressionService;
import com.orijua.mitofus.feature.quest.goal.GoalTracker;
import com.orijua.mitofus.feature.skill.PlayerSkills;
import com.orijua.mitofus.feature.skill.SkillService;
import com.orijua.mitofus.feature.training.TrainingDummy;
import com.orijua.mitofus.feature.training.TrainingHitPayload;
import com.orijua.mitofus.feature.training.TrainingRound;
import com.orijua.mitofus.feature.training.TrainingRounds;
import com.orijua.mitofus.feature.view.Observation;
import com.orijua.mitofus.feature.view.ViewRules;
import com.orijua.mitofus.feature.weapon.AgingState;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.CombatRules;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.ThrownPotion;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.CommonHooks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/** The training dummy: placing and owning it, what a round measures and that hitting it pays nothing. */
@GameTestHolder(Mitofus.MODID)
@PrefixGameTestTemplate(false)
public final class TrainingDummyTests {
    private static final ResourceLocation EMBER_BLADE = Mitofus.id("ember_blade");
    private static final ResourceLocation FLAME_SLASH = Mitofus.id("flame_slash");
    private static final ResourceLocation FIRE = Mitofus.id("fire");
    /** The shipped profiles with a one-second round. */
    private static final TrainingBalance SHORT = new TrainingBalance(1, 32, TrainingBalance.DEFAULT.profiles());

    private TrainingDummyTests() {
    }

    private static TrainingDummy dummy(GameTestHelper helper, ServerPlayer owner, double x) {
        TrainingDummy dummy = helper.spawn(ModEntities.TRAINING_DUMMY.get(), new Vec3(x, 1, 2.5));
        dummy.setOwner(owner.getUUID());
        return dummy;
    }

    private static TrainingDummy dummy(GameTestHelper helper, ServerPlayer owner) {
        return dummy(helper, owner, 0.5);
    }

    /** One blow with no hurt cooldown left from the one before. */
    private static boolean hit(LivingEntity target, DamageSource source, float amount) {
        target.invulnerableTime = 0;
        return target.hurt(source, amount);
    }

    private static boolean hit(LivingEntity target, ServerPlayer player, float amount) {
        return hit(target, EffectTargets.attackSource(player), amount);
    }

    /** {@code arrow} is shot now and reaches {@code target} at once. */
    private static boolean land(LivingEntity target, Arrow arrow, ServerPlayer player, float amount) {
        target.level().addFreshEntity(arrow);
        boolean landed = hit(target, target.level().damageSources().arrow(arrow, player), amount);
        arrow.discard();
        return landed;
    }

    private static TrainingRound.Result now(GameTestHelper helper, ServerPlayer player) {
        Optional<TrainingRound.Result> current = TrainingRounds.current(player);
        helper.assertTrue(current.isPresent(), "a round is running");
        return current.get();
    }

    private static void click(TrainingDummy dummy, ServerPlayer player, boolean sneaking) {
        player.setShiftKeyDown(sneaking);
        dummy.interact(player, InteractionHand.MAIN_HAND);
        player.setShiftKeyDown(false);
    }

    private static int carried(ServerPlayer player) {
        return player.getInventory().countItem(ModItems.TRAINING_DUMMY.get());
    }

    // ---- placing and owning

    @GameTest(template = TestSupport.EMPTY)
    public static void itIsPlacedOnceAndPickedUpOnceByItsOwner(GameTestHelper helper) {
        ServerPlayer owner = TestSupport.fakePlayer(helper);
        ServerPlayer other = TestSupport.fakePlayer(helper);
        owner.getInventory().clearContent();
        other.getInventory().clearContent();
        BlockPos floor = new BlockPos(1, 1, 2);
        helper.setBlock(floor, Blocks.STONE);
        owner.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.TRAINING_DUMMY.get()));
        BlockPos at = helper.absolutePos(floor);
        BlockHitResult top = new BlockHitResult(Vec3.atCenterOf(at).add(0, 0.5, 0), Direction.UP, at, false);
        owner.getMainHandItem().useOn(new UseOnContext(owner, InteractionHand.MAIN_HAND, top));
        List<TrainingDummy> placed = helper.getEntities(ModEntities.TRAINING_DUMMY.get());
        helper.assertTrue(placed.size() == 1 && owner.getMainHandItem().isEmpty(), "placed, and the item is used up");
        TrainingDummy dummy = placed.getFirst();
        helper.assertTrue(dummy.owner().equals(Optional.of(owner.getUUID())), "it belongs to whoever placed it");

        owner.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.TRAINING_DUMMY.get()));
        owner.getMainHandItem().useOn(new UseOnContext(owner, InteractionHand.MAIN_HAND, top));
        helper.assertTrue(helper.getEntities(ModEntities.TRAINING_DUMMY.get()).size() == 1 && owner.getMainHandItem().getCount() == 1,
                "no room for a second one there: the item stays");
        owner.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);

        for (String id : List.of("armored", "elemental", "neutral")) {
            click(dummy, owner, false);
            helper.assertTrue(dummy.profile().id().equals(id), "next profile: " + dummy.profile().id());
        }
        click(dummy, other, false);
        click(dummy, other, true);
        helper.assertTrue(dummy.profile().id().equals("neutral") && !dummy.isRemoved() && carried(other) == 0, "someone else changes and takes nothing");
        helper.assertFalse(hit(dummy, other, 50), "nor do their blows land");

        click(dummy, owner, true);
        click(dummy, owner, true);
        helper.assertTrue(dummy.isRemoved() && carried(owner) == 1, "back in the bag, once: " + carried(owner));
        helper.succeed();
    }

    @GameTest(template = TestSupport.EMPTY, timeoutTicks = 60)
    public static void nothingBreaksMovesOrFeedsIt(GameTestHelper helper) {
        ServerPlayer owner = TestSupport.fakePlayer(helper);
        TrainingDummy dummy = dummy(helper, owner, 1.5);
        helper.assertTrue(ModEntities.TRAINING_DUMMY.get().getCategory() == MobCategory.MISC, "the world never spawns it");
        var damage = helper.getLevel().damageSources();
        Zombie zombie = helper.spawnWithNoFreeWill(EntityType.ZOMBIE, 0, 1, 0);
        for (DamageSource source : List.of(damage.generic(), damage.lava(), damage.inFire(), damage.onFire(), damage.cactus(), damage.magic(),
                damage.mobAttack(zombie), damage.explosion(null, null))) {
            helper.assertFalse(hit(dummy, source, 1000), source.getMsgId() + " does nothing");
        }
        helper.assertFalse(dummy.addEffect(new MobEffectInstance(ModEffects.BLEEDING, 100), zombie), "nor does a mob's status");
        helper.assertFalse(dummy.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 100), owner), "a boon does not take hold");
        helper.assertFalse(dummy.addEffect(new MobEffectInstance(MobEffects.INFESTED, 100), owner), "nor what would breed creatures");
        zombie.discard();
        helper.runAfterDelay(20, () -> {
            Vec3 before = dummy.position();
            dummy.knockback(5, 1, 1);
            dummy.push(3, 3, 3);
            hit(dummy, owner, 10_000);
            helper.runAfterDelay(10, () -> {
                helper.assertTrue(dummy.isAlive() && dummy.getHealth() == dummy.getMaxHealth(), "it stands");
                helper.assertTrue(dummy.position().distanceTo(before) < 1e-3, "where it was");
                dummy.kill();
                helper.assertTrue(dummy.isRemoved(), "/kill still removes it");
                helper.assertTrue(helper.getEntities(EntityType.ITEM).isEmpty() && helper.getEntities(EntityType.EXPERIENCE_ORB).isEmpty(), "and it leaves nothing");
                helper.succeed();
            });
        });
    }

    // ---- measuring

    @GameTest(template = TestSupport.EMPTY, timeoutTicks = 80)
    public static void aRoundMeasuresAcceptedDamageForItsWholeTime(GameTestHelper helper) {
        ServerPlayer player = TestSupport.fakePlayer(helper);
        TrainingDummy dummy = dummy(helper, player);
        TrainingBalance.withOverride(SHORT, () -> {
            helper.assertTrue(hit(dummy, player, 10), "the first blow lands");
            helper.assertFalse(dummy.hurt(EffectTargets.attackSource(player), 8), "a weaker one inside the hurt cooldown does not");
            dummy.hurt(EffectTargets.attackSource(player), 14); // the cooldown lets only the difference through
        });
        TrainingRound.Result early = now(helper, player);
        TestSupport.assertClose(helper, 14, early.damage(), "10 and then 4 more");
        helper.assertTrue(early.hits() == 2 && early.criticals() == 0, "two hits: " + early.hits());
        helper.runAfterDelay(25, () -> {
            helper.assertTrue(TrainingRounds.current(player).isEmpty(), "the second is over");
            TrainingRound.Result result = TrainingRounds.last(player, "neutral").orElseThrow();
            TestSupport.assertClose(helper, 14, result.dps(), "14 damage in one second, pause included");
            helper.assertTrue(hit(dummy, player, 10), "blows still land after it");
            helper.assertTrue(TrainingRounds.current(player).isEmpty(), "but none opens a round by itself");
            click(dummy, player, false);
            helper.assertTrue(dummy.profile().id().equals("neutral"), "the first click asks for another round, it does not change the profile");
            hit(dummy, player, 10);
            helper.assertTrue(now(helper, player).hits() == 1, "a new round starts from nothing");
            click(dummy, player, false);
            click(dummy, player, false);
            helper.assertTrue(TrainingRounds.current(player).isEmpty(), "a click in the middle drops the round");
            dummy.discard();
            helper.succeed();
        });
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void eachProfileTakesDamageByTheOrdinaryRules(GameTestHelper helper) {
        ServerPlayer player = TestSupport.fakePlayer(helper);
        TrainingDummy dummy = dummy(helper, player);
        dummy.setProfile(TrainingBalance.DEFAULT.profile("armored"));
        DamageSource source = EffectTargets.attackSource(player);
        hit(dummy, source, 20);
        TestSupport.assertClose(helper, CombatRules.getDamageAfterAbsorb(dummy, 20, source, 15, 0), now(helper, player).damage(), "15 armor");
        dummy.setProfile(TrainingBalance.DEFAULT.profile("elemental"));
        helper.assertTrue(TrainingRounds.current(player).isEmpty(), "another profile is another round");
        helper.assertTrue(MobElements.of(dummy).equals(Optional.of(Mitofus.id("earth"))), "it defends as earth");
        dummy.setProfile(TrainingBalance.DEFAULT.profile("neutral"));
        helper.assertTrue(MobElements.of(dummy).isEmpty() && dummy.getArmorValue() == 0, "and neutral as nothing");
        dummy.discard();
        helper.succeed();
    }

    /** Every blow that deals damage tells its own number at once, measured or not; a refused one tells none. */
    @GameTest(template = TestSupport.EMPTY)
    public static void everyBlowTellsItsDamageAtOnce(GameTestHelper helper) {
        ServerPlayer player = TestSupport.fakePlayer(helper);
        ServerPlayer other = TestSupport.fakePlayer(helper);
        TrainingDummy dummy = dummy(helper, player);
        List<TrainingHitPayload> told = new ArrayList<>();
        TrainingHitPayload.recording(told::add, () -> {
            hit(dummy, player, 5);
            CommonHooks.fireCriticalHit(player, dummy, true, 1.5f);
            TrainingDummy.element(dummy, Optional.of(FIRE));
            hit(dummy, player, 7);
            hit(dummy, other, 9);
        });
        helper.assertTrue(told.size() == 2, "the owner's two blows and not the stranger's: " + told);
        double measured = now(helper, player).damage();
        helper.assertTrue(Math.abs(told.get(0).damage() + told.get(1).damage() - measured) < 0.01, "the numbers add up to the round");
        helper.assertTrue(!told.get(0).critical() && told.get(0).color() == TrainingHitPayload.NO_ELEMENT, "a plain blow");
        helper.assertTrue(told.get(1).critical() && told.get(1).color() != TrainingHitPayload.NO_ELEMENT, "a critical blow of fire");
        dummy.discard();
        helper.succeed();
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void criticalHitsComeFromTheGameNotFromTheSizeOfTheBlow(GameTestHelper helper) {
        ServerPlayer player = TestSupport.fakePlayer(helper);
        TrainingDummy dummy = dummy(helper, player);
        hit(dummy, player, 500);
        helper.assertTrue(now(helper, player).criticals() == 0, "a huge blow is not a critical one");
        CommonHooks.fireCriticalHit(player, dummy, true, 1.5f);
        hit(dummy, player, 5);
        helper.assertTrue(now(helper, player).criticals() == 1, "a vanilla critical counts");
        hit(dummy, player, 5);
        helper.assertTrue(now(helper, player).criticals() == 1, "once");
        CommonHooks.fireCriticalHit(player, dummy, false, 1.0f);
        hit(dummy, player, 5);
        helper.assertTrue(now(helper, player).criticals() == 1, "a refused one does not");
        for (boolean crit : new boolean[]{true, false}) {
            Arrow arrow = new Arrow(helper.getLevel(), player, new ItemStack(Items.ARROW), null);
            arrow.setCritArrow(crit);
            land(dummy, arrow, player, 5);
            helper.assertTrue(now(helper, player).criticals() == 2, "only a fully drawn arrow does");
        }
        helper.assertTrue(now(helper, player).hits() == 6, "six hits in all");
        dummy.discard();
        helper.succeed();
    }

    @GameTest(template = TestSupport.EMPTY, timeoutTicks = 140)
    public static void statusesAndFireCountOnlyWhenThePlayerCausedThem(GameTestHelper helper) {
        ServerPlayer player = TestSupport.fakePlayer(helper);
        TrainingDummy dummy = dummy(helper, player);
        dummy.igniteForSeconds(3); // nobody's fire
        helper.assertTrue(dummy.addEffect(new MobEffectInstance(ModEffects.BLEEDING, 41), player), "the player's bleeding takes hold");
        helper.runAfterDelay(30, () -> {
            helper.assertTrue(TrainingRounds.current(player).isEmpty(), "neither a tick nor a stray fire opens a round");
            dummy.ready();
            helper.assertTrue(dummy.getActiveEffects().isEmpty() && dummy.getRemainingFireTicks() <= 0, "making it ready clears it");
            hit(dummy, player, 10);
            dummy.addEffect(new MobEffectInstance(ModEffects.BLEEDING, 41), player);
            // The first tick of each falls inside the hurt cooldown of the blow, as on any creature.
            helper.runAfterDelay(30, () -> {
                overTime(helper, player, "bleeding");
                dummy.ready();
                hit(dummy, player, 10);
                dummy.igniteForSeconds(2); // what Fire Aspect does right after the blow
                helper.runAfterDelay(30, () -> {
                    overTime(helper, player, "fire");
                    dummy.discard();
                    helper.succeed();
                });
            });
        });
    }

    /** One blow of 10 and at least one tick of {@code what}, which adds damage but no hit. */
    private static void overTime(GameTestHelper helper, ServerPlayer player, String what) {
        TrainingRound.Result result = now(helper, player);
        helper.assertTrue(result.hits() == 1, what + " ticks are not hits: " + result.hits());
        helper.assertTrue(result.overTime() >= 1, "but the damage of " + what + " counts: " + result.overTime());
        TestSupport.assertClose(helper, 10 + result.overTime(), result.damage(), "on top of the blow");
    }

    /** A flaming poisoned arrow of {@code player} that hangs in the air right before the dummy until it is sent on. */
    private static Arrow hanging(GameTestHelper helper, ServerPlayer player) {
        Arrow arrow = new Arrow(helper.getLevel(), player, new ItemStack(Items.ARROW), null);
        arrow.addEffect(new MobEffectInstance(MobEffects.POISON, 200));
        arrow.igniteForSeconds(100);
        hang(helper, arrow);
        return arrow;
    }

    private static void hang(GameTestHelper helper, Projectile shot) {
        shot.setNoGravity(true);
        shot.setPos(helper.absoluteVec(new Vec3(0.5, 2, 1.5)));
        helper.getLevel().addFreshEntity(shot);
    }

    private static void send(Projectile shot) {
        shot.setDeltaMovement(0, 0, 1.5);
    }

    /** Not the blow, nor its fire or poison: neither before nor after the first blow of the round, nor after being saved and loaded. */
    @GameTest(template = TestSupport.EMPTY, timeoutTicks = 160)
    public static void aShotFromBeforeTheRoundLeavesNothingInIt(GameTestHelper helper) {
        ServerPlayer player = TestSupport.fakePlayer(helper);
        TrainingDummy dummy = dummy(helper, player);
        Arrow early = hanging(helper, player);
        Arrow late = hanging(helper, player);
        Arrow unloaded = hanging(helper, player);
        ThrownPotion potion = new ThrownPotion(helper.getLevel(), player);
        potion.setItem(PotionContents.createItemStack(Items.SPLASH_POTION, Potions.POISON));
        hang(helper, potion);
        helper.runAfterDelay(5, () -> {
            CompoundTag saved = new CompoundTag();
            helper.assertTrue(unloaded.save(saved), "the arrow is saved (setup)");
            unloaded.discard();
            dummy.ready();
            send(early);
            helper.runAfterDelay(5, () -> {
                clean(helper, dummy, "an old arrow");
                helper.assertTrue(TrainingRounds.current(player).isEmpty(), "and it opens no round");
                hit(dummy, player, 10);
                send(late);
                send(potion);
                saved.remove("UUID");
                Entity loaded = EntityType.loadEntityRecursive(saved, helper.getLevel(), entity -> entity);
                helper.getLevel().addFreshEntity(loaded);
                send((Projectile) loaded);
                helper.runAfterDelay(30, () -> {
                    helper.assertTrue(potion.isRemoved(), "the potion broke (setup)");
                    clean(helper, dummy, "what was in the air");
                    TrainingRound.Result result = now(helper, player);
                    helper.assertTrue(result.hits() == 1 && result.overTime() == 0, "only the blow of this round counts: " + result);
                    List.of(early, late, loaded).forEach(Entity::discard);
                    send(hanging(helper, player));
                    helper.runAfterDelay(40, () -> {
                        TrainingRound.Result mine = now(helper, player);
                        helper.assertTrue(mine.hits() == 2 && mine.overTime() > 0 && dummy.hasEffect(MobEffects.POISON), "the same arrow shot now does all of it: " + mine);
                        dummy.discard();
                        helper.succeed();
                    });
                });
            });
        });
    }

    private static void clean(GameTestHelper helper, TrainingDummy dummy, String what) {
        helper.assertTrue(dummy.getActiveEffects().isEmpty() && dummy.getRemainingFireTicks() <= 0, what + " leaves neither fire nor poison");
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void aShotFromAnotherWeaponIsNotComparable(GameTestHelper helper) {
        ServerPlayer player = TestSupport.fakePlayer(helper);
        TrainingDummy dummy = dummy(helper, player);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.BOW));
        land(dummy, new Arrow(helper.getLevel(), player, new ItemStack(Items.ARROW), new ItemStack(Items.BOW)), player, 5);
        helper.assertTrue(now(helper, player).comparable() && now(helper, player).hits() == 1, "a shot of the bow in hand counts");
        land(dummy, new Arrow(helper.getLevel(), player, new ItemStack(Items.ARROW), new ItemStack(Items.CROSSBOW)), player, 5);
        helper.assertFalse(now(helper, player).comparable(), "one from a crossbow makes the round not comparable");
        dummy.discard();
        helper.succeed();
    }

    /** Swapped, used and swapped back between two ticks. */
    @GameTest(template = TestSupport.EMPTY)
    public static void aSwapInsideOneTickMakesTheRoundNotComparable(GameTestHelper helper) {
        ServerPlayer player = duelist(helper);
        TrainingDummy dummy = dummy(helper, player);
        ItemStack sword = player.getMainHandItem();
        hit(dummy, player, 5);
        hit(dummy, player, 5);
        helper.assertTrue(now(helper, player).comparable(), "the same sword and form");
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.DIAMOND_SWORD));
        hit(dummy, player, 5);
        player.setItemInHand(InteractionHand.MAIN_HAND, sword);
        helper.assertFalse(now(helper, player).comparable(), "one blow with another sword");
        dummy.ready();
        hit(dummy, player, 5);
        var forms = player.getData(ModAttachments.PLAYER_FORMS);
        FormService.forceUnequip(player);
        hit(dummy, player, 5);
        player.setData(ModAttachments.PLAYER_FORMS, forms);
        helper.assertFalse(now(helper, player).comparable(), "or without the form");
        dummy.discard();
        helper.succeed();
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void aShotThatOutlivesItsPlayerMeasuresNothing(GameTestHelper helper) {
        ServerPlayer player = TestSupport.fakePlayer(helper);
        TrainingDummy dummy = dummy(helper, player);
        hit(dummy, player, 5);
        player.setHealth(0);
        land(dummy, new Arrow(helper.getLevel(), player, new ItemStack(Items.ARROW), null), player, 5);
        helper.assertTrue(TrainingRounds.current(player).isEmpty(), "dead: the round is dropped and none is opened");
        ServerPlayer away = TestSupport.fakePlayerIn(helper.getLevel().getServer().getLevel(Level.NETHER));
        dummy.setOwner(away.getUUID());
        land(dummy, new Arrow(helper.getLevel(), away, new ItemStack(Items.ARROW), null), away, 5);
        helper.assertTrue(TrainingRounds.current(away).isEmpty(), "in another dimension: neither");
        dummy.discard();
        helper.succeed();
    }

    @GameTest(template = TestSupport.EMPTY, timeoutTicks = 80)
    public static void changingEquipmentMakesTheRoundNotComparableButWearDoesNot(GameTestHelper helper) {
        ServerPlayer player = TestSupport.fakePlayer(helper);
        TrainingDummy dummy = dummy(helper, player);
        ItemStack sword = new ItemStack(Items.IRON_SWORD);
        player.setItemInHand(InteractionHand.MAIN_HAND, sword);
        TrainingBalance.withOverride(SHORT, () -> hit(dummy, player, 10));
        sword.setDamageValue(7);
        helper.runAfterDelay(5, () -> {
            helper.assertTrue(now(helper, player).comparable(), "a worn sword is the same sword");
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.STONE_SWORD));
            helper.runAfterDelay(3, () -> {
                helper.assertFalse(now(helper, player).comparable(), "another one is not");
                player.setItemInHand(InteractionHand.MAIN_HAND, sword);
                helper.runAfterDelay(20, () -> {
                    helper.assertTrue(TrainingRounds.current(player).isEmpty() && TrainingRounds.last(player, "neutral").isEmpty(),
                            "and changing back does not mend it: nothing is kept to compare with");
                    dummy.discard();
                    helper.succeed();
                });
            });
        });
    }

    // ---- several players

    @GameTest(template = TestSupport.EMPTY)
    public static void playersNeverMixAndEachHasOneRound(GameTestHelper helper) {
        ServerPlayer one = TestSupport.fakePlayer(helper);
        ServerPlayer two = TestSupport.fakePlayer(helper);
        TrainingDummy first = dummy(helper, one, 0.5);
        TrainingDummy second = dummy(helper, two, 1.5);
        TrainingDummy spare = dummy(helper, one, 2.5);
        hit(first, one, 10);
        hit(second, two, 3);
        helper.assertFalse(hit(first, two, 100), "two's blow is refused on one's dummy");
        helper.assertFalse(first.addEffect(new MobEffectInstance(ModEffects.BLEEDING, 100), two), "so is their bleeding");
        hit(spare, one, 50);
        TestSupport.assertClose(helper, 10, now(helper, one).damage(), "one's round holds one's blows on that dummy only");
        TestSupport.assertClose(helper, 3, now(helper, two).damage(), "and two's holds two's");

        TrainingDummy shared = dummy(helper, one, 2.5);
        shared.setOwner(null);
        TrainingRounds.forget(one.getUUID());
        helper.assertTrue(TrainingRounds.current(one).isEmpty(), "logging out drops the round");
        helper.assertTrue(hit(shared, one, 10) && !hit(shared, two, 10), "with no owner it is whoever's round is running");
        TrainingRounds.forget(one.getUUID());
        TrainingRounds.forget(two.getUUID());
        helper.assertTrue(hit(shared, two, 10), "and free again after it");
        TrainingRounds.forget(two.getUUID());
        List.of(first, second, spare, shared).forEach(TrainingDummy::discard);
        helper.succeed();
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void theServerHasALimitOfRounds(GameTestHelper helper) {
        ServerPlayer one = TestSupport.fakePlayer(helper);
        ServerPlayer two = TestSupport.fakePlayer(helper);
        TrainingDummy first = dummy(helper, one, 0.5);
        TrainingDummy second = dummy(helper, two, 1.5);
        hit(first, one, 10);
        TrainingBalance.withOverride(new TrainingBalance(15, 1, TrainingBalance.DEFAULT.profiles()), () -> {
            helper.assertTrue(hit(second, two, 10), "the blow lands");
            helper.assertTrue(TrainingRounds.current(two).isEmpty(), "but is not measured while the server is full");
        });
        first.discard();
        second.discard();
        helper.assertTrue(TrainingRounds.current(one).isEmpty(), "a dummy that goes takes its round with it");
        helper.succeed();
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void savingKeepsTheOwnerAndProfileAndNothingElse(GameTestHelper helper) {
        ServerPlayer player = TestSupport.fakePlayer(helper);
        TrainingDummy dummy = dummy(helper, player);
        dummy.setProfile(TrainingBalance.DEFAULT.profile("armored"));
        hit(dummy, player, 10);
        dummy.igniteForSeconds(5);
        dummy.addEffect(new MobEffectInstance(ModEffects.BLEEDING, 400), player);
        CompoundTag saved = dummy.saveWithoutId(new CompoundTag());
        dummy.discard();
        TrainingDummy loaded = ModEntities.TRAINING_DUMMY.get().create(helper.getLevel());
        loaded.load(saved);
        helper.assertTrue(loaded.owner().equals(Optional.of(player.getUUID())) && loaded.profile().id().equals("armored"), "owner and profile are back");
        helper.assertTrue(loaded.getArmorValue() == 15, "with its armor");
        helper.assertTrue(loaded.getActiveEffects().isEmpty() && loaded.getRemainingFireTicks() <= 0 && TrainingRounds.current(player).isEmpty(),
                "no status, fire or round comes back");
        saved.putString("MitofusProfile", "no_longer_there");
        loaded.load(saved);
        helper.assertTrue(loaded.profile().id().equals("neutral") && loaded.getArmorValue() == 0, "a profile the data lost becomes the first one");
        helper.succeed();
    }

    // ---- no rewards

    private static ServerPlayer duelist(GameTestHelper helper) {
        ServerPlayer player = TestSupport.arcaneDuelist(helper, true);
        helper.assertTrue(FormService.equip(player, EMBER_BLADE) == FormService.Result.OK, "Ember Blade is worn");
        ItemStack sword = new ItemStack(Items.IRON_SWORD);
        sword.set(ModDataComponents.ITEM_OPTIONS, List.of(new RolledOption(Mitofus.id("life_steal"), 0.5f),
                new RolledOption(Mitofus.id("heal_on_kill"), 4f), new RolledOption(Mitofus.id("heal_allies"), 4f),
                new RolledOption(Mitofus.id("bleeding"), 1f)));
        player.setItemInHand(InteractionHand.MAIN_HAND, sword);
        player.setData(ModAttachments.MANA, 100f);
        player.setHealth(5);
        return player;
    }

    private static void castFlameSlash(GameTestHelper helper, ServerPlayer player) {
        PlayerSkills skills = SkillService.get(player);
        int slot = skills.slots().indexOf(Optional.of(FLAME_SLASH));
        player.setData(ModAttachments.PLAYER_SKILLS, skills.withCooldown(FLAME_SLASH, player.level().getGameTime()));
        SkillService.Result[] result = new SkillService.Result[1];
        SkillBalance.withOverride(new SkillBalance(0), () -> result[0] = SkillService.use(player, slot));
        helper.assertTrue(result[0] == SkillService.Result.SUCCESS, "Flame Slash goes off: " + result[0]);
    }

    private static int mastery(ServerPlayer player, ResourceLocation skill) {
        return player.getData(ModAttachments.SKILL_MASTERY).uses(skill);
    }

    private static int formXp(ServerPlayer player) {
        return FormService.forms(player).xpOf(EMBER_BLADE);
    }

    /** The same skill and blows on straw and on a zombie: the costs are the same, only the zombie pays. */
    @GameTest(template = TestSupport.EMPTY)
    public static void trainingCostsTheSameAndPaysNothing(GameTestHelper helper) {
        ServerPlayer player = duelist(helper);
        TrainingDummy dummy = dummy(helper, player);
        var stats = ProgressionService.get(player);
        var counters = GoalTracker.counters(player);
        var purse = player.getData(ModAttachments.PURSE);
        var identity = player.getData(ModAttachments.PLAYER_IDENTITY);
        var quests = player.getData(ModAttachments.PLAYER_QUESTS);

        castFlameSlash(helper, player);
        TrainingRound.Result result = now(helper, player);
        helper.assertTrue(result.hits() == 1 && result.byElement().keySet().equals(java.util.Set.of(FIRE)), "the skill is measured as fire: " + result);
        helper.assertTrue(dummy.hasEffect(ModEffects.BLEEDING), "an effect on the target still happens");
        helper.assertTrue(player.getData(ModAttachments.MANA) < 100f, "the mana is spent");
        helper.assertTrue(player.getMainHandItem().getDamageValue() == 1, "and the sword wears");
        helper.assertTrue(SkillService.get(player).cooldownRemaining(FLAME_SLASH, player.level().getGameTime()) > 0, "and the skill rests");
        hit(dummy, player, 10_000);

        helper.assertTrue(player.getHealth() == 5, "no life back: " + player.getHealth());
        helper.assertTrue(mastery(player, FLAME_SLASH) == 0, "no skill mastery");
        helper.assertTrue(formXp(player) == 0, "no form XP");
        helper.assertTrue(ProgressionService.get(player).equals(stats), "no experience");
        helper.assertTrue(GoalTracker.counters(player).equals(counters), "no kill or quest counter");
        helper.assertTrue(player.getData(ModAttachments.PURSE).equals(purse) && player.getData(ModAttachments.PLAYER_IDENTITY).equals(identity)
                && player.getData(ModAttachments.PLAYER_QUESTS).equals(quests), "no coins, titles or quests");
        helper.assertTrue(dummy.getKillCredit() == null, "and nobody is credited with it");
        dummy.discard();

        Zombie zombie = helper.spawn(EntityType.ZOMBIE, new Vec3(0.5, 1, 2.5));
        zombie.setNoAi(true);
        castFlameSlash(helper, player);
        helper.assertTrue(mastery(player, FLAME_SLASH) == 1 && formXp(player) > 0 && player.getHealth() > 5, "a real enemy pays as always");
        hit(zombie, player, 10_000);
        helper.assertTrue(!GoalTracker.counters(player).equals(counters) && !ProgressionService.get(player).equals(stats), "and so does its death");
        helper.killAllEntitiesOfClass(ItemEntity.class);
        helper.succeed();
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void aBlowThatAlsoReachesARealEnemyPaysForThatEnemy(GameTestHelper helper) {
        ServerPlayer player = duelist(helper);
        TrainingDummy dummy = dummy(helper, player, 0.2);
        Zombie zombie = helper.spawn(EntityType.ZOMBIE, new Vec3(0.9, 1, 2.5));
        zombie.setNoAi(true);
        castFlameSlash(helper, player);
        helper.assertTrue(zombie.getHealth() < zombie.getMaxHealth() && now(helper, player).hits() == 1, "both are hit, the dummy's alone is measured");
        helper.assertTrue(mastery(player, FLAME_SLASH) == 1 && formXp(player) > 0, "the zombie gives its mastery and form XP");
        zombie.discard();
        dummy.discard();
        helper.succeed();
    }

    private static final ResourceLocation PIERCING_SHOT = Mitofus.id("piercing_shot");
    private static final ResourceLocation AIMED_SHOT = Mitofus.id("aimed_shot");
    private static final ResourceLocation FLAME_BOLT = Mitofus.id("flame_bolt");

    /** An archer with a bow, looking at a wall two blocks away that stops every shot. */
    private static ServerPlayer archer(GameTestHelper helper, ResourceLocation skill) {
        ServerPlayer player = TestSupport.armedPlayer(helper);
        for (int y = 1; y <= 2; y++) {
            for (int x = 0; x <= 2; x++) {
                helper.setBlock(x, y, 2, Blocks.STONE);
            }
        }
        SkillService.learn(player, skill);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.BOW));
        return player;
    }

    private static void shoot(GameTestHelper helper, ServerPlayer player, ResourceLocation skill) {
        player.setData(ModAttachments.MANA, 100f);
        PlayerSkills skills = SkillService.get(player);
        player.setData(ModAttachments.PLAYER_SKILLS, skills.withCooldown(skill, player.level().getGameTime()));
        SkillService.Result[] result = new SkillService.Result[1];
        SkillBalance.withOverride(new SkillBalance(0), () -> result[0] = SkillService.use(player, skills.slots().indexOf(Optional.of(skill))));
        helper.assertTrue(result[0] == SkillService.Result.SUCCESS, skill + " goes off: " + result[0]);
        helper.assertTrue(player.getData(ModAttachments.MANA) < 100f, "and costs its mana");
    }

    private static TrainingDummy straw(GameTestHelper helper, ServerPlayer player) {
        TrainingDummy dummy = helper.spawn(ModEntities.TRAINING_DUMMY.get(), new Vec3(0.5, 1, 1.3));
        dummy.setOwner(player.getUUID());
        return dummy;
    }

    private static Zombie enemy(GameTestHelper helper) {
        Zombie zombie = helper.spawn(EntityType.ZOMBIE, new Vec3(0.5, 1, 1.7));
        zombie.setNoAi(true);
        return zombie;
    }

    /** What counts is what the shot hits, not where the player looked when they cast it. */
    @GameTest(template = TestSupport.EMPTY, timeoutTicks = 60)
    public static void aSkillShotPaysOnceForWhatItHits(GameTestHelper helper) {
        ServerPlayer player = archer(helper, AIMED_SHOT);
        shoot(helper, player, AIMED_SHOT);
        TrainingDummy unaimed = straw(helper, player);
        helper.runAfterDelay(5, () -> {
            helper.assertTrue(now(helper, player).hits() == 1, "a dummy that got in the way is hit");
            helper.assertTrue(mastery(player, AIMED_SHOT) == 0, "and pays nothing");
            shoot(helper, player, AIMED_SHOT);
            unaimed.discard();
            Zombie zombie = enemy(helper);
            helper.runAfterDelay(5, () -> {
                helper.assertTrue(zombie.getHealth() < zombie.getMaxHealth() && mastery(player, AIMED_SHOT) == 1, "aimed at straw, it hits a zombie: that pays");
                zombie.discard();
                shoot(helper, player, AIMED_SHOT);
                helper.runAfterDelay(5, () -> {
                    helper.assertTrue(mastery(player, AIMED_SHOT) == 2, "a plain miss pays as always, once the arrow is in the wall");
                    helper.killAllEntitiesOfClass(Arrow.class);
                    helper.succeed();
                });
            });
        });
    }

    @GameTest(template = TestSupport.EMPTY, timeoutTicks = 60)
    public static void aPiercingShotPaysOnlyForARealWound(GameTestHelper helper) {
        ServerPlayer player = archer(helper, PIERCING_SHOT);
        TrainingDummy first = straw(helper, player);
        Zombie zombie = enemy(helper);
        zombie.setInvulnerable(true);
        shoot(helper, player, PIERCING_SHOT);
        helper.runAfterDelay(5, () -> {
            helper.assertTrue(now(helper, player).hits() == 1 && mastery(player, PIERCING_SHOT) == 0, "a zombie that takes no damage does not make it a fight");
            first.discard();
            zombie.setInvulnerable(false);
            TrainingDummy second = straw(helper, player);
            helper.killAllEntitiesOfClass(Arrow.class);
            shoot(helper, player, PIERCING_SHOT);
            helper.runAfterDelay(5, () -> {
                helper.assertTrue(now(helper, player).hits() == 1 && zombie.getHealth() < zombie.getMaxHealth(), "both are hit");
                helper.assertTrue(mastery(player, PIERCING_SHOT) == 1, "the zombie pays, once: " + mastery(player, PIERCING_SHOT));
                second.discard();
                zombie.discard();
                helper.killAllEntitiesOfClass(Arrow.class);
                helper.succeed();
            });
        });
    }

    /** Three fireballs in a row: the hurt cooldown refuses the last ones, which are training all the same. */
    @GameTest(template = TestSupport.EMPTY, timeoutTicks = 60)
    public static void aSpreadOfFireballsAtADummyPaysNothing(GameTestHelper helper) {
        ServerPlayer player = archer(helper, FLAME_BOLT);
        player.moveTo(helper.absoluteVec(new Vec3(0.5, 1, -0.5))); // the bolts start a block ahead
        TrainingDummy dummy = straw(helper, player);
        shoot(helper, player, FLAME_BOLT);
        helper.runAfterDelay(10, () -> {
            helper.assertTrue(now(helper, player).hits() >= 1 && mastery(player, FLAME_BOLT) == 0, "measured, not paid");
            dummy.discard();
            Zombie zombie = enemy(helper);
            shoot(helper, player, FLAME_BOLT);
            helper.runAfterDelay(10, () -> {
                helper.assertTrue(mastery(player, FLAME_BOLT) == 1, "the same bolts at a zombie pay once");
                zombie.discard();
                helper.succeed();
            });
        });
    }

    @GameTest(template = TestSupport.EMPTY, timeoutTicks = 40)
    public static void aSkillShotKeepsTheWeaponItWasCastWith(GameTestHelper helper) {
        ServerPlayer player = archer(helper, AIMED_SHOT);
        TrainingDummy dummy = straw(helper, player);
        shoot(helper, player, AIMED_SHOT);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.IRON_SWORD));
        helper.runAfterDelay(5, () -> {
            helper.assertTrue(now(helper, player).hits() == 1 && !now(helper, player).comparable(), "shot with the bow, landed with the sword in hand");
            dummy.discard();
            helper.succeed();
        });
    }

    /** An elemental bolt (the Alchemist's Staff) is measured as its element, and the burn it lights is its player's. */
    @GameTest(template = TestSupport.EMPTY)
    public static void anElementalBoltIsMeasuredAsItsElement(GameTestHelper helper) {
        ServerPlayer player = TestSupport.fakePlayer(helper);
        TrainingDummy dummy = dummy(helper, player);
        SpellBolt bolt = new SpellBolt(helper.getLevel(), player, Vec3.ZERO);
        ProjectileElement.set(bolt, FIRE, 3);
        helper.getLevel().addFreshEntity(bolt);
        helper.assertTrue(hit(dummy, helper.getLevel().damageSources().thrown(bolt, player), 5), "the bolt lands");
        helper.assertTrue(now(helper, player).byElement().keySet().equals(java.util.Set.of(FIRE)) && dummy.getRemainingFireTicks() > 0, "as fire: " + now(helper, player));
        bolt.discard();
        dummy.discard();
        helper.succeed();
    }

    /** The Mirror Arrow's double strikes a creature for a blow on a creature and straw for a blow on straw, never across. */
    @GameTest(template = TestSupport.EMPTY)
    public static void theMirrorArrowNeverTurnsTrainingIntoRealDamage(GameTestHelper helper) {
        ServerPlayer player = duelist(helper);
        TrainingDummy dummy = dummy(helper, player);
        Zombie marked = helper.spawnWithNoFreeWill(EntityType.ZOMBIE, 2, 1, 2);
        Zombie other = helper.spawnWithNoFreeWill(EntityType.ZOMBIE, 2, 1, 0);
        MirrorArrow.mark(player, marked, 6, 1.0);
        hit(dummy, player, 5);
        helper.assertTrue(marked.getHealth() == marked.getMaxHealth() && player.getHealth() == 5 && formXp(player) == 0, "a blow on straw wounds and pays nothing");
        helper.assertTrue(MirrorArrow.mark(player, false).isPresent(), "and does not use the mark up");
        MirrorArrow.mark(player, dummy, 6, 1.0);
        helper.assertTrue(MirrorArrow.mark(player, false).isPresent(), "nor does marking the dummy");
        hit(other, player, 2);
        helper.assertTrue(marked.getHealth() < marked.getMaxHealth() && MirrorArrow.mark(player, false).isEmpty(), "a real blow is repeated on the real one");
        helper.assertTrue(now(helper, player).hits() == 1 && MirrorArrow.mark(player, true).isPresent(), "and not on the dummy");
        hit(dummy, player, 5);
        helper.assertTrue(now(helper, player).hits() == 3 && MirrorArrow.mark(player, true).isEmpty(), "a blow on straw is repeated on straw, once");
        List.of(dummy, marked, other).forEach(Entity::discard);
        helper.succeed();
    }

    /** Each new dummy would be another individual to study: none gives View or the milestone of the observation quests. */
    @GameTest(template = TestSupport.EMPTY)
    public static void studyingADummyTeachesNothing(GameTestHelper helper) {
        ServerPlayer player = TestSupport.fakePlayer(helper);
        Observation.forget(player);
        player.setData(ModAttachments.VIEW, 0);
        player.setShiftKeyDown(true);
        var counters = GoalTracker.counters(player);
        for (int i = 0; i < 2; i++) {
            TrainingDummy dummy = dummy(helper, player);
            study(player);
            dummy.discard();
        }
        helper.assertTrue(Observation.view(player) == 0 && GoalTracker.counters(player).equals(counters), "neither the first nor the next one");
        LivingEntity smith = helper.spawn(ModEntities.BLACKSMITH.get(), new Vec3(0.5, 1, 2.5));
        study(player);
        helper.assertTrue(Observation.view(player) == 1, "a character in the same place still does");
        smith.discard();
        player.setShiftKeyDown(false);
        helper.succeed();
    }

    private static void study(ServerPlayer player) {
        Observation.stop(player);
        for (int i = 0; i < ViewRules.OBSERVE_TICKS; i++) {
            Observation.observe(player, Observation.target(player));
        }
    }

    /** The Riverbank Falcata bleeds more as it ages, so straw must not age it. */
    @GameTest(template = TestSupport.EMPTY)
    public static void trainingDoesNotAgeAWeapon(GameTestHelper helper) {
        ServerPlayer player = TestSupport.fakePlayer(helper);
        ItemStack falcata = new ItemStack(ModItems.RIVERBANK_FALCATA.get());
        player.setItemInHand(InteractionHand.MAIN_HAND, falcata);
        TrainingDummy dummy = dummy(helper, player);
        hit(dummy, player, 5);
        helper.assertFalse(falcata.has(ModDataComponents.AGING), "still new");
        dummy.discard();
        Zombie zombie = helper.spawnWithNoFreeWill(EntityType.ZOMBIE, 1, 1, 2);
        hit(zombie, player, 5);
        helper.assertTrue(falcata.getOrDefault(ModDataComponents.AGING, AgingState.NEW).hits() == 1, "a real blow ages it");
        zombie.discard();
        helper.succeed();
    }

    /** A server player with its own advancements: a fake player never earns any. "Take Aim" asks for an arrow that hurts any creature: straw is not one. */
    @GameTest(template = TestSupport.EMPTY)
    public static void hittingStrawEarnsNoVanillaAdvancement(GameTestHelper helper) {
        ServerPlayer fake = TestSupport.fakePlayer(helper);
        ServerPlayer player = new ServerPlayer(fake.server, helper.getLevel(), new com.mojang.authlib.GameProfile(java.util.UUID.randomUUID(), "mitofus-archer"),
                net.minecraft.server.level.ClientInformation.createDefault());
        player.connection = fake.connection; // sends nothing
        player.moveTo(fake.position());
        TrainingDummy dummy = dummy(helper, player);
        AdvancementHolder takeAim = helper.getLevel().getServer().getAdvancements().get(ResourceLocation.withDefaultNamespace("adventure/shoot_arrow"));
        for (LivingEntity target : List.of(dummy, helper.spawnWithNoFreeWill(EntityType.ZOMBIE, 2, 1, 2))) {
            Arrow arrow = new Arrow(helper.getLevel(), player, new ItemStack(Items.ARROW), null);
            helper.assertTrue(land(target, arrow, player, 3), "the arrow lands");
            helper.assertTrue(player.getAdvancements().getOrStartProgress(takeAim).isDone() == (target != dummy), "Take Aim only from the zombie");
            target.discard();
        }
        helper.succeed();
    }
}
