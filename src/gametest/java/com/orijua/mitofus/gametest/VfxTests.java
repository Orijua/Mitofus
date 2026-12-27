/*
 * SPDX-License-Identifier: MPL-2.0
 * Copyright (c) 2026 Orijua
 *
 * This Source Code Form is subject to the terms of the
 * Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file,
 * You can obtain one at https://mozilla.org/MPL/2.0/.
 */

package com.orijua.mitofus.gametest;

import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import com.orijua.mitofus.Mitofus;
import com.orijua.mitofus.core.registry.Definitions;
import com.orijua.mitofus.core.registry.ModDatapackRegistries;
import com.orijua.mitofus.core.registry.ModItems;
import com.orijua.mitofus.feature.effect.AreaBuffEffect;
import com.orijua.mitofus.feature.effect.AreaDamageEffect;
import com.orijua.mitofus.feature.effect.ArrowShotEffect;
import com.orijua.mitofus.feature.effect.Effect;
import com.orijua.mitofus.feature.effect.EffectContext;
import com.orijua.mitofus.feature.effect.EffectSource;
import com.orijua.mitofus.feature.effect.MirrorArrow;
import com.orijua.mitofus.feature.effect.ProjectileEffect;
import com.orijua.mitofus.feature.effect.SelfBuffEffect;
import com.orijua.mitofus.feature.progression.PlayerStats;
import com.orijua.mitofus.feature.vfx.GroundParticleOptions;
import com.orijua.mitofus.feature.vfx.HitWeight;
import com.orijua.mitofus.feature.vfx.Vfx;
import com.orijua.mitofus.feature.vfx.VfxCue;
import com.orijua.mitofus.feature.vfx.VfxEvents;
import com.orijua.mitofus.feature.vfx.VfxPayload;
import com.orijua.mitofus.feature.vfx.VfxRules;
import io.netty.buffer.Unpooled;
import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundLevelParticlesPacket;
import net.minecraft.network.protocol.game.ClientboundSoundPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Visual cues, step 1 of the visual effects standard: the three effect types send one cue event per cast (and one per
 * confirmed hit when a hit cue is named) instead of drawing server particles and sounds, with the same look by default.
 */
@GameTestHolder(Mitofus.MODID)
@PrefixGameTestTemplate(false)
public final class VfxTests {
    private static final EffectSource SOURCE = new EffectSource(EffectSource.Kind.BOSS, Mitofus.id("test"), Component.literal("test"));
    private static final ResourceLocation CAST = Mitofus.id("test_cast");
    private static final ResourceLocation HIT = Mitofus.id("test_hit");
    /** The impact frame cue each big skill's hits play, in its element. */
    private static final java.util.Map<String, String> BIG_IMPACTS = java.util.Map.of("great_quake", "earth_big_impact",
            "great_wave", "water_big_impact", "firestorm_burst", "fire_big_impact", "inferno_burst", "fire_big_impact",
            "sunburst", "light_big_impact", "eclipse", "shadow_big_impact", "skysplit_strike", "lightning_big_impact",
            "bisection", "big_impact");

    private VfxTests() {
    }

    static VfxCue cue(String path) {
        InputStream stream = VfxTests.class.getResourceAsStream("/assets/mitofus/vfx/" + path + ".json");
        if (stream == null) {
            throw new IllegalStateException("missing cue file " + path);
        }
        try (InputStreamReader reader = new InputStreamReader(stream, StandardCharsets.UTF_8)) {
            return VfxCue.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseReader(reader)).getOrThrow(IllegalStateException::new);
        } catch (java.io.IOException e) {
            throw new IllegalStateException(e);
        }
    }

    private static List<VfxPayload> record(Runnable body) {
        List<VfxPayload> sent = new ArrayList<>();
        VfxEvents.recording(sent::add, body);
        return sent;
    }

    private static Effect decode(String json) {
        return Effect.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString(json)).getOrThrow(IllegalStateException::new);
    }

    private static Zombie still(GameTestHelper helper, double x, double z) {
        Zombie zombie = helper.spawnWithNoFreeWill(EntityType.ZOMBIE, new Vec3(x, 1, z));
        zombie.setNoAi(true);
        return zombie;
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void defaultCuesKeepTodaysLookAndOneSoundEach(GameTestHelper helper) {
        VfxCue area = cue("default_area_damage");
        helper.assertTrue(area.layers().size() == 1 && area.layers().get(0).particle().orElseThrow().getType() == ParticleTypes.SWEEP_ATTACK
                && area.layers().get(0).shape() == VfxCue.Shape.LINE && area.layers().get(0).points() == 3
                && area.layers().get(0).count() == 1, "three sweeps along the slash, as before");
        helper.assertTrue(area.sounds().size() == 1 && area.sounds().get(0).event().equals(SoundEvents.PLAYER_ATTACK_SWEEP.getLocation())
                && area.sounds().get(0).pitchMin() == 0.8f && area.sounds().get(0).pitchMax() == 0.8f, "one sweep sound at pitch 0.8");

        helper.assertTrue(cue("default_projectile").sounds().size() == 1
                && cue("default_projectile").sounds().get(0).event().equals(SoundEvents.BLAZE_SHOOT.getLocation()), "blaze shoot, once");
        helper.assertTrue(cue("default_self_buff").sounds().size() == 1
                && cue("default_self_buff").sounds().get(0).event().equals(SoundEvents.ARMOR_EQUIP_IRON.value().getLocation())
                && cue("default_self_buff").sounds().get(0).pitchMin() == 0.7f, "iron armour equip at pitch 0.7, once");
        helper.succeed();
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void thePilotSkillsDrawMitofusTrailsAndImpacts(GameTestHelper helper) {
        for (String name : List.of("heavy_strike", "sweeping_strike", "counterblow", "flame_slash")) {
            VfxCue cast = cue(name);
            VfxCue.Layer trail = cast.layers().get(0);
            helper.assertTrue(trail.type() == VfxCue.LayerType.TRAIL && trail.texture().isPresent(), name + " draws a trail");
            helper.assertTrue(cast.layers().stream().noneMatch(l -> l.particle().map(p -> p.getType() == ParticleTypes.SWEEP_ATTACK).orElse(false)),
                    name + " no longer draws vanilla sweeps");
            helper.assertTrue(cast.sounds().size() == 1, name + " keeps one sound");
        }
        helper.assertTrue(cue("counterblow").layers().get(0).style() == VfxCue.TrailStyle.THRUST, "the counter is a thrust");
        helper.assertTrue(cue("earth_double_ring").layers().stream()
                .filter(l -> l.type() == VfxCue.LayerType.TRAIL && l.style() == VfxCue.TrailStyle.RING).count() == 2, "a big ring skill sends two waves");
        helper.assertTrue(cue("shadow_double_ring_inward").layers().get(0).style() == VfxCue.TrailStyle.RING_INWARD, "the Eclipse closes in");
        helper.assertTrue(cue("flame_slash").layers().get(0).texture().equals(Optional.of(Mitofus.id("trail_fire"))), "the Flame Slash trail is fire");
        for (String name : List.of("steel_impact", "steel_impact_strong", "fire_impact")) {
            VfxCue.Layer star = cue(name).layers().get(0);
            helper.assertTrue(star.essentialCount() == 1, name + ": the impact star confirms the hit at every intensity");
            cue(name).layers().forEach(layer -> helper.assertTrue(layer.particle().map(p -> BuiltInRegistries.PARTICLE_TYPE.getKey(p.getType()) != null)
                    .orElse(false), name + " uses registered particles"));
        }
        helper.assertTrue(BuiltInRegistries.PARTICLE_TYPE.containsKey(Mitofus.id("trail_steel"))
                && BuiltInRegistries.PARTICLE_TYPE.containsKey(Mitofus.id("trail_fire")), "the trail strips are registered particle types");
        helper.succeed();
    }

    /** Every cue a skill names decodes, and every particle or trail it draws is a registered particle type. */
    @GameTest(template = TestSupport.EMPTY)
    public static void everySkillCueDecodesWithRegisteredParticles(GameTestHelper helper) {
        int checked = 0;
        for (var entry : Definitions.all(helper.getLevel(), ModDatapackRegistries.SKILL)) {
            for (Effect effect : entry.value().effects()) {
                Optional<Vfx> named = effect instanceof AreaDamageEffect area ? area.vfx()
                        : effect instanceof ProjectileEffect projectile ? projectile.vfx()
                        : effect instanceof SelfBuffEffect buff ? buff.vfx()
                        : effect instanceof AreaBuffEffect areaBuff ? areaBuff.vfx()
                        : effect instanceof ArrowShotEffect arrows ? arrows.vfx() : Optional.empty();
                if (named.isEmpty()) {
                    continue;
                }
                Vfx vfx = named.get();
                for (Optional<ResourceLocation> id : List.of(vfx.cast(), vfx.hit(), vfx.kill(), vfx.launch())) {
                    if (id.isEmpty()) {
                        continue;
                    }
                    VfxCue cue = cue(id.get().getPath());
                    cue.sounds().forEach(sound -> helper.assertTrue(BuiltInRegistries.SOUND_EVENT.containsKey(sound.event()),
                            id.get() + " plays an unregistered sound " + sound.event()));
                    for (VfxCue.Layer layer : cue.layers()) {
                        layer.particle().ifPresent(p -> helper.assertTrue(BuiltInRegistries.PARTICLE_TYPE.getKey(p.getType()) != null,
                                id.get() + " draws an unregistered particle"));
                        layer.texture().filter(t -> layer.type() == VfxCue.LayerType.TRAIL).ifPresent(t ->
                                helper.assertTrue(BuiltInRegistries.PARTICLE_TYPE.containsKey(t), id.get() + " draws an unregistered trail " + t));
                    }
                    checked++;
                }
            }
        }
        helper.assertTrue(checked >= 30, "the skills name their cues: " + checked);
        helper.succeed();
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void mitofusStatusesShowMitofusParticles(GameTestHelper helper) {
        java.util.Map<net.minecraft.core.Holder<net.minecraft.world.effect.MobEffect>, String> particles = java.util.Map.of(
                com.orijua.mitofus.core.registry.ModEffects.BLEEDING, "status_blood",
                com.orijua.mitofus.core.registry.ModEffects.BURNING, "status_ember",
                com.orijua.mitofus.core.registry.ModEffects.CURSED, "status_wisp",
                com.orijua.mitofus.core.registry.ModEffects.STUNNED, "status_star",
                com.orijua.mitofus.core.registry.ModEffects.BLACKSMITH_RAGE, "status_ember",
                com.orijua.mitofus.core.registry.ModEffects.SLOWED, "status_slow",
                com.orijua.mitofus.core.registry.ModEffects.WEAKENED, "status_dull");
        particles.forEach((effect, particle) -> helper.assertTrue(BuiltInRegistries.PARTICLE_TYPE.getKey(
                        new MobEffectInstance(effect, 100).getParticleOptions().getType()).equals(Mitofus.id(particle)),
                effect.getRegisteredName() + " shows " + particle));
        helper.succeed();
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void slowedAndWeakenedPlayExactlyLikeVanilla(GameTestHelper helper) {
        // One zombie, measured under each effect in turn: zombies spawn with random bonuses (babies are faster).
        Zombie zombie = still(helper, 0.5, 2.5);
        var speed = net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED;
        var attack = net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_DAMAGE;
        zombie.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 200, 1));
        zombie.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 200, 0));
        double vanillaSpeed = zombie.getAttributeValue(speed);
        double vanillaAttack = zombie.getAttributeValue(attack);
        zombie.removeAllEffects();
        zombie.addEffect(new MobEffectInstance(com.orijua.mitofus.core.registry.ModEffects.SLOWED, 200, 1));
        zombie.addEffect(new MobEffectInstance(com.orijua.mitofus.core.registry.ModEffects.WEAKENED, 200, 0));
        helper.assertTrue(Math.abs(vanillaSpeed - zombie.getAttributeValue(speed)) < 1e-9,
                "same speed as Slowness II: " + vanillaSpeed + " vs " + zombie.getAttributeValue(speed));
        helper.assertTrue(Math.abs(vanillaAttack - zombie.getAttributeValue(attack)) < 1e-9,
                "same attack as Weakness I: " + vanillaAttack + " vs " + zombie.getAttributeValue(attack));
        helper.succeed();
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void eachFireballCarriesItsTrailAndItsHitAndKillCues(GameTestHelper helper) {
        ServerPlayer player = TestSupport.fakePlayer(helper);
        Vfx vfx = new Vfx(Optional.empty(), Optional.of(HIT), Optional.empty(), Optional.of(CAST));
        List<VfxPayload> shot = record(() -> new ProjectileEffect(2, 1.0, 0.0, Optional.of(vfx))
                .apply(EffectContext.of(player, SOURCE, PlayerStats.DEFAULT)));
        List<VfxPayload> launches = shot.stream().filter(p -> p.cue().equals(CAST)).toList();
        helper.assertTrue(shot.stream().filter(p -> p.cue().equals(VfxEvents.DEFAULT_PROJECTILE)).count() == 1, "one cast sound");
        helper.assertTrue(launches.size() == 2 && launches.stream().allMatch(p -> p.source() != player.getId()),
                "one trail per fireball, following the fireball: " + launches.size());

        Zombie zombie = still(helper, 0.5, 2.5);
        net.minecraft.world.entity.projectile.SmallFireball fireball = new net.minecraft.world.entity.projectile.SmallFireball(
                helper.getLevel(), player, new Vec3(0, 0, 1));
        VfxEvents.launch(fireball, player, Optional.of(vfx), new Vec3(0, 0, 1), 1);
        List<VfxPayload> hit = record(() -> zombie.hurt(helper.getLevel().damageSources().fireball(fireball, player), 2f));
        helper.assertTrue(hit.size() == 1 && hit.get(0).cue().equals(HIT) && hit.get(0).source() == player.getId(),
                "its damage plays its hit cue, from the player who shot it: " + hit.size());
        zombie.setHealth(0.5f);
        zombie.invulnerableTime = 0;
        List<VfxPayload> kill = record(() -> zombie.hurt(helper.getLevel().damageSources().fireball(fireball, player), 2f));
        helper.assertTrue(kill.stream().anyMatch(p -> p.cue().equals(VfxEvents.DEFAULT_KILL)), "a kill plays the finisher");
        helper.succeed();
    }

    /**
     * The pose batch of #458: each of the eight casts sends exactly one cast event, on its own cue, and that cue names the
     * pose of the same name. The look is the one the skill had before (the shared cue it copied), so only the pose is new.
     * Aimed Shot is no longer here: it has its own bow sound (see eachBowSkillSoundsLikeItsOwnBowShot).
     */
    @GameTest(template = TestSupport.EMPTY)
    public static void thePosedClassSkillsCastTheirOwnCue(GameTestHelper helper) {
        java.util.Map<String, String> copied = java.util.Map.of("shield_bash", "counterblow", "holy_smite", "light_sweep",
                "healing_light", "light_buff", "sanctuary", "light_buff",
                "leap_back", "steel_sweep", "flame_bolt", "default_projectile", "stone_burst", "earth_ring");
        ServerPlayer player = TestSupport.fakePlayer(helper);
        for (var entry : copied.entrySet()) {
            ResourceLocation skill = Mitofus.id(entry.getKey());
            List<Effect> effects = Definitions.get(helper.getLevel(), ModDatapackRegistries.SKILL, skill).orElseThrow().effects();
            List<VfxPayload> sent = record(() -> effects.forEach(effect -> effect.apply(EffectContext.of(player, SOURCE, PlayerStats.DEFAULT))));
            List<VfxPayload> casts = sent.stream().filter(p -> (p.flags() & VfxPayload.FLAG_HIT) == 0 && p.source() == player.getId()).toList();
            helper.assertTrue(casts.size() == 1 && casts.get(0).cue().equals(skill), skill + " sends one cast event on its own cue: " + casts);
            VfxCue own = cue(entry.getKey());
            VfxCue before = cue(entry.getValue());
            helper.assertTrue(own.pose().equals(Optional.of(skill)), skill + " names its pose");
            helper.assertTrue(own.layers().equals(before.layers()) && own.sounds().equals(before.sounds()),
                    skill + " keeps the look of " + entry.getValue());
            helper.assertTrue(before.pose().isEmpty(), entry.getValue() + " stays without a pose for the skills that share it");
        }
        helper.succeed();
    }

    /** One skill of the pose batch of #692: the pose its own cue plays and the cone and range it must keep. */
    private record PosedCut(String skill, String pose, double cone, double range) {
        /** Casts it with two enemies in reach: one cast event, on its own cue. Gives that cue. */
        VfxCue cast(GameTestHelper helper, ServerPlayer player) {
            List<Effect> effects = Definitions.get(helper.getLevel(), ModDatapackRegistries.SKILL, Mitofus.id(skill)).orElseThrow().effects();
            AreaDamageEffect area = (AreaDamageEffect) effects.get(0);
            helper.assertTrue(effects.size() == 1 && area.coneDegrees() == cone && area.range() == range, skill + " keeps its cone and range");
            List<VfxPayload> casts = record(() -> area.apply(EffectContext.of(player, SOURCE, PlayerStats.DEFAULT))).stream()
                    .filter(p -> (p.flags() & VfxPayload.FLAG_HIT) == 0 && p.source() == player.getId()).toList();
            helper.assertTrue(casts.size() == 1 && casts.get(0).cue().equals(Mitofus.id(skill)), skill + " sends one cast event on its own cue: " + casts);
            VfxCue own = VfxTests.cue(skill);
            helper.assertTrue(own.pose().equals(Optional.of(Mitofus.id(pose))), skill + " plays the pose of " + pose);
            return own;
        }
    }

    /** The two counters of #692 borrow the pose of another skill through their own cue and keep the look they had. */
    @GameTest(template = TestSupport.EMPTY)
    public static void theSharedPosesKeepTheLookAndTheHitOfEachSkill(GameTestHelper helper) {
        ServerPlayer player = TestSupport.fakePlayer(helper);
        still(helper, 0.3, 2.5);
        still(helper, 0.7, 2.5);
        VfxCue before = cue("counterblow");
        helper.assertTrue(before.pose().isEmpty(), "counterblow stays without a pose for the skills that share it");
        for (PosedCut cut : List.of(new PosedCut("heavy_strike_counter", "flame_bolt", 40, 4.5), new PosedCut("shield_bash_rampart", "shield_bash", 50, 3.0))) {
            VfxCue own = cut.cast(helper, player);
            helper.assertTrue(own.layers().equals(before.layers()) && own.sounds().equals(before.sounds()), cut.skill() + " keeps its look");
        }
        helper.succeed();
    }

    /** The four form cuts of #692 have their own gesture and a slash drawn in their element; what they hit is as before. */
    @GameTest(template = TestSupport.EMPTY)
    public static void theFormCutsDrawTheirOwnSlashAndHitAsBefore(GameTestHelper helper) {
        ServerPlayer player = TestSupport.fakePlayer(helper);
        still(helper, 0.3, 2.5);
        still(helper, 0.7, 2.5);
        java.util.Map<PosedCut, String> slashes = java.util.Map.of(
                new PosedCut("tide_cut", "tide_cut", 140, 4.0), "slash_tide",
                new PosedCut("abyss_cut", "tide_cut", 140, 4.0), "slash_abyss",
                new PosedCut("radiant_cut", "radiant_cut", 60, 3.5), "slash_radiant",
                new PosedCut("shadow_slash", "shadow_slash", 60, 3.5), "slash_shadow");
        slashes.forEach((cut, slash) -> {
            VfxCue.Layer trail = cut.cast(helper, player).layers().get(0);
            helper.assertTrue(trail.style().drawn() && trail.texture().equals(Optional.of(Mitofus.id(slash))), cut.skill() + " draws " + slash);
            helper.assertTrue(BuiltInRegistries.PARTICLE_TYPE.containsKey(Mitofus.id(slash)), slash + " is registered");
        });
        helper.succeed();
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void aBuffDrawsItsElementRingAroundTheCaster(GameTestHelper helper) {
        ServerPlayer player = TestSupport.fakePlayer(helper);
        SelfBuffEffect shield = (SelfBuffEffect) Definitions.get(helper.getLevel(), ModDatapackRegistries.SKILL, Mitofus.id("mana_shield"))
                .orElseThrow().effects().stream().filter(e -> e instanceof SelfBuffEffect).findFirst().orElseThrow();
        List<VfxPayload> sent = record(() -> shield.apply(EffectContext.of(player, SOURCE, PlayerStats.DEFAULT)));
        helper.assertTrue(sent.size() == 1 && sent.get(0).cue().equals(Mitofus.id("water_buff")) && sent.get(0).reach() == 1.5f,
                "Mana Shield draws the water ring, 1.5 blocks round");
        helper.assertTrue(cue("water_buff").layers().get(0).style() == VfxCue.TrailStyle.RING_INWARD, "it closes in on the caster");
        helper.succeed();
    }

    /**
     * The Bone Lord's ground zone: its outline is the ground circle fitted to the zone's radius (the line on the sprite's edge
     * lies at about 0.9 of its size, so 1.1 puts it on the boundary). The warning closes in, pale and with smoke; the active
     * ring stands still, violet with wisps; older ground circles keep sizes in blocks.
     */
    @GameTest(template = TestSupport.EMPTY)
    public static void theShadowZoneCuesFitTheZoneRadius(GameTestHelper helper) {
        GroundParticleOptions warning = (GroundParticleOptions) cue("shadow_zone_warning").layers().get(0).particle().orElseThrow();
        GroundParticleOptions active = (GroundParticleOptions) cue("shadow_zone_active").layers().get(0).particle().orElseThrow();
        GroundParticleOptions pulse = (GroundParticleOptions) cue("shadow_zone_pulse").layers().get(0).particle().orElseThrow();
        helper.assertTrue(warning.fitReach() && active.fitReach() && pulse.fitReach(), "all three follow the zone radius");
        GroundParticleOptions fitted = active.fitted(2.5);
        TestSupport.assertClose(helper, 2.75, fitted.from(), "a 2.5 block zone draws a 2.75 block sprite");
        TestSupport.assertClose(helper, 2.75, fitted.to(), "that stands still");
        helper.assertFalse(fitted.fitReach(), "resolved once");
        TestSupport.assertClose(helper, 3.85, active.fitted(3.5).to(), "a tuned radius draws a larger ring");
        helper.assertTrue(warning.from() > warning.to(), "the warning closes in on the edge");
        helper.assertTrue(warning.color() != active.color(), "in another palette step");
        helper.assertTrue(cue("shadow_zone_warning").layers().get(0).essentialCount() > 0
                && cue("shadow_zone_active").layers().get(0).essentialCount() > 0, "both outlines are essential: shown at every intensity");
        GroundParticleOptions old = (GroundParticleOptions) cue("transform/shadow_start").layers().get(0).particle().orElseThrow();
        helper.assertTrue(!old.fitReach() && old.fitted(5.0) == old, "a ground circle without fit_reach keeps its size in blocks");
        helper.succeed();
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void aCueNeedsSomethingToShow(GameTestHelper helper) {
        helper.assertTrue(VfxCue.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString("{}")).isError(), "an empty cue is refused");
        helper.assertTrue(VfxCue.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString(
                "{\"layers\":[{\"particle\":{\"type\":\"minecraft:flame\"},\"shape\":\"column\"}]}")).isError(), "unknown shape");
        helper.assertTrue(VfxCue.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString(
                "{\"layers\":[{\"particle\":{\"type\":\"minecraft:flame\"},\"count\":2,\"essential_count\":3}]}")).isError(),
                "essential count above count");
        helper.assertTrue(VfxCue.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString(
                "{\"layers\":[{\"type\":\"trail\",\"style\":\"sweep\"}]}")).isError(), "a trail needs its texture");
        helper.assertTrue(VfxCue.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString(
                "{\"layers\":[{\"count\":2}]}")).isError(), "a particles layer needs its particle");
        helper.assertTrue(VfxCue.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString(
                "{\"sound\":[{\"event\":\"minecraft:entity.player.attack.sweep\",\"pitch\":[0.75,0.85]}]}")).isSuccess(), "pitch range");
        helper.succeed();
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void aSweepSendsOneCastEventWithTheShapeOfItsHitTest(GameTestHelper helper) {
        ServerPlayer player = TestSupport.fakePlayer(helper);
        AreaDamageEffect sweep = (AreaDamageEffect) Definitions.get(helper.getLevel(), ModDatapackRegistries.SKILL, Mitofus.id("heavy_strike_sweep"))
                .orElseThrow().effects().get(0);
        still(helper, 0.5, 2.5);
        still(helper, 1.5, 2.0);
        EffectContext context = EffectContext.of(player, SOURCE, PlayerStats.DEFAULT);
        List<VfxPayload> sent = record(() -> sweep.apply(context));

        List<VfxPayload> casts = sent.stream().filter(p -> (p.flags() & VfxPayload.FLAG_HIT) == 0).toList();
        List<VfxPayload> hits = sent.stream().filter(p -> (p.flags() & VfxPayload.FLAG_HIT) != 0).toList();
        helper.assertTrue(casts.size() == 1, "one cast event per cast, even with two targets hit: " + casts.size());
        helper.assertTrue(hits.size() == 2 && hits.stream().allMatch(p -> p.cue().equals(Mitofus.id("steel_impact"))),
                "one steel impact per confirmed hit: " + hits.size());
        VfxPayload cast = casts.get(0);
        helper.assertTrue(cast.cue().equals(Mitofus.id("sweeping_strike")), "the Sweeping Strike cue");
        helper.assertTrue(cast.source() == player.getId() && cast.flags() == 0, "a cast by the player");
        helper.assertTrue(cast.reach() == (float) sweep.range() && cast.arc() == (float) sweep.coneFor(player), "the hit test's reach and cone");
        Vec3 look = context.direction();
        helper.assertTrue(Math.abs(cast.yaw() - VfxRules.yaw(look.x, look.z)) < 1e-3 && Math.abs(cast.pitch() - VfxRules.pitch(look.y)) < 1e-3,
                "the hit test's direction");
        helper.assertTrue(new Vec3(cast.x(), cast.y(), cast.z()).distanceTo(context.position()) < 1e-3, "from the caster's eyes");
        helper.succeed();
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void aHitCuePlaysOnlyOnConfirmedHits(GameTestHelper helper) {
        ServerPlayer player = TestSupport.fakePlayer(helper);
        AreaDamageEffect effect = new AreaDamageEffect(5, 360, 1.0, 0, 0, List.of(), 0.0, Optional.empty(), Optional.empty(),
                false, false, false, Optional.of(new Vfx(Optional.of(CAST), Optional.of(HIT))));
        Zombie hit = still(helper, 0.5, 2.5);
        Zombie spared = still(helper, 2.5, 0.5);
        spared.setInvulnerable(true);
        List<VfxPayload> sent = record(() -> effect.apply(EffectContext.of(player, SOURCE, PlayerStats.DEFAULT)));

        List<VfxPayload> casts = sent.stream().filter(p -> p.cue().equals(CAST)).toList();
        List<VfxPayload> hits = sent.stream().filter(p -> p.cue().equals(HIT)).toList();
        helper.assertTrue(casts.size() == 1 && casts.get(0).flags() == 0, "one cast cue");
        helper.assertTrue(hits.size() == 1 && (hits.get(0).flags() & VfxPayload.FLAG_HIT) != 0, "one hit cue, for the hit that landed: " + hits.size());
        helper.assertTrue(new Vec3(hits.get(0).x(), hits.get(0).y(), hits.get(0).z()).distanceTo(hit.getBoundingBox().getCenter()) < 1e-3,
                "on the zombie that was hit");
        helper.assertTrue(sent.stream().noneMatch(p -> p.cue().equals(VfxEvents.DEFAULT_KILL)), "nobody died: no finisher");
        helper.succeed();
    }

    /** A blow the shield stops is not a hit: the cast shows, the impact does not. */
    @GameTest(template = TestSupport.EMPTY)
    public static void aBlockedHitPlaysNoImpact(GameTestHelper helper) {
        ServerPlayer player = TestSupport.fakePlayer(helper);
        AreaDamageEffect sweep = (AreaDamageEffect) Definitions.get(helper.getLevel(), ModDatapackRegistries.SKILL, Mitofus.id("heavy_strike_sweep"))
                .orElseThrow().effects().get(0);
        Zombie zombie = shieldedZombie(helper);
        helper.runAfterDelay(10, () -> {
            zombie.lookAt(EntityAnchorArgument.Anchor.EYES, player.getEyePosition());
            float health = zombie.getHealth();
            helper.assertTrue(zombie.isBlocking(), "the zombie holds its shield up");
            List<VfxPayload> sent = record(() -> sweep.apply(EffectContext.of(player, SOURCE, PlayerStats.DEFAULT)));
            helper.assertTrue(zombie.getHealth() == health, "the shield stopped the blow");
            helper.assertTrue(sent.size() == 1 && sent.get(0).cue().equals(Mitofus.id("sweeping_strike")), "only the cast cue: " + sent);
            zombie.stopUsingItem();
            helper.assertTrue(record(() -> sweep.apply(EffectContext.of(player, SOURCE, PlayerStats.DEFAULT))).stream()
                    .filter(p -> p.cue().equals(Mitofus.id("steel_impact"))).count() == 1, "without the shield it lands, with one impact");
            helper.succeed();
        });
    }

    /** The Mirror Arrow's double confirms its strike only when it lands. */
    @GameTest(template = TestSupport.EMPTY)
    public static void aRejectedMirrorStrikePlaysNoImpact(GameTestHelper helper) {
        ServerPlayer player = TestSupport.fakePlayer(helper);
        Zombie zombie = still(helper, 0.5, 2.5);
        MirrorArrow.mark(player, zombie, 10, 0.5);
        zombie.setInvulnerable(true);
        helper.assertTrue(record(() -> MirrorArrow.strike(player, 4)).isEmpty(), "a rejected strike shows nothing");
        zombie.setInvulnerable(false);
        MirrorArrow.mark(player, zombie, 10, 0.5);
        helper.assertTrue(record(() -> MirrorArrow.strike(player, 4)).stream()
                .filter(p -> p.cue().equals(MirrorArrow.STRIKE_CUE)).count() == 1, "a strike that lands shows once");
        helper.succeed();
    }

    /** Casts a shipped bow skill and flies its arrow for {@code ticks} at once, then removes it. @return every event sent. */
    private static List<VfxPayload> shoot(GameTestHelper helper, ServerPlayer player, String skill, int ticks) {
        List<Effect> effects = Definitions.get(helper.getLevel(), ModDatapackRegistries.SKILL, Mitofus.id(skill)).orElseThrow().effects();
        return record(() -> {
            effects.forEach(effect -> effect.apply(EffectContext.of(player, SOURCE, PlayerStats.DEFAULT)));
            List<net.minecraft.world.entity.projectile.AbstractArrow> arrows = helper.getLevel().getEntitiesOfClass(
                    net.minecraft.world.entity.projectile.AbstractArrow.class, player.getBoundingBox().inflate(2),
                    arrow -> arrow.getOwner() == player);
            helper.assertTrue(arrows.size() == 1, skill + " shoots one arrow: " + arrows.size());
            for (int i = 0; i < ticks; i++) {
                arrows.get(0).tick();
            }
            arrows.get(0).discard();
        });
    }

    private static Zombie grownZombie(GameTestHelper helper, double z) {
        Zombie zombie = still(helper, 0.5, z);
        zombie.setBaby(false); // the arrow flies over a baby
        return zombie;
    }

    /** A zombie raising its shield. The helmet keeps it from burning in daylight, whose damage would make it refuse the next hit. */
    private static Zombie shieldedZombie(GameTestHelper helper) {
        Zombie zombie = grownZombie(helper, 2.5);
        zombie.setItemSlot(net.minecraft.world.entity.EquipmentSlot.HEAD, new ItemStack(Items.LEATHER_HELMET));
        zombie.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(Items.SHIELD));
        zombie.startUsingItem(InteractionHand.OFF_HAND);
        return zombie;
    }

    private static long count(List<VfxPayload> sent, String cue) {
        return sent.stream().filter(p -> p.cue().equals(Mitofus.id(cue))).count();
    }

    private static long hits(List<VfxPayload> sent) {
        return sent.stream().filter(p -> (p.flags() & VfxPayload.FLAG_HIT) != 0).count();
    }

    /**
     * Each bow skill casts its own cue, which sounds like a bow. The shared projectile cue is a fireball: it covered the flight
     * sounds and made all the shots sound the same (#691).
     */
    @GameTest(template = TestSupport.EMPTY)
    public static void eachBowSkillSoundsLikeItsOwnBowShot(GameTestHelper helper) {
        ServerPlayer player = TestSupport.fakePlayer(helper);
        List<ResourceLocation> bowSounds = List.of(SoundEvents.ARROW_SHOOT.getLocation(), SoundEvents.CROSSBOW_SHOOT.getLocation(),
                SoundEvents.CROSSBOW_LOADING_END.value().getLocation());
        java.util.Set<List<VfxCue.Sound>> shots = new java.util.HashSet<>();
        for (String skill : List.of("aimed_shot", "piercing_shot", "mirror_arrow", "deadeye_shot")) {
            helper.assertTrue(count(shoot(helper, player, skill, 1), skill) == 1, skill + ": one cast, on its own cue");
            List<VfxCue.Sound> sounds = cue(skill).sounds();
            helper.assertTrue(!sounds.isEmpty() && sounds.stream().allMatch(sound -> bowSounds.contains(sound.event())),
                    skill + ": only bow sounds: " + sounds);
            shots.add(sounds);
        }
        helper.assertTrue(shots.size() == 4, "four different shots: " + shots);
        helper.assertTrue(cue("aimed_shot").pose().equals(Optional.of(Mitofus.id("aimed_shot"))), "Aimed Shot keeps its pose");
        helper.succeed();
    }

    /** Aimed Shot, Piercing Shot and Mirror Arrow: one flight cue each, its own, riding the arrow; a miss confirms nothing. */
    @GameTest(template = TestSupport.EMPTY)
    public static void eachBowSkillLaunchesItsOwnFlightCueAndAMissShowsNoImpact(GameTestHelper helper) {
        ServerPlayer player = TestSupport.fakePlayer(helper);
        for (String skill : List.of("aimed_shot", "piercing_shot", "mirror_arrow")) {
            List<VfxPayload> sent = shoot(helper, player, skill, 1);
            List<VfxPayload> launches = sent.stream().filter(p -> p.cue().equals(Mitofus.id(skill + "_flight"))).toList();
            helper.assertTrue(launches.size() == 1 && launches.get(0).source() != player.getId(), skill + ": one flight cue, on the arrow: " + sent);
            helper.assertTrue(sent.size() == 2 && sent.stream().filter(p -> p.source() == player.getId()).count() == 1,
                    skill + ": besides it only the cast cue: " + sent);
            VfxCue flight = cue(skill + "_flight");
            helper.assertTrue(flight.layers().size() == 1 && flight.layers().get(0).type() == VfxCue.LayerType.FOLLOW
                    && flight.sounds().size() == 1, skill + ": one follow layer and one sound");
        }
        helper.succeed();
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void anAimedShotConfirmsOnlyTheDamageThatLands(GameTestHelper helper) {
        ServerPlayer player = TestSupport.fakePlayer(helper);
        Zombie zombie = grownZombie(helper, 2.5);
        zombie.setInvulnerable(true);
        helper.assertTrue(hits(shoot(helper, player, "aimed_shot", 2)) == 0, "an arrow that is refused shows no impact");
        zombie.setInvulnerable(false);
        List<VfxPayload> landed = shoot(helper, player, "aimed_shot", 2);
        helper.assertTrue(zombie.getHealth() < zombie.getMaxHealth(), "the arrow hurt the zombie");
        helper.assertTrue(hits(landed) == 1 && count(landed, "steel_impact") == 1, "one steel impact: " + landed);
        helper.succeed();
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void anAimedShotStoppedByAShieldShowsNoImpact(GameTestHelper helper) {
        ServerPlayer player = TestSupport.fakePlayer(helper);
        Zombie zombie = shieldedZombie(helper);
        helper.runAfterDelay(10, () -> {
            zombie.lookAt(EntityAnchorArgument.Anchor.EYES, player.getEyePosition());
            helper.assertTrue(zombie.isBlocking(), "the zombie holds its shield up");
            float health = zombie.getHealth();
            List<VfxPayload> sent = shoot(helper, player, "aimed_shot", 2);
            helper.assertTrue(zombie.getHealth() == health, "the shield stopped the arrow");
            helper.assertTrue(hits(sent) == 0, "no impact: " + sent);
            zombie.stopUsingItem();
            helper.assertTrue(count(shoot(helper, player, "aimed_shot", 2), "steel_impact") == 1, "the same shot lands without the shield");
            helper.succeed();
        });
    }

    /** One impact per creature the arrow really goes through: never the same one twice. */
    @GameTest(template = TestSupport.EMPTY)
    public static void aPiercingShotShowsOneImpactPerCreatureReallyHit(GameTestHelper helper) {
        ServerPlayer player = TestSupport.fakePlayer(helper);
        Zombie first = grownZombie(helper, 1.7);
        Zombie second = grownZombie(helper, 2.5);
        List<VfxPayload> sent = shoot(helper, player, "piercing_shot", 3);
        helper.assertTrue(first.getHealth() < first.getMaxHealth() && second.getHealth() < second.getMaxHealth(), "the arrow went through both");
        List<VfxPayload> impacts = sent.stream().filter(p -> p.cue().equals(Mitofus.id("steel_impact"))).toList();
        helper.assertTrue(hits(sent) == 2 && impacts.size() == 2, "one impact each: " + sent);
        helper.assertTrue(impacts.get(0).z() != impacts.get(1).z(), "on each of them");
        helper.assertTrue(impacts.stream().allMatch(p -> com.orijua.mitofus.feature.vfx.ImpactSounds.coalesces(p) && p.source() == player.getId()),
                "of the same shooter, so hits in one tick share one sound");
        helper.succeed();
    }

    /** The mark is the Mirror Arrow's impact: no second hit cue with it, and the double's strike still shows once. */
    @GameTest(template = TestSupport.EMPTY)
    public static void aMirrorArrowConfirmsItsHitWithTheMarkAlone(GameTestHelper helper) {
        ServerPlayer player = TestSupport.fakePlayer(helper);
        Zombie zombie = grownZombie(helper, 2.5);
        List<VfxPayload> sent = shoot(helper, player, "mirror_arrow", 2);
        helper.assertTrue(MirrorArrow.mark(player).map(mark -> mark.target().equals(zombie.getUUID())).orElse(false), "the arrow marked the zombie");
        helper.assertTrue(hits(sent) == 1 && sent.stream().filter(p -> p.cue().equals(MirrorArrow.MARK_CUE)).count() == 1, "only the mark: " + sent);
        List<VfxPayload> strike = record(() -> MirrorArrow.strike(player, 2));
        helper.assertTrue(strike.size() == 1 && strike.get(0).cue().equals(MirrorArrow.STRIKE_CUE), "then one strike: " + strike);
        helper.succeed();
    }

    /** The archer may change dimension while the arrow flies: its impact is for those who see the target, not for the other world. */
    @GameTest(template = TestSupport.EMPTY)
    public static void anImpactStaysInTheTargetsDimension(GameTestHelper helper) {
        Zombie zombie = still(helper, 0.5, 2.5);
        ServerPlayer near = TestSupport.fakePlayer(helper);
        ServerPlayer gone = TestSupport.fakePlayerIn(helper.getLevel().getServer().getLevel(net.minecraft.world.level.Level.NETHER));
        helper.assertTrue(VfxEvents.audience(near, zombie) == near, "in the same world, the archer's onlookers");
        helper.assertTrue(VfxEvents.audience(gone, zombie) == zombie, "otherwise the target's");
        helper.succeed();
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void aKillingHitPlaysTheFinisher(GameTestHelper helper) {
        ServerPlayer player = TestSupport.fakePlayer(helper);
        AreaDamageEffect effect = new AreaDamageEffect(5, 360, 1.0, 0, 0, List.of(), 0.0);
        Zombie zombie = still(helper, 0.5, 2.5);
        zombie.setHealth(0.5f);
        List<VfxPayload> sent = record(() -> effect.apply(EffectContext.of(player, SOURCE, PlayerStats.DEFAULT)));
        List<VfxPayload> kills = sent.stream().filter(p -> p.cue().equals(VfxEvents.DEFAULT_KILL)).toList();
        helper.assertTrue(zombie.isDeadOrDying(), "the hit killed the zombie");
        helper.assertTrue(kills.size() == 1 && (kills.get(0).flags() & VfxPayload.FLAG_HIT) != 0 && kills.get(0).source() == player.getId(),
                "one finisher, from the player who killed: " + kills.size());
        helper.succeed();
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void aMeleeCriticalSendsTheCriticalCue(GameTestHelper helper) {
        ServerPlayer player = TestSupport.fakePlayer(helper);
        Zombie zombie = still(helper, 0.5, 2.5);
        List<VfxPayload> sent = record(() -> VfxEvents.crit(player, zombie));
        helper.assertTrue(sent.size() == 1 && sent.get(0).cue().equals(VfxEvents.MELEE_CRIT)
                && (sent.get(0).flags() & VfxPayload.FLAG_HIT) != 0, "one critical cue on the target");
        helper.succeed();
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void aVanillaAndAMitofusCriticalOnOneHitPlayOnce(GameTestHelper helper) {
        ServerPlayer player = TestSupport.fakePlayer(helper);
        Zombie zombie = still(helper, 0.5, 2.5);
        Zombie other = still(helper, 1.5, 2.5);
        List<VfxPayload> sent = record(() -> {
            VfxEvents.crit(player, zombie);
            VfxEvents.crit(player, zombie);
            VfxEvents.crit(player, other);
        });
        helper.assertTrue(sent.size() == 2, "one critical cue per target and hit: " + sent.size());
        helper.runAfterDelay(1, () -> {
            helper.assertTrue(record(() -> VfxEvents.crit(player, zombie)).size() == 1, "the next hit plays again");
            helper.succeed();
        });
    }

    /** The next critical rolls of the player, at the 5 % chance of Steady Aim, come out as {@code criticals}. */
    private static void nextRoll(ServerPlayer player, boolean... criticals) {
        long seed = -1;
        boolean found;
        do {
            player.getRandom().setSeed(++seed);
            found = true;
            for (boolean critical : criticals) {
                found &= player.getRandom().nextDouble() < 0.05 == critical;
            }
        } while (!found);
        player.getRandom().setSeed(seed);
    }

    private static ServerPlayer steadyAim(GameTestHelper helper) {
        return steadyAim(TestSupport.fakePlayer(helper));
    }

    private static ServerPlayer steadyAim(ServerPlayer player) {
        player.setData(com.orijua.mitofus.core.registry.ModAttachments.PASSIVE_OVERRIDES,
                player.getData(com.orijua.mitofus.core.registry.ModAttachments.PASSIVE_OVERRIDES).give(Mitofus.id("steady_aim")));
        return player;
    }

    private static List<VfxPayload> criticals(List<VfxPayload> sent) {
        return sent.stream().filter(p -> p.cue().equals(VfxEvents.MELEE_CRIT) || p.cue().equals(VfxEvents.RANGED_CRIT)).toList();
    }

    /** An arrow and a fire bolt: a Mitofus critical shows the text once, when the damage lands; a full draw alone shows none. */
    @GameTest(template = TestSupport.EMPTY)
    public static void aRangedOrMagicCriticalSendsOneTextCueWhenItLands(GameTestHelper helper) {
        ServerPlayer player = steadyAim(helper);
        var arrow = new net.minecraft.world.entity.projectile.Arrow(helper.getLevel(), player,
                new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.ARROW), null);
        arrow.setCritArrow(true);
        var bolt = new net.minecraft.world.entity.projectile.SmallFireball(helper.getLevel(), player, new Vec3(0, 0, 1));
        var sources = helper.getLevel().damageSources();
        for (var source : List.of(sources.arrow(arrow, player), sources.fireball(bolt, player), sources.indirectMagic(bolt, player))) {
            Zombie zombie = still(helper, 0.5, 2.5);
            nextRoll(player, false);
            helper.assertTrue(criticals(record(() -> zombie.hurt(source, 2f))).isEmpty(), source.getMsgId() + ": no roll, no critical, fully drawn or not");
            nextRoll(player, true);
            helper.assertTrue(criticals(record(() -> zombie.hurt(source, 1f))).isEmpty(), source.getMsgId() + ": damage the target ignores shows nothing");
            zombie.invulnerableTime = 0;
            nextRoll(player, true);
            List<VfxPayload> sent = criticals(record(() -> zombie.hurt(source, 2f)));
            helper.assertTrue(sent.size() == 1 && sent.get(0).cue().equals(VfxEvents.RANGED_CRIT) && sent.get(0).source() == player.getId()
                    && sent.get(0).target() == zombie.getId(), source.getMsgId() + ": one text cue, on the zombie: " + sent);
            zombie.discard();
        }
        helper.succeed();
    }

    /** The same roll in melee keeps its own cue, with the star, the shake and the text. */
    @GameTest(template = TestSupport.EMPTY)
    public static void aMitofusCriticalInMeleeKeepsItsCue(GameTestHelper helper) {
        ServerPlayer player = steadyAim(helper);
        Zombie zombie = still(helper, 0.5, 2.5);
        nextRoll(player, true);
        List<VfxPayload> sent = criticals(record(() -> zombie.hurt(helper.getLevel().damageSources().playerAttack(player), 2f)));
        helper.assertTrue(sent.size() == 1 && sent.get(0).cue().equals(VfxEvents.MELEE_CRIT) && sent.get(0).target() == zombie.getId(),
                "one melee critical cue: " + sent);
        helper.succeed();
    }

    private static final net.minecraft.world.item.Item[] WEIGHED = {ModItems.JET_WAND.get(),
            Items.IRON_SWORD, Items.TRIDENT, Items.IRON_AXE, Items.MACE};

    /** A player holding {@code item} whose attack is always at full charge, with 1 base damage. */
    private static ServerPlayer charged(GameTestHelper helper, net.minecraft.world.level.ItemLike item) {
        ServerPlayer player = TestSupport.armedPlayer(helper);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(item));
        player.getAttribute(Attributes.ATTACK_SPEED).setBaseValue(1024);
        return player;
    }

    /** An attack of {@code player} on {@code target}: a jump critical, a Mitofus critical, both or none. */
    private static List<VfxPayload> blow(ServerPlayer player, net.minecraft.world.entity.Entity target, boolean jump, boolean roll) {
        player.setOnGround(!jump);
        player.fallDistance = jump ? 1 : 0;
        nextRoll(player, roll);
        return criticals(record(() -> player.attack(target)));
    }

    private static boolean oneMeleeCritical(List<VfxPayload> sent, net.minecraft.world.entity.Entity target) {
        return sent.size() == 1 && sent.get(0).cue().equals(VfxEvents.MELEE_CRIT) && sent.get(0).target() == target.getId();
    }

    /** {@code zombie} with a raised shield, facing the player. */
    private static void raiseShield(GameTestHelper helper, Zombie zombie) {
        zombie.setYRot(180);
        zombie.setYHeadRot(180);
        zombie.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(Items.SHIELD));
        zombie.startUsingItem(InteractionHand.OFF_HAND);
        net.neoforged.fml.util.ObfuscationReflectionHelper.setPrivateValue(net.minecraft.world.entity.LivingEntity.class, zombie,
                zombie.getUseItem().getUseDuration(zombie) - 10, "useItemRemaining");
        helper.assertTrue(zombie.isBlocking(), "the shield is raised");
    }

    /**
     * A jump critical, or else a Mitofus one, that {@code stop} keeps from hurting shows nothing, nor do the skill and the plain
     * blow after it; the next one that hurts does.
     */
    private static void assertStoppedCriticalIsSilent(GameTestHelper helper, boolean jump, java.util.function.Consumer<Zombie> stop,
                                                      java.util.function.Consumer<Zombie> release) {
        ServerPlayer player = steadyAim(charged(helper, Items.STICK));
        Zombie zombie = still(helper, 0.5, 2.5);
        stop.accept(zombie);
        float before = zombie.getHealth();
        List<VfxPayload> stopped = blow(player, zombie, jump, !jump);
        helper.assertTrue(zombie.getHealth() == before, "the blow did no damage");
        helper.assertTrue(stopped.isEmpty(), "a stopped critical shows nothing: " + stopped);

        release.accept(zombie);
        zombie.invulnerableTime = 0;
        nextRoll(player, false);
        helper.assertTrue(criticals(record(() -> zombie.hurt(helper.getLevel().damageSources().playerAttack(player), 1))).isEmpty(),
                "nor on a skill after it");
        zombie.invulnerableTime = 0;
        List<VfxPayload> plain = blow(player, zombie, false, false);
        helper.assertTrue(zombie.getHealth() < before && plain.isEmpty(), "nor on the plain blow after it: " + plain);
        zombie.invulnerableTime = 0;
        List<VfxPayload> landed = blow(player, zombie, jump, !jump);
        helper.assertTrue(oneMeleeCritical(landed, zombie), "one that hurts shows once: " + landed);
        helper.succeed();
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void aJumpCriticalStoppedByAShieldShowsNothing(GameTestHelper helper) {
        assertStoppedCriticalIsSilent(helper, true, zombie -> raiseShield(helper, zombie), Zombie::stopUsingItem);
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void aMitofusCriticalStoppedByAShieldShowsNothing(GameTestHelper helper) {
        assertStoppedCriticalIsSilent(helper, false, zombie -> raiseShield(helper, zombie), Zombie::stopUsingItem);
    }

    private static void assertSilentWhileImmune(GameTestHelper helper, boolean jump) {
        assertStoppedCriticalIsSilent(helper, jump, zombie -> zombie.hurt(helper.getLevel().damageSources().generic(), 10), zombie -> {
        });
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void aJumpCriticalOnATargetStillImmuneShowsNothing(GameTestHelper helper) {
        assertSilentWhileImmune(helper, true);
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void aMitofusCriticalOnATargetStillImmuneShowsNothing(GameTestHelper helper) {
        assertSilentWhileImmune(helper, false);
    }

    private static void assertSilentWhenAbsorbed(GameTestHelper helper, boolean jump) {
        assertStoppedCriticalIsSilent(helper, jump, zombie -> {
            zombie.getAttribute(Attributes.MAX_ABSORPTION).setBaseValue(20);
            zombie.setAbsorptionAmount(20);
        }, zombie -> zombie.setAbsorptionAmount(0));
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void aFullyAbsorbedJumpCriticalShowsNothing(GameTestHelper helper) {
        assertSilentWhenAbsorbed(helper, true);
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void aFullyAbsorbedMitofusCriticalShowsNothing(GameTestHelper helper) {
        assertSilentWhenAbsorbed(helper, false);
    }

    /** Both criticals on one blow, a bare hand, a tool and a weapon with a weight, and a blow that kills. */
    @GameTest(template = TestSupport.EMPTY)
    public static void aCriticalThatHurtsOrKillsShowsOnce(GameTestHelper helper) {
        for (var item : List.of(Items.AIR, Items.IRON_PICKAXE, Items.MACE)) {
            for (int source = 1; source <= 3; source++) {
                for (boolean kill : new boolean[]{false, true}) {
                    ServerPlayer player = steadyAim(charged(helper, item));
                    Zombie zombie = still(helper, 0.5, 2.5);
                    zombie.getAttribute(Attributes.MAX_HEALTH).setBaseValue(100);
                    zombie.setHealth(kill ? 0.1f : 100);
                    List<VfxPayload> sent = blow(player, zombie, (source & 1) != 0, (source & 2) != 0);
                    helper.assertTrue(zombie.isDeadOrDying() == kill && oneMeleeCritical(sent, zombie),
                            item + ", source " + source + ", kill " + kill + ": one cue: " + sent);
                    zombie.discard();
                }
            }
        }
        helper.succeed();
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void aSweepDoesNotTakeTheCritical(GameTestHelper helper) {
        ServerPlayer player = steadyAim(charged(helper, Items.IRON_SWORD));
        player.setOnGround(true);
        Zombie main = still(helper, 0.5, 2);
        Zombie other = still(helper, 1.4, 2);
        nextRoll(player, true, false);
        List<VfxPayload> sent = criticals(record(() -> player.attack(main)));
        helper.assertTrue(other.getHealth() < other.getMaxHealth(), "the sweep reached the other zombie");
        helper.assertTrue(oneMeleeCritical(sent, main), "only the main target shows it: " + sent);
        helper.succeed();
    }

    /** Damage of the same player that a listener deals before the blow lands neither takes its critical nor loses it. */
    @GameTest(template = TestSupport.EMPTY)
    public static void damageFromInsideTheBlowLeavesItsCriticalAlone(GameTestHelper helper) {
        for (boolean jump : new boolean[]{true, false}) {
            ServerPlayer player = steadyAim(charged(helper, Items.STICK));
            Zombie zombie = still(helper, 0.5, 2.5);
            Zombie other = still(helper, 1.5, 2.5);
            java.util.function.Consumer<net.neoforged.neoforge.event.entity.living.LivingDamageEvent.Pre> inside = event -> {
                if (event.getEntity() == zombie) {
                    nextRoll(player, false);
                    other.hurt(helper.getLevel().damageSources().playerAttack(player), 1);
                }
            };
            net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(inside);
            List<VfxPayload> sent;
            try {
                sent = blow(player, zombie, jump, !jump);
            } finally {
                net.neoforged.neoforge.common.NeoForge.EVENT_BUS.unregister(inside);
            }
            helper.assertTrue(other.getHealth() < other.getMaxHealth(), "the damage from inside landed");
            helper.assertTrue(oneMeleeCritical(sent, zombie), (jump ? "jump" : "Mitofus") + " critical, only on its own target: " + sent);
            zombie.discard();
            other.discard();
        }
        helper.succeed();
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void anAreaSkillShowsACriticalOnEachTargetItHurts(GameTestHelper helper) {
        ServerPlayer player = steadyAim(helper);
        List<Zombie> zombies = List.of(still(helper, 0.5, 2.5), still(helper, 1.5, 2.5), still(helper, 2.5, 2.5));
        Zombie immune = zombies.get(1);
        immune.getAttribute(Attributes.MAX_HEALTH).setBaseValue(200);
        immune.setHealth(200);
        immune.hurt(helper.getLevel().damageSources().generic(), 100);
        nextRoll(player, true, true, true);
        AreaDamageEffect skill = new AreaDamageEffect(5, 360, 1.0, 0, 0, List.of(), 0.0);
        List<VfxPayload> sent = criticals(record(() -> skill.apply(EffectContext.of(player, SOURCE, PlayerStats.DEFAULT))));
        helper.assertTrue(sent.size() == 2 && sent.stream().allMatch(p -> p.cue().equals(VfxEvents.MELEE_CRIT))
                && sent.stream().map(VfxPayload::target).collect(java.util.stream.Collectors.toSet())
                .equals(java.util.Set.of(zombies.get(0).getId(), zombies.get(2).getId())), "one cue on each zombie hurt, none on the immune one: " + sent);
        helper.succeed();
    }

    /** The dragon takes the damage of its parts as a whole. It is not added to the world, so it cannot fly into other tests. */
    @GameTest(template = TestSupport.EMPTY)
    public static void aCriticalOnAnEnemyOfSeveralPartsShowsOnce(GameTestHelper helper) {
        ServerPlayer player = steadyAim(charged(helper, Items.IRON_SWORD));
        var dragon = new net.minecraft.world.entity.boss.enderdragon.EnderDragon(EntityType.ENDER_DRAGON, helper.getLevel());
        dragon.setPos(helper.absoluteVec(new Vec3(0.5, 1, 2.5)));
        List<VfxPayload> sent = blow(player, dragon.head, false, true);
        helper.assertTrue(dragon.getHealth() < dragon.getMaxHealth() && oneMeleeCritical(sent, dragon), "one cue, on the dragon: " + sent);
        dragon.invulnerableTime = 20;
        sent = blow(player, dragon.head, false, true);
        helper.assertTrue(sent.isEmpty(), "none while it is still immune: " + sent);
        helper.succeed();
    }

    private static List<VfxPayload> weights(List<VfxPayload> sent) {
        return sent.stream().filter(p -> p.cue().getPath().startsWith("hit_weight/")).toList();
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void aFullChargeWeaponHitSendsItsWeightOnce(GameTestHelper helper) {
        List<HitWeight> expected = List.of(HitWeight.LIGHT, HitWeight.MEDIUM, HitWeight.MEDIUM, HitWeight.HEAVY, HitWeight.HEAVY);
        for (int i = 0; i < WEIGHED.length; i++) {
            ServerPlayer player = charged(helper, WEIGHED[i]);
            Zombie zombie = still(helper, 0.5, 2.5);
            List<VfxPayload> sent = weights(record(() -> player.attack(zombie)));
            helper.assertTrue(sent.size() == 1 && sent.get(0).cue().equals(expected.get(i).cue()) && sent.get(0).source() == player.getId()
                    && sent.get(0).target() == zombie.getId() && sent.get(0).flags() == VfxPayload.FLAG_HIT, WEIGHED[i] + ": one cue of its weight: " + sent);
            helper.assertTrue(Math.abs(sent.get(0).yaw()) < 1e-3 && sent.get(0).pitch() == 0, "level, from the player to the zombie");
            zombie.discard();
        }
        helper.succeed();
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void aKillingWeaponHitSaysSo(GameTestHelper helper) {
        ServerPlayer player = charged(helper, Items.MACE);
        Zombie zombie = still(helper, 0.5, 2.5);
        zombie.setHealth(0.1f);
        List<VfxPayload> sent = weights(record(() -> player.attack(zombie)));
        helper.assertTrue(zombie.isDeadOrDying() && sent.size() == 1 && (sent.get(0).flags() & VfxPayload.FLAG_KILL) != 0, "one cue that says it killed: " + sent);
        helper.succeed();
    }

    /** What must not react: a weak hit, fists, tools, a hammer, ignored and blocked hits, an arrow, a skill. */
    @GameTest(template = TestSupport.EMPTY)
    public static void onlyFullChargeWeaponHitsThatLandHaveWeight(GameTestHelper helper) {
        Zombie zombie = still(helper, 0.5, 2.5);
        ServerPlayer weak = TestSupport.armedPlayer(helper);
        weak.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.MACE));
        float before = zombie.getHealth();
        helper.assertTrue(weights(record(() -> weak.attack(zombie))).isEmpty() && zombie.getHealth() < before, "a weak hit lands without weight");

        for (var item : List.of(Items.AIR, Items.IRON_PICKAXE, Items.IRON_SHOVEL, ModItems.IRON_SMITHING_HAMMER.get())) {
            zombie.setHealth(20);
            zombie.invulnerableTime = 0;
            helper.assertTrue(weights(record(() -> charged(helper, item).attack(zombie))).isEmpty() && zombie.getHealth() < 20, item + " has no weight");
        }

        ServerPlayer player = charged(helper, Items.MACE);
        var source = helper.getLevel().damageSources().playerAttack(player);
        zombie.setHealth(20);
        zombie.invulnerableTime = 0;
        zombie.hurt(helper.getLevel().damageSources().generic(), 10);
        helper.assertTrue(weights(record(() -> {
            player.attack(zombie); // Ignored: weaker than the hit just taken.
            zombie.invulnerableTime = 0;
            zombie.hurt(source, 2); // A skill's damage in the same tick.
        })).isEmpty() && zombie.getHealth() < 10, "an ignored hit has none, and gives none to a skill after it");

        zombie.invulnerableTime = 0;
        zombie.setInvulnerable(true);
        helper.assertTrue(weights(record(() -> player.attack(zombie))).isEmpty(), "nor a hit on an invulnerable target");
        zombie.setInvulnerable(false);

        var arrow = new net.minecraft.world.entity.projectile.Arrow(helper.getLevel(), player, new ItemStack(Items.ARROW), null);
        helper.runAfterDelay(1, () -> {
            zombie.setHealth(20);
            zombie.invulnerableTime = 0;
            helper.assertTrue(weights(record(() -> zombie.hurt(helper.getLevel().damageSources().arrow(arrow, player), 2))).isEmpty()
                    && zombie.getHealth() < 20, "an arrow has none");
            zombie.setHealth(20);
            zombie.invulnerableTime = 0;
            AreaDamageEffect skill = new AreaDamageEffect(5, 360, 1.0, 0, 0, List.of(), 0.0);
            helper.assertTrue(weights(record(() -> skill.apply(EffectContext.of(player, SOURCE, PlayerStats.DEFAULT)))).isEmpty()
                    && zombie.getHealth() < 20, "a skill has none, whatever the weapon held");
            helper.succeed();
        });
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void aSweepReactsOnlyOnItsMainTarget(GameTestHelper helper) {
        ServerPlayer player = charged(helper, Items.IRON_SWORD);
        player.setOnGround(true);
        Zombie main = still(helper, 0.5, 2);
        Zombie other = still(helper, 1.4, 2);
        List<VfxPayload> sent = weights(record(() -> player.attack(main)));
        helper.assertTrue(other.getHealth() < other.getMaxHealth(), "the sweep reached the other zombie");
        helper.assertTrue(sent.size() == 1 && sent.get(0).target() == main.getId(), "only the main target reacts: " + sent);
        helper.succeed();
    }

    /** The same hit with a weapon that has a weight and with an item that has none ends in the same damage, push and hitbox. */
    @GameTest(template = TestSupport.EMPTY)
    public static void theWeightOfAHitChangesNoGameplay(GameTestHelper helper) {
        record Outcome(float health, Vec3 push, double width, double height, int cues) {
        }
        List<Outcome> outcomes = new ArrayList<>();
        for (var item : List.of(Items.IRON_AXE, Items.STICK)) {
            ServerPlayer player = charged(helper, item);
            player.getAttribute(Attributes.ATTACK_DAMAGE).setBaseValue(7);
            player.getAttribute(Attributes.ATTACK_KNOCKBACK).setBaseValue(1);
            Zombie zombie = still(helper, 0.5, 2.5);
            zombie.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(0);
            zombie.getAttribute(Attributes.ARMOR).setBaseValue(0);
            int cues = weights(record(() -> player.attack(zombie))).size();
            outcomes.add(new Outcome(zombie.getHealth(), zombie.getDeltaMovement(), zombie.getBoundingBox().getXsize(),
                    zombie.getBoundingBox().getYsize(), cues));
            zombie.discard();
        }
        Outcome with = outcomes.get(0);
        Outcome without = outcomes.get(1);
        helper.assertTrue(with.cues == 1 && without.cues == 0, "one hit reacts, the other does not");
        helper.assertTrue(with.health < 20 && with.health == without.health, "same damage: " + outcomes);
        helper.assertTrue(with.push.lengthSqr() > 0 && with.push.distanceTo(without.push) < 1e-6, "same knockback: " + outcomes);
        helper.assertTrue(with.width == without.width && with.height == without.height, "same hitbox: " + outcomes);
        helper.succeed();
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void everyMeleeWeaponHasAWeight(GameTestHelper helper) {
        var weapons = net.minecraft.tags.ItemTags.create(Mitofus.id("weapons"));
        int checked = 0;
        for (var item : BuiltInRegistries.ITEM) {
            ItemStack stack = new ItemStack(item);
            if (stack.is(weapons)) {
                helper.assertTrue(HitWeight.of(stack).isPresent(), item + " is a melee weapon with no hit_weight tag");
                checked++;
            }
        }
        helper.assertTrue(checked > 20, "the weapons tag is loaded: " + checked);
        for (var heavy : List.of(ModItems.SHEPHERDS_CUDGEL, ModItems.MESNADERO_GREATSWORD)) {
            helper.assertTrue(new ItemStack(heavy.get()).is(HitWeight.MEDIUM.tag())
                    && HitWeight.of(new ItemStack(heavy.get())).equals(Optional.of(HitWeight.HEAVY)), heavy.getId() + " is in two tags: the heavier wins");
        }
        helper.succeed();
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void theWeightCuesLeanMoreTheHeavierTheWeapon(GameTestHelper helper) {
        VfxCue light = cue("hit_weight/light");
        VfxCue medium = cue("hit_weight/medium");
        VfxCue heavy = cue("hit_weight/heavy");
        helper.assertTrue(light.lean().orElseThrow().degrees() < medium.lean().orElseThrow().degrees()
                && medium.lean().orElseThrow().degrees() < heavy.lean().orElseThrow().degrees(), "light, medium, heavy");
        helper.assertTrue(light.layers().isEmpty() && light.sounds().isEmpty() && medium.sounds().isEmpty(), "only the heavy one sounds");
        helper.assertTrue(heavy.layers().stream().anyMatch(l -> l.type() == VfxCue.LayerType.GROUND_CHIPS) && heavy.sounds().size() == 1
                && BuiltInRegistries.SOUND_EVENT.containsKey(heavy.sounds().get(0).event()), "chips and a thud that exists");
        for (VfxCue cue : List.of(light, medium, heavy)) {
            helper.assertTrue(cue.layers().stream().noneMatch(l -> l.type() == VfxCue.LayerType.CAMERA || l.type() == VfxCue.LayerType.SCREEN),
                    "an ordinary hit has no shake, impact frame or hit-stop");
        }
        helper.succeed();
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void bigSkillsAndImpactMomentsCarryImpactFrames(GameTestHelper helper) {
        for (String skill : List.of("great_quake", "great_wave", "firestorm_burst", "inferno_burst", "sunburst", "eclipse",
                "skysplit_strike", "bisection")) {
            Definitions.get(helper.getLevel(), ModDatapackRegistries.SKILL, Mitofus.id(skill)).orElseThrow().effects().stream()
                    .filter(e -> e instanceof AreaDamageEffect)
                    .forEach(e -> helper.assertTrue(((AreaDamageEffect) e).vfx().flatMap(Vfx::hit)
                                    .equals(Optional.of(Mitofus.id(BIG_IMPACTS.get(skill)))),
                            skill + " hits show the big impact"));
        }
        // Big skills have their own, longer impact lines; the finishing blow keeps the plain ones.
        for (String name : List.of("finisher", "big_impact", "lightning_big_impact", "earth_big_impact", "water_big_impact",
                "fire_big_impact", "light_big_impact", "shadow_big_impact")) {
            String frames = name.equals("finisher") ? "impact_lines" : "skill_impact_lines";
            int duration = name.equals("finisher") ? 3 : 4;
            VfxCue moment = cue(name);
            helper.assertTrue(moment.layers().stream().anyMatch(l -> l.type() == VfxCue.LayerType.SCREEN
                    && l.texture().equals(Optional.of(Mitofus.id(frames))) && l.duration() == duration), name + " has its impact frame");
            helper.assertTrue(moment.layers().stream().anyMatch(l -> l.type() == VfxCue.LayerType.CAMERA
                    && l.camera().map(c -> c.shake() > 0 && c.hitStop() > 0).orElse(false)), name + " shakes and holds");
        }
        // The critical stays discreet: star, sparks and a short shake, no impact frame to take from a skill.
        VfxCue crit = cue("melee_crit");
        helper.assertTrue(crit.layers().stream().noneMatch(l -> l.type() == VfxCue.LayerType.SCREEN), "a critical has no impact frame");
        helper.assertTrue(crit.layers().stream().anyMatch(l -> l.type() == VfxCue.LayerType.CAMERA
                && l.camera().map(c -> c.shake() > 0 && c.shake() < 1 && c.shakeTicks() <= 3).orElse(false)), "a critical shakes briefly");
        helper.assertTrue(crit.layers().stream().noneMatch(l -> l.camera().map(c -> c.hitStop() > 0).orElse(false)), "and never holds");
        VfxCue ranged = cue("ranged_crit");
        for (VfxCue critical : List.of(crit, ranged)) {
            helper.assertTrue(critical.layers().stream().filter(l -> l.type() == VfxCue.LayerType.TEXT
                    && l.texture().equals(Optional.of(Mitofus.id("critical"))) && l.duration() == 16).count() == 1, "a critical shows its text for 16 ticks");
        }
        helper.assertTrue(ranged.layers().size() == 1 && ranged.sounds().isEmpty(), "from a distance, the text and nothing else");
        helper.assertTrue(VfxCue.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString("{\"layers\":[{\"type\":\"text\"}]}")).isError(),
                "a text layer needs the name of its word");
        helper.assertTrue(VfxCue.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString("{\"layers\":[{\"type\":\"camera\"}]}")).isError(),
                "a camera layer needs its camera object");
        helper.assertTrue(VfxCue.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString("{\"layers\":[{\"type\":\"screen\"}]}")).isError(),
                "a screen layer needs its texture");
        helper.succeed();
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void theCastCueShowsEvenWhenNothingIsHit(GameTestHelper helper) {
        ServerPlayer player = TestSupport.fakePlayer(helper);
        AreaDamageEffect effect = new AreaDamageEffect(5, 140, 1.0, 0, 0, List.of(), 0.0, Optional.empty(), Optional.empty(),
                false, false, false, Optional.of(new Vfx(Optional.of(CAST), Optional.of(HIT))));
        List<VfxPayload> sent = record(() -> effect.apply(EffectContext.of(player, SOURCE, PlayerStats.DEFAULT)));
        helper.assertTrue(sent.size() == 1 && sent.get(0).cue().equals(CAST), "a missed sweep still shows its area, and no hit cue");
        helper.succeed();
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void flameSlashUsesItsCue(GameTestHelper helper) {
        AreaDamageEffect flame = (AreaDamageEffect) Definitions.get(helper.getLevel(), ModDatapackRegistries.SKILL, Mitofus.id("flame_slash"))
                .orElseThrow().effects().get(0);
        helper.assertTrue(flame.vfx().flatMap(Vfx::cast).equals(Optional.of(Mitofus.id("flame_slash"))), "the Flame Slash names its cue");
        helper.assertTrue(flame.legacyParticle().isEmpty(), "and draws no legacy particle");
        helper.succeed();
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void olderDatapacksWithParticleStillWorkAndVfxWins(GameTestHelper helper) {
        String base = "{\"type\":\"area_damage\",\"range\":3,\"particle\":{\"type\":\"minecraft:flame\"}";
        AreaDamageEffect legacy = (AreaDamageEffect) decode(base + "}");
        helper.assertTrue(legacy.vfx().isEmpty() && legacy.legacyParticle().map(ParticleOptions::getType).equals(Optional.of(ParticleTypes.FLAME)),
                "a datapack with only particle still draws it");
        AreaDamageEffect both = (AreaDamageEffect) decode(base + ",\"vfx\":{\"cast\":\"mitofus:flame_slash\"}}");
        helper.assertTrue(both.legacyParticle().isEmpty() && both.vfx().isPresent(), "with both fields, vfx wins and nothing draws twice");

        ServerPlayer player = TestSupport.fakePlayer(helper);
        List<VfxPayload> sent = record(() -> legacy.apply(EffectContext.of(player, SOURCE, PlayerStats.DEFAULT)));
        helper.assertTrue(sent.size() == 1 && sent.get(0).cue().equals(VfxEvents.DEFAULT_AREA_DAMAGE), "the legacy skill keeps the default look");
        helper.succeed();
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void projectileAndSelfBuffSendTheirDefaultCueOnce(GameTestHelper helper) {
        ServerPlayer player = TestSupport.fakePlayer(helper);
        List<VfxPayload> shot = record(() -> new ProjectileEffect(2, 1.0).apply(EffectContext.of(player, SOURCE, PlayerStats.DEFAULT)));
        helper.assertTrue(shot.size() == 1 && shot.get(0).cue().equals(VfxEvents.DEFAULT_PROJECTILE), "one blaze shoot cue for two fireballs");
        List<VfxPayload> buff = record(() -> new SelfBuffEffect(List.of(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 100)))
                .apply(EffectContext.of(player, SOURCE, PlayerStats.DEFAULT)));
        helper.assertTrue(buff.size() == 1 && buff.get(0).cue().equals(VfxEvents.DEFAULT_SELF_BUFF), "one armour equip cue");
        helper.succeed();
    }

    /**
     * Traffic of one Sweeping Strike cast for one recipient: the cue event against the vanilla packets the Sweeping Strike
     * pilot (Mitofus #128, subtle arc) and main send. Content = the packet body as its codec writes it; wire = content plus
     * the packet ID, the uncompressed-frame marker and the frame length (packets under the default 256-byte compression
     * threshold are sent uncompressed; encryption does not change the length) and, for a mod payload, its channel ID.
     * Every recipient gets the same packets, so N recipients cost N times this. Results go to the log.
     */
    @GameTest(template = TestSupport.EMPTY)
    public static void measureSweepTraffic(GameTestHelper helper) {
        ServerPlayer player = TestSupport.fakePlayer(helper);
        AreaDamageEffect sweep = (AreaDamageEffect) Definitions.get(helper.getLevel(), ModDatapackRegistries.SKILL, Mitofus.id("heavy_strike_sweep"))
                .orElseThrow().effects().get(0);
        List<VfxPayload> sent = record(() -> sweep.apply(EffectContext.of(player, SOURCE, PlayerStats.DEFAULT)));
        int castContent = vfxBytes(sent.get(0));
        int channel = channelBytes();
        int castWire = wire(castContent + channel);
        VfxPayload hitEvent = new VfxPayload(Mitofus.id("impact_steel"), player.getId(), 10.5, 64.9, 12.5, 0f, 0f, 0f, 0f,
                (byte) 0, VfxPayload.FLAG_HIT, (byte) 1);
        int hitContent = vfxBytes(hitEvent);
        int hitWire = wire(hitContent + channel);

        Vec3 p = player.getEyePosition();
        int sweepPacket = particleBytes(helper, ParticleTypes.SWEEP_ATTACK, p, 1);
        int critPacket = particleBytes(helper, ParticleTypes.CRIT, p, 1);
        int endPacket = particleBytes(helper, ParticleTypes.ENCHANTED_HIT, p, 4);
        int sound = soundBytes(helper, p);
        // main: three sweeps and one sound packet.
        int mainContent = 3 * sweepPacket + sound;
        int mainWire = 3 * wire(sweepPacket) + wire(sound);
        // #128, subtle arc: one crit per 10 degrees (both ends included), a burst at each end, one sweep ahead, one sound.
        int crits140 = (int) Math.round(140 / 10.0) + 1;
        int crits180 = (int) Math.round(180 / 10.0) + 1;
        int pilot140Packets = crits140 + 2 + 1 + 1;
        int pilot180Packets = crits180 + 2 + 1 + 1;
        int pilot140Content = crits140 * critPacket + 2 * endPacket + sweepPacket + sound;
        int pilot180Content = crits180 * critPacket + 2 * endPacket + sweepPacket + sound;
        int pilot140Wire = crits140 * wire(critPacket) + 2 * wire(endPacket) + wire(sweepPacket) + wire(sound);
        int pilot180Wire = crits180 * wire(critPacket) + 2 * wire(endPacket) + wire(sweepPacket) + wire(sound);

        Mitofus.LOGGER.info("VFX traffic per recipient, one Sweeping Strike cast (bytes content/wire): cue cast 1 packet {}/{}, "
                        + "each hit cue 1 packet {}/{}; main 4 packets {}/{}; #128 140deg {} packets {}/{}; #128 180deg {} packets {}/{}",
                castContent, castWire, hitContent, hitWire, mainContent, mainWire,
                pilot140Packets, pilot140Content, pilot140Wire, pilot180Packets, pilot180Content, pilot180Wire);
        helper.assertTrue(sent.size() == 1, "with nothing hit, the sweep sends only its cast event");
        helper.assertTrue(castWire < pilot140Wire, "the cue costs less than the pilot's packets");
        helper.succeed();
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void thePayloadKeepsAFractionalPositionFarFromTheOrigin(GameTestHelper helper) {
        // Near Z = 13 million a float only tells whole blocks apart; the payload must keep the exact position.
        VfxPayload sent = new VfxPayload(VfxEvents.DEFAULT_AREA_DAMAGE, 7, -3470372.37, -58.38, 13076194.62, 12.5f, -30f, 3.5f, 140f,
                (byte) 1, VfxPayload.FLAG_HIT, (byte) 3, 300);
        FriendlyByteBuf buf = new FriendlyByteBuf(Unpooled.buffer());
        VfxPayload.STREAM_CODEC.encode(buf, sent);
        VfxPayload received = VfxPayload.STREAM_CODEC.decode(buf);
        helper.assertTrue(received.equals(sent), "the codec round trip keeps every field: " + received);
        helper.assertTrue(received.x() == -3470372.37 && received.z() == 13076194.62, "the fractional position survives");
        helper.assertTrue(buf.readableBytes() == 0, "nothing left over");
        helper.succeed();
    }

    private static int vfxBytes(VfxPayload payload) {
        FriendlyByteBuf buf = new FriendlyByteBuf(Unpooled.buffer());
        VfxPayload.STREAM_CODEC.encode(buf, payload);
        return buf.readableBytes();
    }

    private static int channelBytes() {
        FriendlyByteBuf buf = new FriendlyByteBuf(Unpooled.buffer());
        buf.writeResourceLocation(VfxPayload.TYPE.id());
        return buf.readableBytes();
    }

    private static int particleBytes(GameTestHelper helper, ParticleOptions particle, Vec3 at, int count) {
        RegistryFriendlyByteBuf buf = new RegistryFriendlyByteBuf(Unpooled.buffer(), helper.getLevel().registryAccess());
        ClientboundLevelParticlesPacket.STREAM_CODEC.encode(buf,
                new ClientboundLevelParticlesPacket(particle, false, at.x, at.y, at.z, 0.1f, 0.1f, 0.1f, 0.05f, count));
        return buf.readableBytes();
    }

    private static int soundBytes(GameTestHelper helper, Vec3 at) {
        RegistryFriendlyByteBuf buf = new RegistryFriendlyByteBuf(Unpooled.buffer(), helper.getLevel().registryAccess());
        ClientboundSoundPacket.STREAM_CODEC.encode(buf, new ClientboundSoundPacket(
                net.minecraft.core.registries.BuiltInRegistries.SOUND_EVENT.wrapAsHolder(SoundEvents.PLAYER_ATTACK_SWEEP), SoundSource.PLAYERS, at.x, at.y, at.z, 1f, 0.8f, 0L));
        return buf.readableBytes();
    }

    /** Content plus one byte of packet ID, one of uncompressed-frame marker and the frame length's VarInt. */
    private static int wire(int content) {
        int frame = content + 2;
        return frame + (frame < 128 ? 1 : 2);
    }

    /** Equipping, levelling and taking off a form keep the look other players read in step, and nothing else changes it. */
    @GameTest(template = TestSupport.EMPTY)
    public static void theFormLookFollowsTheEquippedFormAndItsAuraSteps(GameTestHelper helper) {
        ServerPlayer player = TestSupport.arcaneDuelist(helper, true);
        ResourceLocation emberBlade = Mitofus.id("ember_blade");
        helper.assertTrue(player.getData(com.orijua.mitofus.core.registry.ModAttachments.FORM_LOOK).element().isEmpty(), "no form, no look");

        helper.assertTrue(com.orijua.mitofus.feature.form.FormService.equip(player, emberBlade)
                == com.orijua.mitofus.feature.form.FormService.Result.OK, "equipped");
        com.orijua.mitofus.feature.form.FormLook look = player.getData(com.orijua.mitofus.core.registry.ModAttachments.FORM_LOOK);
        helper.assertValueEqual(look, new com.orijua.mitofus.feature.form.FormLook(Optional.of(Mitofus.id("fire")), 1), "a new fire form");

        for (int[] levelStep : new int[][]{{29, 1}, {30, 2}, {60, 3}, {99, 3}, {100, 4}}) {
            com.orijua.mitofus.feature.form.FormService.setLevel(player, emberBlade, levelStep[0]);
            helper.assertValueEqual(player.getData(com.orijua.mitofus.core.registry.ModAttachments.FORM_LOOK).step(), levelStep[1],
                    "aura step at form level " + levelStep[0]);
        }

        helper.assertTrue(com.orijua.mitofus.feature.form.FormService.unequip(player)
                == com.orijua.mitofus.feature.form.FormService.Result.OK, "taken off");
        helper.assertValueEqual(player.getData(com.orijua.mitofus.core.registry.ModAttachments.FORM_LOOK),
                com.orijua.mitofus.feature.form.FormLook.NONE, "no form, no look again");
        helper.succeed();
    }

    /** The six elements step their aura at form levels 1, 30, 60 and 100, and every aura cue decodes with registered particles. */
    @GameTest(template = TestSupport.EMPTY)
    public static void everyElementHasFourAuraStepsWithCuesThatDecode(GameTestHelper helper) {
        int elements = 0;
        for (var entry : Definitions.all(helper.getLevel(), ModDatapackRegistries.ELEMENT_TYPE)) {
            var steps = entry.value().vfx().auraSteps();
            helper.assertValueEqual(steps.stream().map(com.orijua.mitofus.feature.form.ElementVfx.AuraStep::level).toList(),
                    List.of(1, 30, 60, 100), entry.id() + " aura step levels");
            for (var step : steps) {
                VfxCue cue = cue(step.cue().getPath());
                helper.assertTrue(cue.aura().isPresent() && cue.aura().get().overlay().isPresent(), step.cue() + " is an aura with a body layer");
                cue.aura().get().pulse().ifPresent(pulse -> cue(pulse.getPath()));
                for (VfxCue.Layer layer : cue.layers()) {
                    layer.particle().ifPresent(p -> helper.assertTrue(BuiltInRegistries.PARTICLE_TYPE.getKey(p.getType()) != null,
                            step.cue() + " draws an unregistered particle"));
                }
            }
            elements++;
        }
        helper.assertValueEqual(elements, 6, "elements");
        helper.succeed();
    }

    /** The look of a player is a few bytes: it is the only form state other players receive. */
    @GameTest(template = TestSupport.EMPTY)
    public static void theFormLookIsAFewBytes(GameTestHelper helper) {
        var buffer = Unpooled.buffer();
        var look = new com.orijua.mitofus.feature.form.FormLook(Optional.of(Mitofus.id("lightning")), 4);
        com.orijua.mitofus.feature.form.FormLook.STREAM_CODEC.encode(buffer, look);
        int bytes = buffer.readableBytes();
        helper.assertValueEqual(com.orijua.mitofus.feature.form.FormLook.STREAM_CODEC.decode(buffer), look, "round trip");
        helper.assertTrue(bytes <= 24, "look size " + bytes + " bytes");
        helper.succeed();
    }

    /** Putting a form on sends its element's transformation cue once, taking it off sends the short burst once, and a refusal sends nothing. */
    @GameTest(template = TestSupport.EMPTY)
    public static void formsSendOneTransformationCueAndOneBurst(GameTestHelper helper) {
        ServerPlayer player = TestSupport.arcaneDuelist(helper, true);
        ResourceLocation emberBlade = Mitofus.id("ember_blade");
        List<VfxPayload> sent = new ArrayList<>();

        com.orijua.mitofus.feature.vrhelmet.CombatClock.mark(player, player.server.getTickCount());
        VfxEvents.recording(sent::add, () -> com.orijua.mitofus.feature.form.FormService.equip(player, emberBlade));
        helper.assertTrue(sent.isEmpty(), "a form refused in combat sends nothing");
        com.orijua.mitofus.feature.vrhelmet.CombatClock.mark(player, player.server.getTickCount() - 1000);

        VfxEvents.recording(sent::add, () -> com.orijua.mitofus.feature.form.FormService.equip(player, emberBlade));
        helper.assertValueEqual(sent.stream().map(VfxPayload::cue).toList(), List.of(Mitofus.id("transform/fire")), "equip cues");
        helper.assertValueEqual(sent.get(0).source(), player.getId(), "on the player");

        sent.clear();
        VfxEvents.recording(sent::add, () -> com.orijua.mitofus.feature.form.FormService.setLevel(player, emberBlade, 60));
        helper.assertTrue(sent.isEmpty(), "a level change is no transformation");

        VfxEvents.recording(sent::add, () -> com.orijua.mitofus.feature.form.FormService.unequip(player));
        helper.assertValueEqual(sent.stream().map(VfxPayload::cue).toList(), List.of(Mitofus.id("transform/fire_unequip")), "unequip cues");
        helper.succeed();
    }

    /** Every element's transformation is a two-second camera sequence whose beats decode, ending with a burst after the charge. */
    @GameTest(template = TestSupport.EMPTY)
    public static void everyElementHasATransformationThatDecodes(GameTestHelper helper) {
        for (var entry : Definitions.all(helper.getLevel(), ModDatapackRegistries.ELEMENT_TYPE)) {
            var vfx = entry.value().vfx();
            helper.assertTrue(vfx.equip().isPresent() && vfx.unequip().isPresent(), entry.id() + " has equip and unequip cues");
            VfxCue.Sequence sequence = cue(vfx.equip().get().getPath()).sequence().orElseThrow();
            helper.assertTrue(sequence.camera() && sequence.ticks() == 40 && sequence.lastBeat() == 32, entry.id() + " sequence timing");
            for (VfxCue.Beat beat : sequence.beats()) {
                cue(beat.cue().getPath());
            }
            cue(vfx.unequip().get().getPath());
        }
        helper.succeed();
    }

    /** The ground particle travels with its colour, sizes and life. */
    @GameTest(template = TestSupport.EMPTY)
    public static void groundParticlesKeepTheirOptions(GameTestHelper helper) {
        var type = com.orijua.mitofus.core.registry.ModParticles.GROUND_CIRCLE.get();
        var options = new com.orijua.mitofus.feature.vfx.GroundParticleOptions(type, 0xF97316, 0.6f, 2.2f, 36);
        RegistryFriendlyByteBuf buffer = new RegistryFriendlyByteBuf(Unpooled.buffer(), helper.getLevel().registryAccess());
        ParticleTypes.STREAM_CODEC.encode(buffer, options);
        helper.assertValueEqual(ParticleTypes.STREAM_CODEC.decode(buffer), options, "round trip");
        helper.succeed();
    }
}
