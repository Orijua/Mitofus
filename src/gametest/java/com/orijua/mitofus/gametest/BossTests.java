package com.orijua.mitofus.gametest;

import com.orijua.mitofus.Mitofus;
import com.orijua.mitofus.core.config.BossBalance;
import com.orijua.mitofus.core.registry.Definitions;
import com.orijua.mitofus.core.registry.ModDatapackRegistries;
import com.orijua.mitofus.feature.effect.AreaDamageEffect;
import com.orijua.mitofus.feature.form.ElementRules;
import com.orijua.mitofus.feature.form.FormService;
import com.orijua.mitofus.feature.progression.ClassService;
import com.orijua.mitofus.core.registry.ModDataComponents;
import com.orijua.mitofus.core.registry.ModEffects;
import com.orijua.mitofus.core.registry.ModEntities;
import com.orijua.mitofus.feature.equipment.EquipmentService;
import com.orijua.mitofus.feature.equipment.ItemRating;
import com.orijua.mitofus.feature.mob.BoneLord;
import com.orijua.mitofus.feature.mob.BossLook;
import com.orijua.mitofus.feature.mob.BossLooks;
import com.orijua.mitofus.core.registry.ModAttachments;
import com.orijua.mitofus.feature.effect.EffectContext;
import com.orijua.mitofus.feature.effect.EffectSource;
import com.orijua.mitofus.feature.form.MatchupCues;
import com.orijua.mitofus.feature.vfx.VfxEvents;
import com.orijua.mitofus.feature.vfx.VfxPayload;
import com.orijua.mitofus.feature.progression.PlayerStats;
import net.minecraft.network.chat.Component;
import com.orijua.mitofus.feature.mob.MobLevelService;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.animal.Pig;
import net.minecraft.world.entity.monster.Skeleton;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.List;
import java.util.Map;
import java.util.Optional;

@GameTestHolder(Mitofus.MODID)
@PrefixGameTestTemplate(false)
public final class BossTests {
    private static final BossBalance B = BossBalance.DEFAULT;

    private BossTests() {
    }

    /** Leaves it at {@code fraction} of its max health with one more (harmless) hit, so the phase rules run. */
    static void hitTo(GameTestHelper helper, BoneLord boss, double fraction) {
        boss.invulnerableTime = 0;
        boss.setHealth((float) (boss.getMaxHealth() * fraction));
        boss.hurt(helper.getLevel().damageSources().generic(), 0.0f);
    }

    static void cleanUp(BoneLord boss) {
        boss.summonedMinions().forEach(Skeleton::discard);
        boss.raisedGuards().forEach(Skeleton::discard);
        boss.discard();
    }

    /** Spawned the way a spawn egg does it, so the spawn events (and mob levels) run. */
    static BoneLord spawnBoss(GameTestHelper helper) {
        TestSupport.loadAround(helper, new BlockPos(1, 1, 1), 3); // it raises its skeletons 2 blocks away
        BoneLord boss = ModEntities.BONE_LORD.get().spawn(helper.getLevel(), helper.absolutePos(new BlockPos(1, 1, 1)), MobSpawnType.SPAWN_EGG);
        helper.assertTrue(boss != null, "the boss should spawn");
        return boss;
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void bossKeepsItsFixedStrength(GameTestHelper helper) {
        BoneLord boss = spawnBoss(helper);
        helper.assertFalse(MobLevelService.get(boss).isLeveled(), "a boss never gets a random mob level");
        // Control: a regular monster spawned the same way does get one, so the check above isn't passing by accident.
        Skeleton regular = EntityType.SKELETON.spawn(helper.getLevel(), helper.absolutePos(new BlockPos(1, 1, 1)), MobSpawnType.SPAWN_EGG);
        helper.assertTrue(regular != null && MobLevelService.get(regular).isLeveled(), "a regular skeleton spawned this way is leveled");
        regular.discard();
        helper.assertTrue(boss.getMaxHealth() == 200.0f, "200 max health, got " + boss.getMaxHealth());
        helper.assertTrue(boss.getMainHandItem().is(Items.DIAMOND_SWORD), "fights with a sword, not a bow");
        helper.assertTrue(boss.phase() == 1, "starts in phase one");
        helper.assertTrue(boss.element().equals(Optional.of(Mitofus.id("shadow"))), "its fixed type is Shadow");
        boss.discard();
        helper.succeed();
    }

    /** Phase two at 66 % (two skeletons, once), phase three at 33 % (guards, glowing); a hit just above changes nothing. */
    @GameTest(template = TestSupport.EMPTY)
    public static void phasesChangeAtTwoThirdsAndOneThirdOnceEach(GameTestHelper helper) {
        BoneLord boss = spawnBoss(helper);
        hitTo(helper, boss, B.phaseTwoHealth() + 0.01);
        helper.assertTrue(boss.phase() == 1, "above 66 % it stays in phase one");

        hitTo(helper, boss, B.phaseTwoHealth());
        helper.assertTrue(boss.phase() == 2, "at 66 % phase two starts");
        helper.assertTrue(boss.summonedMinions().size() == B.phaseTwoSummons(), "calls " + B.phaseTwoSummons() + ", found " + boss.summonedMinions().size());
        helper.assertTrue(boss.raisedGuards().isEmpty(), "no guards before phase three");
        helper.assertFalse(boss.hasGlowingTag(), "not glowing yet");
        hitTo(helper, boss, B.phaseThreeHealth() + 0.01);
        helper.assertTrue(boss.phase() == 2 && boss.summonedMinions().size() == B.phaseTwoSummons(), "still phase two, skeletons only once");

        hitTo(helper, boss, B.phaseThreeHealth());
        helper.assertTrue(boss.phase() == 3, "at 33 % phase three starts");
        helper.assertTrue(boss.raisedGuards().size() == B.guards(), "raises " + B.guards() + " guards, found " + boss.raisedGuards().size());
        helper.assertTrue(boss.raisedGuards().stream().allMatch(g -> g.getItemBySlot(net.minecraft.world.entity.EquipmentSlot.HEAD).is(Items.IRON_HELMET)),
                "the guards wear helmets");
        helper.assertTrue(boss.hasGlowingTag(), "glowing in phase three");
        cleanUp(boss);
        helper.succeed();
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void oneBigHitGoesThroughBothPhases(GameTestHelper helper) {
        BoneLord boss = spawnBoss(helper);
        boss.hurt(helper.getLevel().damageSources().generic(), boss.getMaxHealth() * 0.75f);
        helper.assertTrue(boss.phase() == 3, "from full health to 25 % in one hit: phase three, got " + boss.phase());
        helper.assertTrue(boss.summonedMinions().size() == B.phaseTwoSummons(), "it still called the phase two skeletons");
        helper.assertTrue(boss.raisedGuards().size() == B.guards(), "and raised its guards");
        cleanUp(boss);
        helper.succeed();
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void onlyHitsFromPhaseTwoCauseBleeding(GameTestHelper helper) {
        BoneLord boss = spawnBoss(helper);
        Pig calm = EntityType.PIG.create(helper.getLevel());
        boss.doHurtTarget(calm);
        helper.assertFalse(calm.hasEffect(ModEffects.BLEEDING), "phase one hits don't bleed");

        hitTo(helper, boss, B.phaseTwoHealth());
        Pig hit = EntityType.PIG.create(helper.getLevel());
        boss.doHurtTarget(hit);
        helper.assertTrue(hit.hasEffect(ModEffects.BLEEDING), "phase two hits bleed");
        cleanUp(boss);
        helper.succeed();
    }

    /** Raising the dead: while a guard lives the boss takes 40 % of the damage; when both fall, new ones rise after the delay. */
    @GameTest(template = TestSupport.EMPTY, timeoutTicks = 460)
    public static void guardsCutTheDamageUntilTheyFallAndRiseAgain(GameTestHelper helper) {
        BoneLord boss = spawnBoss(helper);
        hitTo(helper, boss, 0.25);
        float before = boss.getHealth();
        boss.invulnerableTime = 0;
        boss.hurt(helper.getLevel().damageSources().generic(), 10.0f);
        TestSupport.assertClose(helper, 10.0 * B.guardedDamageTaken(), before - boss.getHealth(), "damage taken while guarded");

        boss.raisedGuards().get(0).discard();
        before = boss.getHealth();
        boss.invulnerableTime = 0;
        boss.hurt(helper.getLevel().damageSources().generic(), 10.0f);
        TestSupport.assertClose(helper, 10.0 * B.guardedDamageTaken(), before - boss.getHealth(), "one guard is enough");

        boss.raisedGuards().forEach(Skeleton::discard);
        before = boss.getHealth();
        boss.invulnerableTime = 0;
        boss.hurt(helper.getLevel().damageSources().generic(), 10.0f);
        TestSupport.assertClose(helper, 10.0, before - boss.getHealth(), "full damage once the guards fell");

        int delay = B.guardRaiseSeconds() * 20;
        // It has walked by then, and the chunks asked for when it spawned expire before the new guards rise.
        helper.runAtTickTime(delay - 100, () -> TestSupport.loadAround(helper, helper.relativePos(boss.blockPosition()), 3));
        helper.runAtTickTime(delay - 40, () -> helper.assertTrue(boss.raisedGuards().isEmpty(), "no new guards before the delay"));
        helper.runAtTickTime(delay + 40, () -> {
            helper.assertTrue(boss.raisedGuards().size() == B.guards(), "new guards rose after the delay: " + boss.raisedGuards().size());
            cleanUp(boss);
            helper.succeed();
        });
    }

    /** Its wave reaches players within the radius, harder in phase three, and Shadow beats a Light form. */
    @GameTest(template = TestSupport.EMPTY)
    public static void theShadowWaveHurtsPlayersAroundItWithItsElement(GameTestHelper helper) {
        BoneLord boss = spawnBoss(helper);
        ServerPlayer plain = TestSupport.fakePlayer(helper);
        ServerPlayer light = TestSupport.fakePlayer(helper);
        TestSupport.firstForm(light, "dawnblade"); // the Paladin's Light form
        helper.assertTrue(FormService.defenseElement(light).equals(Optional.of(Mitofus.id("light"))), "the second player wears a Light form");
        ServerPlayer far = TestSupport.fakePlayer(helper);
        far.moveTo(boss.getX() + B.waveRadius() + 2, boss.getY(), boss.getZ());
        plain.moveTo(boss.getX() + 1, boss.getY(), boss.getZ());
        light.moveTo(boss.getX() - 1, boss.getY(), boss.getZ());

        hitTo(helper, boss, B.phaseTwoHealth());
        Map<Player, Float> phaseTwo = boss.waveAmong(List.of(plain, light, far));
        helper.assertFalse(phaseTwo.containsKey(far), "a player beyond the radius is not caught");
        TestSupport.assertClose(helper, B.phaseTwoWaveDamage(), phaseTwo.get(plain), "phase two wave on a player without form");
        TestSupport.assertClose(helper, B.phaseTwoWaveDamage() * 1.15, phaseTwo.get(light), "Shadow beats Light");

        hitTo(helper, boss, B.phaseThreeHealth());
        TestSupport.assertClose(helper, B.phaseThreeWaveDamage(), boss.waveAmong(List.of(plain)).get(plain), "phase three wave");
        cleanUp(boss);
        helper.succeed();
    }

    /** Runs {@code ticks} ticks of the boss's ground zone among {@code players}; returns the hits of each tick, by tick. */
    private static Map<Integer, Map<Player, Float>> zoneTicks(BoneLord boss, List<? extends Player> players, int from, int ticks) {
        Map<Integer, Map<Player, Float>> hits = new java.util.TreeMap<>();
        for (int age = from; age < from + ticks; age++) {
            players.forEach(player -> player.invulnerableTime = 0);
            Map<Player, Float> hit = boss.tickShadowZone(players);
            if (!hit.isEmpty()) {
                hits.put(age + 1, hit);
            }
        }
        return hits;
    }

    /** No zone from the phase two wave; the phase three wave leaves one fixed zone, a later wave none on top; wave and guards unchanged. */
    @GameTest(template = TestSupport.EMPTY)
    public static void onlyThePhaseThreeWaveLeavesOneFixedShadowZone(GameTestHelper helper) {
        BoneLord boss = spawnBoss(helper);
        ServerPlayer plain = TestSupport.fakePlayer(helper);
        plain.moveTo(boss.getX() + 1, boss.getY(), boss.getZ());
        boss.waveAmong(List.of(plain));
        helper.assertTrue(boss.shadowZoneCentre().isEmpty(), "no zone in phase one");
        hitTo(helper, boss, B.phaseTwoHealth());
        boss.waveAmong(List.of(plain));
        helper.assertTrue(boss.shadowZoneCentre().isEmpty(), "no zone from the phase two wave");

        hitTo(helper, boss, B.phaseThreeHealth());
        helper.assertTrue(boss.raisedGuards().size() == B.guards(), "the guards still rise in phase three");
        net.minecraft.world.phys.Vec3 at = boss.position();
        TestSupport.assertClose(helper, B.phaseThreeWaveDamage(), boss.waveAmong(List.of(plain)).get(plain), "the phase three wave is unchanged");
        helper.assertTrue(boss.shadowZoneCentre().equals(Optional.of(at)), "the zone lies at the boss's feet");
        boss.moveTo(at.x + 4, at.y, at.z);
        zoneTicks(boss, List.of(), 0, 30);
        boss.waveAmong(List.of(plain)); // a datapack with a shorter wave interval: the zone is still alive
        helper.assertTrue(boss.shadowZoneCentre().equals(Optional.of(at)), "it stays where it was placed and is not replaced or stacked");
        zoneTicks(boss, List.of(), 30, 70);
        helper.assertTrue(boss.shadowZoneCentre().isEmpty(), "and it was not extended: gone after 5 s in all");
        boss.waveAmong(List.of(plain));
        helper.assertTrue(boss.shadowZoneCentre().equals(Optional.of(boss.position())), "the next wave after it ends leaves a new one");
        cleanUp(boss);
        helper.succeed();
    }

    /**
     * The warning hurts no one; each pulse hurts the players standing in the ring at that moment (Shadow against their form),
     * not those outside it or on another floor. Stepping in or out counts from the next pulse. The cues follow its radius.
     */
    @GameTest(template = TestSupport.EMPTY)
    public static void theShadowZoneWarnsThenPulsesOnThoseInsideIt(GameTestHelper helper) {
        BoneLord boss = spawnBoss(helper);
        hitTo(helper, boss, B.phaseThreeHealth());
        boss.raisedGuards().forEach(Skeleton::discard);
        // A tuned radius, to check the damage and the marker both follow the data.
        BossBalance.ShadowZone tuned = new BossBalance.ShadowZone(3.5, 1.0, 4.0, 1.0, 2.0);
        BossBalance.withOverride(B.withShadowZone(Optional.of(tuned)), () -> {
            ServerPlayer centre = TestSupport.fakePlayer(helper);
            ServerPlayer edge = TestSupport.fakePlayer(helper);
            ServerPlayer outside = TestSupport.fakePlayer(helper);
            ServerPlayer above = TestSupport.fakePlayer(helper);
            ServerPlayer light = TestSupport.fakePlayer(helper);
            TestSupport.firstForm(light, "dawnblade");
            List<ServerPlayer> players = List.of(centre, edge, outside, above, light);
            List<VfxPayload> cues = new java.util.ArrayList<>();
            VfxEvents.recording(cues::add, () -> boss.waveAmong(List.of()));
            net.minecraft.world.phys.Vec3 at = boss.shadowZoneCentre().orElseThrow();
            centre.moveTo(at.x, at.y, at.z);
            edge.moveTo(at.x + tuned.radius() - 0.05, at.y, at.z);
            outside.moveTo(at.x + tuned.radius() + 0.1, at.y, at.z);
            above.moveTo(at.x, at.y + 3, at.z);
            light.moveTo(at.x, at.y, at.z - 1);

            java.util.concurrent.atomic.AtomicReference<Map<Integer, Map<Player, Float>>> hits = new java.util.concurrent.atomic.AtomicReference<>();
            VfxEvents.recording(cues::add, () -> hits.set(zoneTicks(boss, players, 0, 50)));
            helper.assertTrue(hits.get().keySet().equals(java.util.Set.of(40)), "no damage during the warning, first pulse 1 s into the active time: " + hits.get().keySet());
            Map<Player, Float> first = hits.get().get(40);
            TestSupport.assertClose(helper, tuned.damagePerPulse(), first.get(centre), "a player in the middle takes one pulse");
            TestSupport.assertClose(helper, tuned.damagePerPulse(), first.get(edge), "a player just inside the edge too");
            TestSupport.assertClose(helper, tuned.damagePerPulse() * 1.15, first.get(light), "Shadow beats a Light form");
            helper.assertFalse(first.containsKey(outside), "a player just outside the ring is not hurt");
            helper.assertFalse(first.containsKey(above), "nor one on a floor above");

            // Out and in between pulses: it counts at the next pulse, not at once.
            centre.moveTo(at.x + tuned.radius() + 1, at.y, at.z);
            outside.moveTo(at.x + 1, at.y, at.z);
            VfxEvents.recording(cues::add, () -> hits.set(zoneTicks(boss, players, 50, 60)));
            helper.assertTrue(hits.get().keySet().equals(java.util.Set.of(60, 80, 100)), "pulses at 3, 4 and 5 s: " + hits.get().keySet());
            helper.assertFalse(hits.get().get(60).containsKey(centre), "who stepped out is no longer hurt");
            helper.assertTrue(hits.get().get(60).containsKey(outside), "who stepped in is hurt on the next pulse");
            helper.assertTrue(boss.shadowZoneCentre().isEmpty(), "gone after its last pulse");
            VfxEvents.recording(cues::add, () -> helper.assertTrue(zoneTicks(boss, players, 110, 40).isEmpty(), "no damage after it ends"));

            int warnings = 0;
            int actives = 0;
            int pulses = 0;
            int opens = 0;
            for (VfxPayload cue : cues) {
                if (!cue.cue().getPath().startsWith("shadow_zone")) {
                    continue; // the wave's own cue and the matchup marks
                }
                TestSupport.assertClose(helper, tuned.radius(), cue.reach(), "every zone cue is sized by the zone radius");
                TestSupport.assertClose(helper, at.y, cue.y(), "and drawn on its floor");
                if (cue.cue().equals(BoneLord.ZONE_WARNING_CUE)) {
                    warnings++;
                } else if (cue.cue().equals(BoneLord.ZONE_ACTIVE_CUE)) {
                    actives++;
                } else if (cue.cue().equals(BoneLord.ZONE_PULSE_CUE)) {
                    pulses++;
                } else if (cue.cue().equals(BoneLord.ZONE_OPEN_CUE)) {
                    opens++;
                } else {
                    helper.fail("unexpected cue " + cue.cue());
                }
            }
            helper.assertTrue(warnings == 2, "the warning outline at 0 and 0.5 s, got " + warnings);
            helper.assertTrue(actives == 8, "the active ring every half second from 1 s until its end, got " + actives);
            helper.assertTrue(pulses == 4, "one pulse cue per pulse, got " + pulses);
            helper.assertTrue(opens == 1, "it opens once, got " + opens);
        });
        cleanUp(boss);
        helper.succeed();
    }

    /** A zone ends with the boss's death or removal, is never saved, and ends when the boss calms back to phase one. */
    @GameTest(template = TestSupport.EMPTY, timeoutTicks = 100)
    public static void theShadowZoneEndsWithTheFightAndIsNeverSaved(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BoneLord saved = spawnBoss(helper);
        hitTo(helper, saved, B.phaseThreeHealth());
        saved.waveAmong(List.of());
        helper.assertTrue(saved.shadowZoneCentre().isPresent(), "a zone");
        BoneLord reloaded = ModEntities.BONE_LORD.get().create(level);
        reloaded.load(saved.saveWithoutId(new CompoundTag()));
        helper.assertTrue(reloaded.phase() == 3 && reloaded.shadowZoneCentre().isEmpty(), "a reloaded boss keeps its phase but no zone");
        saved.discard();
        helper.assertTrue(saved.shadowZoneCentre().isEmpty(), "a removed (sunk or unloaded) boss leaves none");
        cleanUp(saved);

        BoneLord killed = spawnBoss(helper);
        hitTo(helper, killed, B.phaseThreeHealth());
        killed.waveAmong(List.of());
        killed.kill();
        ServerPlayer centre = TestSupport.fakePlayer(helper);
        List<VfxPayload> cues = new java.util.ArrayList<>();
        VfxEvents.recording(cues::add, () -> helper.assertTrue(zoneTicks(killed, List.of(centre), 0, 120).isEmpty(), "no damage after its death"));
        helper.assertTrue(killed.shadowZoneCentre().isEmpty() && cues.isEmpty(), "and no zone or marker after its death");
        cleanUp(killed);

        BoneLord calm = spawnBoss(helper);
        hitTo(helper, calm, B.phaseThreeHealth());
        calm.raisedGuards().forEach(Skeleton::discard);
        calm.waveAmong(List.of());
        calm.setHealth(calm.getMaxHealth() - 1);
        try {
            java.lang.reflect.Field quiet = BoneLord.class.getDeclaredField("ticksSinceHurt");
            quiet.setAccessible(true);
            quiet.setInt(calm, B.outOfCombatTicks()); // left alone long enough: the next heal makes it whole
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
        helper.runAfterDelay(25, () -> {
            helper.assertTrue(calm.phase() == 1, "calmed back to phase one, got " + calm.phase());
            helper.assertTrue(calm.shadowZoneCentre().isEmpty(), "and its zone ended with the reset (it would last 5 s)");
            cleanUp(calm);
            helper.succeed();
        });
    }

    /** Skills read the boss's fixed type: Light gets its advantage; another element in the data changes the matchup. */
    @GameTest(template = TestSupport.EMPTY)
    public static void skillsHitTheBossByItsFixedType(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BoneLord boss = spawnBoss(helper);
        ResourceLocation lightId = Mitofus.id("light");
        double lightVsBoss = ElementRules.multiplier(Optional.of(lightId), Definitions.get(level, ModDatapackRegistries.ELEMENT_TYPE, lightId),
                boss.element(), boss.element().flatMap(id -> Definitions.get(level, ModDatapackRegistries.ELEMENT_TYPE, id)));
        TestSupport.assertClose(helper, 1.15, lightVsBoss, "Light against the Shadow boss");
        AreaDamageEffect flame = (AreaDamageEffect) Definitions.get(level, ModDatapackRegistries.SKILL, Mitofus.id("flame_slash"))
                .orElseThrow().effects().get(0);
        TestSupport.assertClose(helper, 1.0, flame.elementMultiplier(level, boss), "Fire against Shadow is neutral");
        BossBalance water = new BossBalance(Mitofus.id("water"), B.phaseTwoHealth(), B.phaseThreeHealth(), B.phaseTwoSummons(),
                B.waveRadius(), B.phaseTwoWaveDamage(), B.phaseTwoWaveSeconds(), B.phaseThreeWaveDamage(), B.phaseThreeWaveSeconds(),
                B.phaseThreeSpeedBonus(), B.guards(), B.guardedDamageTaken(), B.guardRaiseSeconds(), B.regenPercent(), B.outOfCombatSeconds(), B.rising());
        BossBalance.withOverride(water, () ->
                TestSupport.assertClose(helper, 0.90, flame.elementMultiplier(level, boss), "the skill hook reads the boss's type from the data"));
        boss.discard();
        helper.succeed();
    }

    @GameTest(template = TestSupport.EMPTY, timeoutTicks = 320)
    public static void bossHealsWhenLeftAlone(GameTestHelper helper) {
        BoneLord boss = spawnBoss(helper);
        boss.setHealth(100.0f);
        helper.runAtTickTime(B.outOfCombatTicks() - 20, () ->
                helper.assertTrue(boss.getHealth() == 100.0f, "no healing before the out-of-combat delay, got " + boss.getHealth()));
        helper.runAtTickTime(B.outOfCombatTicks() + 60, () -> {
            helper.assertTrue(boss.getHealth() > 100.0f, "heals once left alone, got " + boss.getHealth());
            boss.discard();
            helper.succeed();
        });
    }

    @GameTest(template = TestSupport.EMPTY, timeoutTicks = 320)
    public static void bossCalmsDownToPhaseOneOnceFullyHealed(GameTestHelper helper) {
        BoneLord boss = spawnBoss(helper);
        hitTo(helper, boss, B.phaseThreeHealth());
        helper.assertTrue(boss.phase() == 3, "phase three");
        boss.summonedMinions().forEach(Skeleton::discard);
        boss.raisedGuards().forEach(Skeleton::discard);
        boss.setHealth(boss.getMaxHealth() - 1);
        helper.runAtTickTime(B.outOfCombatTicks() + 60, () -> {
            helper.assertTrue(boss.phase() == 1, "back to phase one once fully healed, got " + boss.phase());
            helper.assertFalse(boss.hasGlowingTag(), "and no longer glowing");
            helper.assertTrue(boss.raisedGuards().isEmpty(), "and no guards rise in phase one");
            cleanUp(boss);
            helper.succeed();
        });
    }

    /** The phase and the guards survive a reload; a boss saved before the three phases continues in phase two. */
    @GameTest(template = TestSupport.EMPTY)
    public static void phaseAndGuardsAreSavedAndOldSavesStillLoad(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BoneLord boss = spawnBoss(helper);
        hitTo(helper, boss, B.phaseThreeHealth());
        CompoundTag saved = boss.saveWithoutId(new CompoundTag());
        BoneLord reloaded = ModEntities.BONE_LORD.get().create(level);
        reloaded.load(saved);
        helper.assertTrue(reloaded.phase() == 3, "phase three is kept");
        helper.assertTrue(reloaded.raisedGuards().size() == B.guards(), "its guards are remembered");

        CompoundTag old = boss.saveWithoutId(new CompoundTag());
        old.remove("Phase");
        old.remove("Guards");
        old.putBoolean("PhaseTwo", true);
        BoneLord legacy = ModEntities.BONE_LORD.get().create(level);
        legacy.load(old);
        helper.assertTrue(legacy.phase() == 2, "an enraged boss of an old save continues in phase two, got " + legacy.phase());
        cleanUp(boss);
        helper.succeed();
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void bossAlwaysDropsAnEpicOrBetterPiece(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BoneLord boss = spawnBoss(helper);
        LootTable table = level.getServer().reloadableRegistries().getLootTable(boss.getLootTable());
        LootParams params = new LootParams.Builder(level)
                .withParameter(LootContextParams.THIS_ENTITY, boss)
                .withParameter(LootContextParams.ORIGIN, boss.position())
                .withParameter(LootContextParams.DAMAGE_SOURCE, level.damageSources().generic())
                .create(LootContextParamSets.ENTITY);
        for (int i = 0; i < 20; i++) {
            int rewards = 0;
            for (ItemStack stack : table.getRandomItems(params, i)) {
                if (EquipmentService.isEquipment(stack)) {
                    rewards++;
                    ItemRating rating = stack.get(ModDataComponents.ITEM_RATING);
                    helper.assertTrue(rating != null && rating.ordinal() >= ItemRating.EPIC.ordinal(), "expected Epic or better, got " + rating);
                }
            }
            helper.assertTrue(rewards == 1, "exactly one rated piece per kill, got " + rewards);
        }
        boss.discard();
        helper.succeed();
    }

    /** A field stone (the structure's marker) in the middle of the test, as the Field of the Fallen places it. */
    private static net.minecraft.world.entity.Marker fieldStone(GameTestHelper helper) {
        net.minecraft.world.entity.Marker stone = EntityType.MARKER.create(helper.getLevel());
        net.minecraft.world.phys.Vec3 middle = helper.absoluteVec(new net.minecraft.world.phys.Vec3(1.5, 1, 1.5));
        stone.moveTo(middle.x, middle.y, middle.z);
        stone.addTag(com.orijua.mitofus.feature.world.FallenField.STONE_TAG);
        helper.getLevel().addFreshEntity(stone);
        return stone;
    }

    private static List<BoneLord> bossesNear(GameTestHelper helper) {
        return helper.getLevel().getEntitiesOfClass(BoneLord.class, new net.minecraft.world.phys.AABB(helper.absolutePos(BlockPos.ZERO)).inflate(16));
    }

    /** With no warning, so a rising takes two checks: the tremble, then the boss. */
    private static final BossBalance NO_WARNING = withRising(new BossBalance.Rising(8.0, 0, 1200, 30, 50, 2));

    private static BossBalance withRising(BossBalance.Rising rising) {
        return new BossBalance(B.element(), B.phaseTwoHealth(), B.phaseThreeHealth(), B.phaseTwoSummons(),
                B.waveRadius(), B.phaseTwoWaveDamage(), B.phaseTwoWaveSeconds(), B.phaseThreeWaveDamage(), B.phaseThreeWaveSeconds(),
                B.phaseThreeSpeedBonus(), B.guards(), B.guardedDamageTaken(), B.guardRaiseSeconds(), B.regenPercent(), B.outOfCombatSeconds(),
                rising);
    }

    /** At night, near the stone, it rises once with a level of at least 50; by day or with no player near, nothing happens. */
    @GameTest(template = TestSupport.EMPTY)
    public static void theLordRisesFromTheFieldStoneOnlyAtNight(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerPlayer player = TestSupport.fakePlayer(helper);
        net.minecraft.world.entity.Marker stone = fieldStone(helper);
        BossBalance.withOverride(NO_WARNING, () -> {
            com.orijua.mitofus.feature.mob.FallenFieldRising.tick(level, List.of(), true);
            com.orijua.mitofus.feature.mob.FallenFieldRising.tick(level, List.of(), true);
            helper.assertTrue(bossesNear(helper).isEmpty(), "no player near: nothing rises");
            com.orijua.mitofus.feature.mob.FallenFieldRising.tick(level, List.of(player), false);
            com.orijua.mitofus.feature.mob.FallenFieldRising.tick(level, List.of(player), false);
            helper.assertTrue(bossesNear(helper).isEmpty(), "by day nothing rises");
            com.orijua.mitofus.feature.mob.FallenFieldRising.tick(level, List.of(player), true);
            helper.assertTrue(bossesNear(helper).isEmpty(), "the first night check only makes the ground tremble");
            com.orijua.mitofus.feature.mob.FallenFieldRising.tick(level, List.of(player), true);
            List<BoneLord> risen = bossesNear(helper);
            helper.assertTrue(risen.size() == 1, "then it rises, once: " + risen.size());
            BoneLord boss = risen.getFirst();
            helper.assertTrue(com.orijua.mitofus.feature.mob.FallenFieldRising.bossOf(level, stone).isPresent(), "the stone knows its boss");
            helper.assertTrue(MobLevelService.get(boss).level() == 50, "never below level 50: " + MobLevelService.get(boss));
            helper.assertTrue(boss.getMainHandItem().is(Items.DIAMOND_SWORD), "with its sword");
            com.orijua.mitofus.feature.mob.FallenFieldRising.tick(level, List.of(player), true);
            com.orijua.mitofus.feature.mob.FallenFieldRising.tick(level, List.of(player), true);
            helper.assertTrue(bossesNear(helper).size() == 1, "one at a time");
            cleanUp(boss);
        });
        stone.discard();
        helper.succeed();
    }

    /** After its defeat the stone rests (a day by default); with no rest it can rise again the next night. */
    @GameTest(template = TestSupport.EMPTY)
    public static void theFieldStoneRestsAfterTheLordFalls(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerPlayer player = TestSupport.fakePlayer(helper);
        net.minecraft.world.entity.Marker stone = fieldStone(helper);
        BossBalance.withOverride(NO_WARNING, () -> {
            com.orijua.mitofus.feature.mob.FallenFieldRising.tick(level, List.of(player), true);
            com.orijua.mitofus.feature.mob.FallenFieldRising.tick(level, List.of(player), true);
            BoneLord boss = bossesNear(helper).getFirst();
            com.orijua.mitofus.feature.mob.FallenFieldRising.defeated(level, boss);
            cleanUp(boss);
            com.orijua.mitofus.feature.mob.FallenFieldRising.tick(level, List.of(player), true);
            com.orijua.mitofus.feature.mob.FallenFieldRising.tick(level, List.of(player), true);
            helper.assertTrue(bossesNear(helper).isEmpty(), "the stone rests after a defeat");
        });
        BossBalance.withOverride(withRising(new BossBalance.Rising(8.0, 0, 0, 30, 50, 2)), () -> {
            stone.getPersistentData().putLong("mitofus_rest_until", level.getGameTime());
            com.orijua.mitofus.feature.mob.FallenFieldRising.tick(level, List.of(player), true);
            com.orijua.mitofus.feature.mob.FallenFieldRising.tick(level, List.of(player), true);
            List<BoneLord> again = bossesNear(helper);
            helper.assertTrue(again.size() == 1, "once rested it rises again: " + again.size());
            cleanUp(again.getFirst());
        });
        stone.discard();
        helper.succeed();
    }

    /** A risen lord left alone, healed and unhurt sinks back; a summoned one never does. */
    @GameTest(template = TestSupport.EMPTY)
    public static void aRisenLordLeftAloneSinksBack(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerPlayer player = TestSupport.fakePlayer(helper);
        net.minecraft.world.entity.Marker stone = fieldStone(helper);
        BossBalance.withOverride(NO_WARNING, () -> {
            com.orijua.mitofus.feature.mob.FallenFieldRising.tick(level, List.of(player), true);
            com.orijua.mitofus.feature.mob.FallenFieldRising.tick(level, List.of(player), true);
            BoneLord boss = bossesNear(helper).getFirst();
            helper.assertFalse(com.orijua.mitofus.feature.mob.FallenFieldRising.sinkIfLeft(boss, 20), "not before the sink time");
            helper.assertTrue(com.orijua.mitofus.feature.mob.FallenFieldRising.sinkIfLeft(boss, 30 * 20), "it sinks back after it");
            helper.assertTrue(boss.isRemoved(), "and is gone");
            helper.assertTrue(com.orijua.mitofus.feature.mob.FallenFieldRising.bossOf(level, stone).isEmpty(), "the stone is free again");
        });
        BoneLord summoned = spawnBoss(helper);
        helper.assertFalse(com.orijua.mitofus.feature.mob.FallenFieldRising.sinkIfLeft(summoned, 30 * 20), "a summoned lord stays");
        cleanUp(summoned);
        stone.discard();
        helper.succeed();
    }

    /** Its element and phase reach the players who see it (its aura), and follow the phase. */
    @GameTest(template = TestSupport.EMPTY)
    public static void theBossShowsItsElementAndPhase(GameTestHelper helper) {
        BoneLord boss = spawnBoss(helper);
        BossLooks.refresh(boss);
        helper.assertTrue(boss.getData(ModAttachments.BOSS_LOOK).equals(new BossLook(Optional.of(Mitofus.id("shadow")), 1)),
                "Shadow, phase one: " + boss.getData(ModAttachments.BOSS_LOOK));
        hitTo(helper, boss, B.phaseTwoHealth());
        BossLooks.refresh(boss);
        helper.assertTrue(boss.getData(ModAttachments.BOSS_LOOK).phase() == 2, "the look follows phase two");
        hitTo(helper, boss, B.phaseThreeHealth());
        BossLooks.refresh(boss);
        helper.assertTrue(boss.getData(ModAttachments.BOSS_LOOK).phase() == 3, "and phase three");
        ResourceLocation shadow = Mitofus.id("shadow");
        var vfx = Definitions.get(helper.getLevel(), ModDatapackRegistries.ELEMENT_TYPE, shadow).orElseThrow().vfx();
        helper.assertTrue(vfx.bossAuraCue(1).equals(Optional.of(Mitofus.id("aura/shadow_2")))
                && vfx.bossAuraCue(3).equals(Optional.of(Mitofus.id("aura/shadow_4"))), "the Shadow boss aura grows with the phase");
        cleanUp(boss);
        helper.succeed();
    }

    private static final EffectSource SKILL = new EffectSource(EffectSource.Kind.BOSS, Mitofus.id("test"), Component.literal("test"));

    /** The matchup cues a skill of {@code element} sends when it hits the boss. */
    private static List<ResourceLocation> matchupCues(GameTestHelper helper, BoneLord boss, String element) {
        ServerPlayer player = TestSupport.fakePlayer(helper);
        AreaDamageEffect effect = new AreaDamageEffect(6, 360, 1.0, 0, 0, List.of(), 0.0, Optional.of(Mitofus.id(element)),
                Optional.empty(), false, false, false, Optional.empty());
        boss.invulnerableTime = 0;
        List<ResourceLocation> cues = new java.util.ArrayList<>();
        VfxEvents.recording(payload -> cues.add(payload.cue()),
                () -> effect.apply(EffectContext.of(player, SKILL, PlayerStats.DEFAULT)));
        return cues.stream().filter(cue -> cue.getPath().startsWith("matchup/")).toList();
    }

    /** A strong elemental hit shows its element's strong cue, a weak one the weak cue, a neutral one nothing extra. */
    @GameTest(template = TestSupport.EMPTY)
    public static void elementalHitsShowTheirMatchup(GameTestHelper helper) {
        BoneLord boss = spawnBoss(helper);
        helper.assertTrue(matchupCues(helper, boss, "light").equals(List.of(Mitofus.id("matchup/strong_light"))), "Light beats the Shadow boss");
        helper.assertTrue(matchupCues(helper, boss, "fire").isEmpty(), "Fire against Shadow is neutral: nothing extra");
        BossBalance water = new BossBalance(Mitofus.id("water"), B.phaseTwoHealth(), B.phaseThreeHealth(), B.phaseTwoSummons(),
                B.waveRadius(), B.phaseTwoWaveDamage(), B.phaseTwoWaveSeconds(), B.phaseThreeWaveDamage(), B.phaseThreeWaveSeconds(),
                B.phaseThreeSpeedBonus(), B.guards(), B.guardedDamageTaken(), B.guardRaiseSeconds(), B.regenPercent(), B.outOfCombatSeconds(), B.rising());
        BossBalance.withOverride(water, () -> helper.assertTrue(matchupCues(helper, boss, "fire").equals(List.of(MatchupCues.WEAK)),
                "Fire against a Water boss is weak"));
        helper.assertTrue(MatchupCues.cue(helper.getLevel(), Optional.empty(), 1.15).isEmpty(), "no element, no matchup cue");
        cleanUp(boss);
        helper.succeed();
    }
}
