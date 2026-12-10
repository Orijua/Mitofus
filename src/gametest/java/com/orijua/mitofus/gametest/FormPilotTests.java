package com.orijua.mitofus.gametest;

import com.orijua.mitofus.Mitofus;
import com.orijua.mitofus.core.registry.Definitions;
import com.orijua.mitofus.core.registry.ModAttachments;
import com.orijua.mitofus.core.registry.ModDatapackRegistries;
import com.orijua.mitofus.feature.effect.AreaDamageEffect;
import com.orijua.mitofus.feature.form.FinalClassAccess;
import com.orijua.mitofus.feature.form.FormService;
import com.orijua.mitofus.feature.progression.ClassService;
import com.orijua.mitofus.feature.quest.QuestDefinition;
import com.orijua.mitofus.feature.quest.QuestService;
import com.orijua.mitofus.feature.skill.SkillService;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.monster.Zombie;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.List;
import java.util.Optional;
import java.util.Set;

/** The Phase C pilot: the Arcane Duelist's Fire form (Ember Blade), its unlock quest, typed Flame Slash and form XP per action. */
@GameTestHolder(Mitofus.MODID)
@PrefixGameTestTemplate(false)
public final class FormPilotTests {
    private static final ResourceLocation QUEST = Mitofus.id("arcane_duelist_fire_unlock");
    private static final ResourceLocation EMBER_BLADE = Mitofus.id("ember_blade");
    private static final ResourceLocation SWORD = Mitofus.id("swordsman");
    private static final ResourceLocation ARCHER = Mitofus.id("archer");
    private static final ResourceLocation MAGE = Mitofus.id("mage");
    private static final ResourceLocation CLERIC = Mitofus.id("cleric");

    private FormPilotTests() {
    }

    private static QuestDefinition quest(GameTestHelper helper) {
        return Definitions.get(helper.getLevel(), ModDatapackRegistries.QUEST, QUEST).orElseThrow();
    }

    private static boolean ownsEmber(ServerPlayer player) {
        return FormService.owned(player).stream().anyMatch(o -> o.id().equals(EMBER_BLADE));
    }

    private static int progress(ServerPlayer player, GameTestHelper helper) {
        return QuestService.progress(player, QUEST, quest(helper), QuestService.get(player).active().get(QUEST));
    }

    private static void killHostile(GameTestHelper helper, ServerPlayer player, int times) {
        for (int i = 0; i < times; i++) {
            Zombie zombie = EntityType.ZOMBIE.create(helper.getLevel());
            NeoForge.EVENT_BUS.post(new LivingDeathEvent(zombie, player.damageSources().playerAttack(player)));
        }
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void theUnlockQuestNeedsTheFullTrioAtLevelFiftyInAnySlotOrder(GameTestHelper helper) {
        ServerPlayer low = TestSupport.arcaneDuelist(helper, false);
        TestSupport.characterLevel(low, 49);
        helper.assertFalse(QuestService.canAccept(low, QUEST, quest(helper)), "refused at level 49");
        helper.assertFalse(QuestService.listedFor(low, QUEST, quest(helper)), "hidden at level 49");

        ServerPlayer twoSlots = TestSupport.fakePlayer(helper);
        TestSupport.characterLevel(twoSlots, 50);
        ClassService.forceClass(twoSlots, 0, SWORD);
        ClassService.forceClass(twoSlots, 1, MAGE);
        helper.assertFalse(QuestService.canAccept(twoSlots, QUEST, quest(helper)), "refused with two branches");
        helper.assertFalse(QuestService.listedFor(twoSlots, QUEST, quest(helper)), "hidden before the final class is held");

        List<List<ResourceLocation>> orders = List.of(List.of(SWORD, ARCHER, MAGE), List.of(SWORD, MAGE, ARCHER),
                List.of(ARCHER, SWORD, MAGE), List.of(ARCHER, MAGE, SWORD), List.of(MAGE, SWORD, ARCHER), List.of(MAGE, ARCHER, SWORD));
        for (List<ResourceLocation> order : orders) {
            ServerPlayer player = TestSupport.fakePlayer(helper);
            TestSupport.characterLevel(player, 50);
            for (int slot = 0; slot < 3; slot++) {
                ClassService.forceClass(player, slot, order.get(slot));
            }
            helper.assertTrue(QuestService.canAccept(player, QUEST, quest(helper)), "accepted in order " + order);
            helper.assertFalse(ownsEmber(player), "no form before the quest, order " + order);
        }
        helper.succeed();
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void twentyHostileKillsUnlockEmberBladeAndPassiveKillsDoNotCount(GameTestHelper helper) {
        ServerPlayer player = TestSupport.arcaneDuelist(helper, false);
        helper.assertTrue(FormService.equip(player, EMBER_BLADE) == FormService.Result.LOCKED, "the server refuses the form before the quest");
        killHostile(helper, player, 3);
        helper.assertTrue(QuestService.accept(player, QUEST) == QuestService.Result.SUCCESS, "accepted");
        helper.assertTrue(progress(player, helper) == 0, "kills before accepting do not count");
        TestSupport.kill(helper, player, EntityType.COW);
        helper.assertTrue(progress(player, helper) == 0, "a passive kill does not count");
        killHostile(helper, player, 19);
        helper.assertTrue(QuestService.claim(player, QUEST) == QuestService.Result.NOT_DONE, "19 kills are not enough");
        TestSupport.inWorld(helper, false, () -> killHostile(helper, player, 1));
        helper.assertTrue(progress(player, helper) == 20, "a hostile kill outside the Mitofus world counts too");
        helper.assertTrue(QuestService.claim(player, QUEST) == QuestService.Result.SUCCESS, "claimed");
        helper.assertTrue(ownsEmber(player), "Ember Blade is theirs");
        helper.assertTrue(FormService.equip(player, EMBER_BLADE) == FormService.Result.OK, "and can be worn");
        helper.succeed();
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void aSwordsmanAloneNoLongerGetsEmberBlade(GameTestHelper helper) {
        ServerPlayer player = TestSupport.fakePlayer(helper);
        ClassService.chooseClass(player, 0, SWORD);
        ClassService.setClassLevel(player, 0, 60);
        player.setData(ModAttachments.PLAYER_FORMS, FormService.forms(player).withXp(EMBER_BLADE, 420).withEquipped(Optional.of(EMBER_BLADE)));
        helper.assertFalse(ownsEmber(player), "the old level route is gone");
        helper.assertFalse(FormService.forceEquip(player, EMBER_BLADE), "not even the operator can put it on");
        helper.assertTrue(FormService.equipped(player).isEmpty(), "an old save's equipped Ember Blade comes off");
        helper.assertTrue(FormService.forms(player).xpOf(EMBER_BLADE) == 420, "its XP is kept");
        helper.succeed();
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void leavingTheTrioRestartsTheQuestAndTheCompletedUnlockReturnsWithIt(GameTestHelper helper) {
        ServerPlayer player = TestSupport.arcaneDuelist(helper, false);
        QuestService.accept(player, QUEST);
        killHostile(helper, player, 5);
        helper.assertTrue(progress(player, helper) == 5, "five kills");
        ClassService.forceClass(player, 1, CLERIC);
        helper.assertTrue(QuestService.get(player).isActive(QUEST), "it stays in the journal");
        helper.assertTrue(progress(player, helper) == 0, "progress restarts on leaving");
        killHostile(helper, player, 4);
        helper.assertTrue(QuestService.claim(player, QUEST) != QuestService.Result.SUCCESS, "it cannot be claimed without the trio");
        ClassService.forceClass(player, 1, ARCHER);
        helper.assertTrue(progress(player, helper) == 0, "kills made without the trio do not count");

        ServerPlayer done = TestSupport.arcaneDuelist(helper, true);
        FormService.forceEquip(done, EMBER_BLADE);
        FormService.setLevel(done, EMBER_BLADE, 12);
        ClassService.forceClass(done, 2, CLERIC);
        helper.assertFalse(ownsEmber(done), "no access with another final class");
        helper.assertTrue(FormService.forms(done).equipped().isEmpty(), "taken off on the branch change");
        helper.assertFalse(SkillService.get(done).knows(Mitofus.id("flame_slash")), "its skill goes with it");
        ClassService.forceClass(done, 2, MAGE);
        helper.assertTrue(ownsEmber(done), "the completed unlock returns with the trio");
        FormService.forceEquip(done, EMBER_BLADE);
        helper.assertTrue(FormService.equipped(done).orElseThrow().level() == 12, "with its form level");
        helper.succeed();
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void formXpIsSharedByIdButAccessIsPerFinalClass(GameTestHelper helper) {
        // Test-only fixture: a second final class (swordsman, cleric, mage) whose own unlock quest gives the same form.
        QuestDefinition real = quest(helper);
        ResourceLocation fixtureId = Mitofus.id("test_second_trio_unlock");
        QuestDefinition fixture = new QuestDefinition(real.name(), real.description(), real.goal(), Optional.empty(), Optional.empty(),
                Optional.empty(), 0, List.of(), Optional.empty(), Optional.empty(), false, Optional.empty(), List.of(), Optional.empty(),
                Optional.empty(), 0, Optional.empty(), Optional.of(EMBER_BLADE), List.of(SWORD, CLERIC, MAGE), 50, Optional.empty(),
                Optional.empty(), List.of(), Optional.empty(), Optional.empty());
        var quests = List.of(new Definitions.Entry<>(QUEST, real), new Definitions.Entry<>(fixtureId, fixture));
        var duelistOnly = com.orijua.mitofus.feature.quest.PlayerQuests.EMPTY.complete(QUEST);
        helper.assertTrue(FinalClassAccess.forms(quests, duelistOnly, Set.of(SWORD, ARCHER, MAGE), 50).equals(Set.of(EMBER_BLADE)), "duelist access");
        helper.assertTrue(FinalClassAccess.forms(quests, duelistOnly, Set.of(SWORD, CLERIC, MAGE), 50).isEmpty(),
                "the duelist's unlock does not open the form for another final class");
        helper.assertTrue(FinalClassAccess.forms(quests, duelistOnly.complete(fixtureId), Set.of(CLERIC, MAGE, SWORD), 50)
                .equals(Set.of(EMBER_BLADE)), "the second final class opens it with its own unlock");
        helper.assertTrue(FinalClassAccess.forms(quests, duelistOnly, Set.of(SWORD, ARCHER, MAGE), 49).isEmpty(), "below level 50: no access");

        ServerPlayer player = TestSupport.arcaneDuelist(helper, true);
        FormService.forceEquip(player, EMBER_BLADE);
        FormService.setLevel(player, EMBER_BLADE, 7);
        int xp = FormService.forms(player).xpOf(EMBER_BLADE);
        player.setData(ModAttachments.PLAYER_FORMS, com.orijua.mitofus.feature.form.PlayerForms.CODEC
                .parse(net.minecraft.nbt.NbtOps.INSTANCE, com.orijua.mitofus.feature.form.PlayerForms.CODEC
                        .encodeStart(net.minecraft.nbt.NbtOps.INSTANCE, FormService.forms(player)).getOrThrow()).getOrThrow());
        helper.assertTrue(FormService.forms(player).xpOf(EMBER_BLADE) == xp, "one XP record by form ID survives saving");
        helper.succeed();
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void oneDamagingActionGivesOneCreditAndDamageOverTimeGivesNone(GameTestHelper helper) {
        ServerPlayer player = TestSupport.arcaneDuelist(helper, true);
        helper.assertFalse(FormService.creditAction(player), "no form, nothing");
        helper.assertTrue(FormService.forms(player).xpOf(EMBER_BLADE) == 0, "no XP without the form");
        FormService.forceEquip(player, EMBER_BLADE);
        Zombie first = helper.spawn(EntityType.ZOMBIE, 1, 2, 1);
        Zombie second = helper.spawn(EntityType.ZOMBIE, 2, 2, 1);
        first.hurt(player.damageSources().playerAttack(player), 2);
        second.hurt(player.damageSources().playerAttack(player), 2);
        helper.assertTrue(FormService.forms(player).xpOf(EMBER_BLADE) == 2, "two targets in one action: one credit worth 2 below level 25, got "
                + FormService.forms(player).xpOf(EMBER_BLADE));
        Zombie third = helper.spawn(EntityType.ZOMBIE, 3, 2, 1);
        third.hurt(third.damageSources().onFire(), 2);
        third.hurt(third.damageSources().wither(), 2);
        helper.assertTrue(FormService.forms(player).xpOf(EMBER_BLADE) == 2, "damage over time earns nothing");
        third.setInvulnerable(true);
        helper.runAfterDelay(1, () -> {
            third.hurt(player.damageSources().playerAttack(player), 2);
            helper.assertTrue(FormService.forms(player).xpOf(EMBER_BLADE) == 2, "a hit that deals no damage earns nothing");
            second.invulnerableTime = 0;
            second.hurt(player.damageSources().playerAttack(player), 2);
            helper.assertTrue(FormService.forms(player).xpOf(EMBER_BLADE) == 4, "a later action is a new credit");
            helper.runAfterDelay(1, () -> {
                TestSupport.inWorld(helper, false, () -> FormService.creditAction(player));
                helper.assertTrue(FormService.forms(player).xpOf(EMBER_BLADE) == 6, "form XP also counts outside the Mitofus world");
                helper.succeed();
            });
        });
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void flameSlashIsFireAndAppliesTheMatchupOnceAgainstTheTargetsForm(GameTestHelper helper) {
        AreaDamageEffect flame = (AreaDamageEffect) Definitions.get(helper.getLevel(), ModDatapackRegistries.SKILL, Mitofus.id("flame_slash"))
                .orElseThrow().effects().get(0);
        helper.assertTrue(flame.element().equals(Optional.of(Mitofus.id("fire"))), "Flame Slash is Fire");
        helper.assertTrue(flame.targetEffects().size() == 1 && flame.targetEffects().get(0).getEffect()
                .is(Mitofus.id("burning")), "it burns its targets instead of withering them");
        helper.assertTrue(flame.vfx().flatMap(com.orijua.mitofus.feature.vfx.Vfx::cast).equals(Optional.of(Mitofus.id("flame_slash"))), "it draws flames");
        ServerPlayer target = TestSupport.fakePlayer(helper);
        ClassService.chooseClass(target, 0, SWORD);
        // Swordsman forms of Earth and Water (the first forms Stonewarden and Tidebreaker now belong to final classes).
        ClassService.setClassLevel(target, 0, 400);
        FormService.grant(target, Mitofus.id("thunder_edge"));
        FormService.grant(target, Mitofus.id("blazing_vanguard"));
        FormService.grant(target, Mitofus.id("mountain_heart"));
        helper.assertTrue(Math.abs(flame.elementMultiplier(helper.getLevel(), target) - 1.0) < 1e-9, "no form: neutral");
        FormService.forceEquip(target, Mitofus.id("mountain_heart"));
        helper.assertTrue(Math.abs(flame.elementMultiplier(helper.getLevel(), target) - 1.15) < 1e-9, "fire beats earth");
        FormService.forceEquip(target, Mitofus.id("abyss_tide"));
        helper.assertTrue(Math.abs(flame.elementMultiplier(helper.getLevel(), target) - 0.90) < 1e-9, "fire is weak against water");
        Zombie mob = helper.spawn(EntityType.ZOMBIE, 1, 2, 1);
        helper.assertTrue(Math.abs(flame.elementMultiplier(helper.getLevel(), mob) - 1.0) < 1e-9, "mobs have no element yet: neutral");
        helper.succeed();
    }

    private static final com.orijua.mitofus.feature.effect.EffectSource CAST =
            new com.orijua.mitofus.feature.effect.EffectSource(com.orijua.mitofus.feature.effect.EffectSource.Kind.BOSS, Mitofus.id("test"),
                    net.minecraft.network.chat.Component.literal("test"));

    private static AreaDamageEffect flameSlash(GameTestHelper helper) {
        return (AreaDamageEffect) Definitions.get(helper.getLevel(), ModDatapackRegistries.SKILL, Mitofus.id("flame_slash")).orElseThrow().effects().get(0);
    }

    /** Casts the real Flame Slash from {@code caster} and returns the damage {@code target} received (as the game accepted it). */
    private static float castOn(GameTestHelper helper, net.minecraft.world.entity.LivingEntity caster, net.minecraft.world.entity.LivingEntity target) {
        float[] received = {0};
        java.util.function.Consumer<net.neoforged.neoforge.event.entity.living.LivingDamageEvent.Post> listener = event -> {
            if (event.getEntity() == target) {
                received[0] += event.getNewDamage();
            }
        };
        NeoForge.EVENT_BUS.addListener(listener);
        try {
            com.orijua.mitofus.feature.effect.EffectEngine.apply(flameSlash(helper),
                    com.orijua.mitofus.feature.effect.EffectContext.of(caster, CAST, com.orijua.mitofus.feature.progression.PlayerStats.DEFAULT));
        } finally {
            NeoForge.EVENT_BUS.unregister(listener);
        }
        return received[0];
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void theRealFlameSlashAppliesFireOnceAgainstEarthAndWater(GameTestHelper helper) {
        var server = helper.getLevel().getServer();
        var difficulty = helper.getLevel().getDifficulty();
        server.setDifficulty(net.minecraft.world.Difficulty.NORMAL, true); // no difficulty scaling of mob hits on players
        // Caster and targets stay inside the 3x3x3 template: only its chunks are force-loaded, and an entity in a neighbouring
        // chunk may not be visible to the area search yet when the server lags.
        Zombie caster = helper.spawn(EntityType.ZOMBIE, 1, 2, 0);
        caster.setNoAi(true);
        caster.setYRot(0.0f);
        caster.setYHeadRot(0.0f);
        caster.setXRot(0.0f);
        List<net.minecraft.world.entity.player.Player> targets = new java.util.ArrayList<>();
        try {
            float[] taken = new float[3];
            List<Optional<ResourceLocation>> worn = List.of(Optional.empty(), Optional.of(Mitofus.id("mountain_heart")), Optional.of(Mitofus.id("abyss_tide")));
            for (int i = 0; i < 3; i++) {
                // A plain survival player in the level (a fake player cannot be hurt, a mock server player has no client to sync to).
                var target = helper.makeMockPlayer(net.minecraft.world.level.GameType.SURVIVAL);
                targets.add(target);
                target.setData(ModAttachments.PLAYER_CLASSES, com.orijua.mitofus.feature.progression.PlayerClasses.DEFAULT
                        .withSlot(new com.orijua.mitofus.feature.progression.ClassSlot(0, SWORD, 400, 0,
                                com.orijua.mitofus.feature.progression.ClassGrade.APPRENTICE)));
                target.setData(ModAttachments.PLAYER_FORMS, com.orijua.mitofus.feature.form.PlayerForms.EMPTY
                        .withGranted(Mitofus.id("thunder_edge")).withGranted(Mitofus.id("blazing_vanguard"))
                        .withGranted(Mitofus.id("mountain_heart")).withEquipped(worn.get(i)));
                helper.assertTrue(FormService.defenseElement(target).isPresent() == worn.get(i).isPresent(), "form worn by target " + i);
                net.minecraft.world.phys.Vec3 front = helper.absoluteVec(new net.minecraft.world.phys.Vec3(1.5, 2, 2.0));
                target.moveTo(front.x, front.y, front.z, 0, 0);
                helper.getLevel().addFreshEntity(target);
                taken[i] = castOn(helper, caster, target);
                target.discard(); // out of the way of the next cast
            }
            helper.assertTrue(taken[0] > 0, "the neutral target is hurt: " + taken[0]);
            helper.assertTrue(Math.abs(taken[1] / taken[0] - 1.15) < 0.01, "fire beats earth once: " + taken[1] + " vs " + taken[0]);
            helper.assertTrue(Math.abs(taken[2] / taken[0] - 0.90) < 0.01, "fire is weak against water once: " + taken[2] + " vs " + taken[0]);
        } finally {
            targets.forEach(net.minecraft.world.entity.Entity::discard);
            server.setDifficulty(difficulty, true);
        }
        helper.succeed();
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void aRejectedFlameSlashHitNeitherBurnsNorPushesAndBurningGivesNoFormXp(GameTestHelper helper) {
        ServerPlayer player = TestSupport.arcaneDuelist(helper, true);
        FormService.forceEquip(player, EMBER_BLADE);
        Zombie hit = helper.spawn(EntityType.ZOMBIE, new net.minecraft.world.phys.Vec3(0.5, 1, 2.5));
        Zombie shielded = helper.spawn(EntityType.ZOMBIE, new net.minecraft.world.phys.Vec3(1.5, 1, 2.5));
        hit.setNoAi(true);
        shielded.setNoAi(true);
        shielded.setInvulnerable(true);
        hit.setDeltaMovement(net.minecraft.world.phys.Vec3.ZERO);
        shielded.setDeltaMovement(net.minecraft.world.phys.Vec3.ZERO);
        castOn(helper, player, hit);
        var burning = net.minecraft.core.registries.BuiltInRegistries.MOB_EFFECT.getHolder(Mitofus.id("burning")).orElseThrow();
        helper.assertTrue(hit.hasEffect(burning), "an accepted hit burns");
        helper.assertTrue(hit.getDeltaMovement().lengthSqr() > 0, "and pushes");
        helper.assertFalse(shielded.hasEffect(burning), "a rejected hit does not burn");
        helper.assertTrue(shielded.getDeltaMovement().lengthSqr() == 0, "nor push");
        int afterCast = FormService.forms(player).xpOf(EMBER_BLADE);
        helper.assertTrue(afterCast == 2, "the cast is one credit: " + afterCast);
        helper.runAfterDelay(45, () -> {
            helper.assertTrue(hit.getHealth() < hit.getMaxHealth(), "the burning ticked");
            helper.assertTrue(FormService.forms(player).xpOf(EMBER_BLADE) == afterCast, "burning ticks earn no form XP");
            helper.succeed();
        });
    }
}
