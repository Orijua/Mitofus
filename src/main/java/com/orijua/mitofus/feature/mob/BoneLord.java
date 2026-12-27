package com.orijua.mitofus.feature.mob;

import com.orijua.mitofus.core.config.BossBalance;
import com.orijua.mitofus.core.registry.Definitions;
import com.orijua.mitofus.core.registry.ModDatapackRegistries;
import com.orijua.mitofus.feature.form.ElementRules;
import com.orijua.mitofus.feature.form.ElementTypeDefinition;
import com.orijua.mitofus.feature.form.FormService;
import com.orijua.mitofus.feature.vfx.VfxEvents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.tags.DamageTypeTags;
import com.orijua.mitofus.Mitofus;
import com.orijua.mitofus.core.registry.ModEffects;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.RandomSource;
import net.minecraft.world.BossEvent;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.animal.IronGolem;
import net.minecraft.world.entity.monster.AbstractSkeleton;
import net.minecraft.world.entity.monster.Skeleton;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.EventHooks;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * The Bone Lord, the first region boss: a big sword-wielding skeleton with a boss bar, a fixed Shadow type and three phases
 * (numbers in {@code boss/bone_lord.json}, see {@link BossBalance}).
 * <ul>
 *   <li>Phase one: a plain (but tough) melee fight.</li>
 *   <li>Phase two (at 66 %): a Shadow wave around itself every few seconds, two skeletons called once, hits cause Bleeding.</li>
 *   <li>Phase three (at 33 %): faster and glowing, a stronger and more frequent wave, and its mechanic, raising the dead:
 *   skeleton guards rise, and while any of them lives it takes only part of the damage. When the last falls, new ones
 *   rise after a delay. Each wave also leaves a Shadow ground zone at its feet: a short warning, then a few pulses that
 *   hurt whoever stays in it (see {@link BossBalance.ShadowZone}). One zone at a time; it is never saved.</li>
 * </ul>
 * Left alone it heals and, once full, calms back to phase one. Its loot table guarantees an Epic-or-better piece, and when a
 * player kills it it may also drop an ancient enhancement scroll (see {@code LootEvents#onBossDrops}).
 * Uses the wither skeleton model with its own texture.
 */
public class BoneLord extends AbstractSkeleton implements BossMob {
    /** The wave's visual cue: a ring of shadow around the boss. */
    public static final ResourceLocation WAVE_CUE = Mitofus.id("shadow_double_ring_inward");
    /** The ground zone's cues: its warning outline, its active ring (both repeated while they last) and each damaging pulse. */
    public static final ResourceLocation ZONE_WARNING_CUE = Mitofus.id("shadow_zone_warning");
    public static final ResourceLocation ZONE_ACTIVE_CUE = Mitofus.id("shadow_zone_active");
    public static final ResourceLocation ZONE_PULSE_CUE = Mitofus.id("shadow_zone_pulse");
    /** Once, when the warning ends and the ground turns dangerous: a sound only, because the outline already changes colour. */
    public static final ResourceLocation ZONE_OPEN_CUE = Mitofus.id("shadow_zone_open");
    /** Ticks between two sends of the zone's outline; each outline lasts a little longer, so it never blinks and fades soon after. */
    public static final int ZONE_MARK_TICKS = 10;
    /** How far above and below the marked ground a player's feet may be and still stand in the zone: a jump, not another floor. */
    public static final double ZONE_ABOVE = 1.5;
    public static final double ZONE_BELOW = 0.5;
    private static final ResourceLocation ENRAGED_SPEED = Mitofus.id("bone_lord_enraged");
    /** Tag of a raised guard, so the guards can be told apart from the phase two skeletons. */
    public static final String GUARD_TAG = "mitofus.bone_lord_guard";
    /** Tag of every skeleton it raises, guards included: they drop their bow as it is (equipment.FoundWeapons). */
    public static final String RAISED_TAG = "mitofus.bone_lord_raised";

    private final ServerBossEvent bossEvent = new ServerBossEvent(barName(), BossEvent.BossBarColor.WHITE, BossEvent.BossBarOverlay.NOTCHED_10);
    /** 1, 2 or 3; only goes up during a fight and back to 1 once fully healed. Saved. */
    private int phase = 1;
    private int ticksSinceHurt;
    /** Ticks until the next wave (phases two and three). */
    private int waveCooldown;
    /** Ticks until new guards rise, counted once every guard has fallen (phase three). */
    private int guardCooldown;
    /** The skeletons called in phase two (not saved: after a reload they stay as plain mobs). */
    private final List<UUID> minions = new ArrayList<>();
    /** The guards of phase three. Saved, so a reload doesn't lift their protection. */
    private final List<UUID> guards = new ArrayList<>();
    /** The centre of the ground zone on the floor, or null with none. Never saved: a reload ends it. */
    private Vec3 zoneCentre;
    /** Ticks the ground zone has existed. */
    private int zoneAge;

    public BoneLord(EntityType<? extends BoneLord> type, Level level) {
        super(type, level);
        xpReward = 50;
        setPersistenceRequired();
    }

    public static AttributeSupplier.Builder createAttributes() {
        return AbstractSkeleton.createAttributes()
                .add(Attributes.MAX_HEALTH, 200.0)
                .add(Attributes.ATTACK_DAMAGE, 9.0)
                .add(Attributes.ARMOR, 10.0)
                .add(Attributes.KNOCKBACK_RESISTANCE, 0.8)
                .add(Attributes.FOLLOW_RANGE, 32.0)
                .add(Attributes.MOVEMENT_SPEED, 0.27)
                // The wither skeleton renderer already draws it 1.2x: 1.25 on top makes it 1.5x a skeleton.
                .add(Attributes.SCALE, 1.25);
    }

    /** Like a skeleton's goals, minus fleeing the sun and wolves: a boss stands its ground. */
    @Override
    protected void registerGoals() {
        goalSelector.addGoal(5, new WaterAvoidingRandomStrollGoal(this, 1.0));
        goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 12.0f));
        goalSelector.addGoal(6, new RandomLookAroundGoal(this));
        targetSelector.addGoal(1, new HurtByTargetGoal(this));
        targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
        targetSelector.addGoal(3, new NearestAttackableTargetGoal<>(this, IronGolem.class, true));
    }

    /** A sword instead of the skeleton's bow; it never drops (the loot table gives the rated reward). */
    @Override
    protected void populateDefaultEquipmentSlots(RandomSource random, DifficultyInstance difficulty) {
        setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.DIAMOND_SWORD));
        setDropChance(EquipmentSlot.MAINHAND, 0.0f);
    }

    @Override
    public Optional<ResourceLocation> element() {
        return Optional.of(BossBalance.boneLord().element());
    }

    /** The phase it is in: 1, 2 or 3. */
    @Override
    public int phase() {
        return phase;
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        // Raising the dead: while a guard lives it takes only part of the damage (but /kill and the void still work).
        if (!level().isClientSide && !source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
            amount = BossBalance.boneLord().damageTaken(amount, !raisedGuards().isEmpty());
        }
        boolean hurt = super.hurt(source, amount);
        if (hurt) {
            ticksSinceHurt = 0;
        }
        if (hurt && !level().isClientSide && isAlive()) {
            int reached = BossBalance.boneLord().phaseAt(getHealth() / getMaxHealth());
            if (phase < 2 && reached >= 2) {
                enterPhaseTwo();
            }
            if (phase < 3 && reached >= 3) {
                enterPhaseThree();
            }
        }
        return hurt;
    }

    private void enterPhaseTwo() {
        phase = 2;
        waveCooldown = BossBalance.boneLord().waveSeconds(2) * 20;
        bossEvent.setColor(BossEvent.BossBarColor.PURPLE);
        playSound(SoundEvents.WITHER_SKELETON_AMBIENT, 2.0f, 0.6f);
        announce("message.mitofus.bone_lord_phase_two");
        minions.addAll(raise((ServerLevel) level(), BossBalance.boneLord().phaseTwoSummons(), false));
    }

    private void enterPhaseThree() {
        phase = 3;
        waveCooldown = Math.min(waveCooldown, BossBalance.boneLord().waveSeconds(3) * 20);
        applyEnragedSpeed();
        setGlowingTag(true);
        bossEvent.setColor(BossEvent.BossBarColor.RED);
        playSound(SoundEvents.RAVAGER_ROAR, 2.0f, 0.7f);
        announce("message.mitofus.bone_lord_enraged");
        raiseGuards();
    }

    private void announce(String key) {
        BossSupport.announce(this, bossEvent, key);
    }

    /** Fully healed after the players left: the next fight starts from phase one again, and no more guards rise. */
    private void calmDown() {
        phase = 1;
        getAttribute(Attributes.MOVEMENT_SPEED).removeModifier(ENRAGED_SPEED);
        setGlowingTag(false);
        bossEvent.setColor(BossEvent.BossBarColor.WHITE);
        guardCooldown = 0;
        endShadowZone();
    }

    private void applyEnragedSpeed() {
        getAttribute(Attributes.MOVEMENT_SPEED).addOrUpdateTransientModifier(new AttributeModifier(ENRAGED_SPEED,
                BossBalance.boneLord().phaseThreeSpeedBonus(), AttributeModifier.Operation.ADD_MULTIPLIED_BASE));
    }

    private void raiseGuards() {
        guards.clear();
        guards.addAll(raise((ServerLevel) level(), BossBalance.boneLord().guards(), true));
        guardCooldown = BossBalance.boneLord().guardRaiseSeconds() * 20;
        if (!guards.isEmpty()) {
            announce("message.mitofus.bone_lord_guards");
        }
    }

    /** Raises {@code count} skeletons in a ring around it; a guard wears an iron helmet so the player can tell it apart. */
    private List<UUID> raise(ServerLevel level, int count, boolean guard) {
        List<UUID> raised = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            Skeleton skeleton = EntityType.SKELETON.create(level);
            if (skeleton == null) {
                continue;
            }
            double angle = Math.PI * 2 * i / count;
            skeleton.moveTo(getX() + Math.cos(angle) * 2.0, getY(), getZ() + Math.sin(angle) * 2.0, getYRot(), 0.0f);
            // Levelled from the nearest player as before; the biome table is for ordinary spawns, not this encounter.
            MobLevelEvents.levelByNearestPlayer(skeleton);
            // Then through the event hook like any other spawn.
            EventHooks.finalizeMobSpawn(skeleton, level, level.getCurrentDifficultyAt(BlockPos.containing(skeleton.position())),
                    MobSpawnType.MOB_SUMMONED, null);
            skeleton.addTag(RAISED_TAG);
            if (guard) {
                skeleton.addTag(GUARD_TAG);
                skeleton.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.IRON_HELMET));
                skeleton.setDropChance(EquipmentSlot.HEAD, 0.0f);
            }
            skeleton.setTarget(getTarget());
            if (level.addFreshEntity(skeleton)) {
                level.sendParticles(ParticleTypes.SOUL, skeleton.getX(), skeleton.getY() + 0.5, skeleton.getZ(), 12, 0.3, 0.4, 0.3, 0.02);
                raised.add(skeleton.getUUID());
            }
        }
        return raised;
    }

    /** The skeletons called in phase two still alive and loaded. Server side only. */
    public List<Skeleton> summonedMinions() {
        return alive(minions);
    }

    /** The guards of phase three still alive and loaded. Server side only. */
    public List<Skeleton> raisedGuards() {
        return alive(guards);
    }

    private List<Skeleton> alive(List<UUID> ids) {
        ServerLevel level = (ServerLevel) level();
        List<Skeleton> alive = new ArrayList<>();
        for (UUID id : ids) {
            if (level.getEntity(id) instanceof Skeleton skeleton && skeleton.isAlive()) {
                alive.add(skeleton);
            }
        }
        return alive;
    }

    /** From phase two its hits also make the target bleed. */
    @Override
    public boolean doHurtTarget(Entity target) {
        boolean hit = super.doHurtTarget(target);
        if (hit && phase >= 2 && target instanceof LivingEntity living) {
            living.addEffect(new MobEffectInstance(ModEffects.BLEEDING, 100, 1), this);
        }
        return hit;
    }

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        ticksSinceHurt++;
        tickShadowZone(((ServerLevel) level()).players());
        if (phase >= 2 && getTarget() != null && getTarget().isAlive() && --waveCooldown <= 0) {
            wave();
        }
        if (phase >= 3 && raisedGuards().isEmpty() && --guardCooldown <= 0) {
            raiseGuards();
        }
        if (tickCount % 20 == 0) {
            regenerateOutOfCombat();
            if (FallenFieldRising.sinkIfLeft(this, ticksSinceHurt)) {
                return;
            }
            updateBarViewers();
        }
        bossEvent.setProgress(getHealth() / getMaxHealth());
    }

    /** The Shadow wave among the level's players. */
    private void wave() {
        waveAmong(((ServerLevel) level()).players());
    }

    /**
     * The Shadow wave among {@code players} (the level's, or a test's): those within the wave radius are hurt, with its
     * element against each player's form. Returns the players caught, with the damage each was dealt (before armor).
     */
    public Map<Player, Float> waveAmong(List<? extends Player> players) {
        BossBalance balance = BossBalance.boneLord();
        waveCooldown = balance.waveSeconds(phase) * 20;
        double radius = balance.waveRadius();
        Map<Player, Float> caught = BossSupport.hitAround(this, position(), players, radius, balance.waveDamage(phase), balance.element());
        VfxEvents.cast(this, Optional.empty(), WAVE_CUE, getEyePosition(), getLookAngle(), radius, 360, Optional.of(balance.element()), phase);
        if (phase >= 3 && zoneCentre == null && balance.shadowZone().isPresent()) {
            // Left where it stands; while one lives, the next wave leaves none (no stacking, no extending).
            zoneCentre = position();
            zoneAge = 0;
            markShadowZone(balance);
        }
        return caught;
    }

    /** The centre of the living ground zone, if there is one. Server side only. */
    public Optional<Vec3> shadowZoneCentre() {
        return Optional.ofNullable(zoneCentre);
    }

    /**
     * One tick of the ground zone among {@code players} (the level's, or a test's): it ages, shows its outline, and on a pulse
     * hurts those standing in it, as the wave does. Returns the players hurt on this tick and the damage each was dealt.
     */
    public Map<Player, Float> tickShadowZone(List<? extends Player> players) {
        if (zoneCentre == null) {
            return Map.of();
        }
        BossBalance balance = BossBalance.boneLord();
        if (balance.shadowZone().isEmpty()) {
            endShadowZone(); // the data no longer has one (a /reload)
            return Map.of();
        }
        BossBalance.ShadowZone zone = balance.shadowZone().get();
        zoneAge++;
        if (zoneAge == zone.warningTicks()) {
            zoneCue(ZONE_OPEN_CUE, zone, balance);
        }
        Map<Player, Float> hurt = Map.of();
        if (zone.pulsesAt(zoneAge)) {
            hurt = BossSupport.hitWhere(this, players, player -> inShadowZone(player, zone), zone.damagePerPulse(), balance.element());
            zoneCue(ZONE_PULSE_CUE, zone, balance);
        }
        if (zoneAge >= zone.lifeTicks()) {
            endShadowZone();
        } else if (zoneAge % ZONE_MARK_TICKS == 0) {
            markShadowZone(balance);
        }
        return hurt;
    }

    /** Whether {@code player} stands in the zone: within its radius on the level, with their feet near its floor. */
    private boolean inShadowZone(Player player, BossBalance.ShadowZone zone) {
        double dx = player.getX() - zoneCentre.x;
        double dz = player.getZ() - zoneCentre.z;
        double dy = player.getY() - zoneCentre.y;
        return dx * dx + dz * dz <= zone.radius() * zone.radius() && dy >= -ZONE_BELOW && dy <= ZONE_ABOVE;
    }

    /** The outline for the zone's present state: the warning first, then the active ring. */
    private void markShadowZone(BossBalance balance) {
        BossBalance.ShadowZone zone = balance.shadowZone().orElseThrow();
        zoneCue(zoneAge < zone.warningTicks() ? ZONE_WARNING_CUE : ZONE_ACTIVE_CUE, zone, balance);
    }

    /** A zone cue on its floor, sized by its radius; the client draws it and lets it fade on its own. */
    private void zoneCue(ResourceLocation cue, BossBalance.ShadowZone zone, BossBalance balance) {
        VfxEvents.cast(this, Optional.empty(), cue, zoneCentre, getLookAngle(), zone.radius(), 360, Optional.of(balance.element()), phase);
    }

    /** No more pulses and no more outline: what was drawn fades within a moment. */
    private void endShadowZone() {
        zoneCentre = null;
        zoneAge = 0;
    }

    @Override
    public void die(DamageSource source) {
        endShadowZone();
        super.die(source);
    }

    @Override
    public void remove(RemovalReason reason) {
        endShadowZone();
        super.remove(reason);
    }

    private void regenerateOutOfCombat() {
        BossBalance balance = BossBalance.boneLord();
        if (BossSupport.healIfLeftAlone(this, ticksSinceHurt, balance.outOfCombatTicks(), balance.regenPercent()) && phase > 1) {
            calmDown();
        }
    }

    /** Only players nearby see the bar, not everyone within entity tracking range. */
    private void updateBarViewers() {
        BossSupport.showBarNear(this, bossEvent);
    }

    @Override
    public void stopSeenByPlayer(ServerPlayer player) {
        super.stopSeenByPlayer(player);
        bossEvent.removePlayer(player);
    }

    @Override
    public void setCustomName(Component name) {
        super.setCustomName(name);
        bossEvent.setName(barName());
    }

    /** The boss bar title: gold like every named character (see {@code NameColors}), unless the name already has a color. */
    private Component barName() {
        return BossSupport.barName(this);
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putInt("Phase", phase);
        ListTag saved = new ListTag();
        guards.forEach(id -> saved.add(NbtUtils.createUUID(id)));
        tag.put("Guards", saved);
        tag.putInt("GuardCooldown", guardCooldown);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        // A save from before the three phases only knows "PhaseTwo": that enraged boss continues in phase two.
        phase = tag.contains("Phase") ? Math.clamp(tag.getInt("Phase"), 1, 3) : tag.getBoolean("PhaseTwo") ? 2 : 1;
        guards.clear();
        for (Tag id : tag.getList("Guards", Tag.TAG_INT_ARRAY)) {
            guards.add(NbtUtils.loadUUID(id));
        }
        guardCooldown = tag.getInt("GuardCooldown");
        if (phase >= 3) {
            applyEnragedSpeed();
        }
        bossEvent.setColor(phase >= 3 ? BossEvent.BossBarColor.RED : phase == 2 ? BossEvent.BossBarColor.PURPLE : BossEvent.BossBarColor.WHITE);
        if (hasCustomName()) {
            bossEvent.setName(barName());
        }
    }

    /** A boss never despawns and doesn't burn in daylight. */
    @Override
    public boolean removeWhenFarAway(double distanceToClosestPlayer) {
        return false;
    }

    @Override
    protected boolean isSunBurnTick() {
        return false;
    }

    @Override
    protected SoundEvent getAmbientSound() {
        return SoundEvents.WITHER_SKELETON_AMBIENT;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return SoundEvents.WITHER_SKELETON_HURT;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return SoundEvents.WITHER_SKELETON_DEATH;
    }

    @Override
    protected SoundEvent getStepSound() {
        return SoundEvents.WITHER_SKELETON_STEP;
    }

    @Override
    protected void playStepSound(BlockPos pos, BlockState state) {
        playSound(getStepSound(), 0.3f, 0.8f);
    }
}
