package com.orijua.mitofus.feature.training;

import com.orijua.mitofus.core.config.TrainingBalance;
import com.orijua.mitofus.core.registry.ModItems;
import com.orijua.mitofus.feature.effect.ProjectileElement;
import net.minecraft.core.Holder;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.phys.Vec3;

import javax.annotation.Nullable;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * A straw figure to measure blows on. It is a living creature so that weapons, arrows, skills and statuses reach it through the
 * ordinary combat code, but not a {@code Mob}: it has no AI, target, level or loot. Its health never drops, so nothing can kill
 * it and no kill is ever credited.
 * <p>
 * It only takes damage that can be traced to the player it belongs to (anyone, one at a time, for a dummy with no owner):
 * their own blows and projectiles, the statuses they put on it and the fire their blows lit. Everything else is refused, so it
 * can neither be broken nor confuse a measurement. {@link TrainingRounds} keeps the rounds; nothing about them is saved.
 */
public class TrainingDummy extends LivingEntity {
    private static final EntityDataAccessor<String> PROFILE = SynchedEntityData.defineId(TrainingDummy.class, EntityDataSerializers.STRING);
    private static final String OWNER_TAG = "MitofusOwner";
    private static final String PROFILE_TAG = "MitofusProfile";
    /** Harmful effects that would make creatures or blocks out of the dummy. */
    private static final Set<Holder<MobEffect>> SPAWNING_EFFECTS = Set.of(MobEffects.INFESTED, MobEffects.OOZING, MobEffects.WEAVING);

    /** The blow being resolved now. */
    static final class Blow {
        final ServerPlayer player;
        /** A tick of a status or of fire, not a hit. */
        final boolean overTime;
        final Optional<ResourceLocation> element;
        /** The weapon that fired it, empty when it was not shot or is not known. */
        final ItemStack shotFrom;
        /** What its player fought with when a skill shot it; empty for any other blow. */
        final Optional<Loadout> launchedWith;
        boolean critical;

        private Blow(ServerPlayer player, boolean overTime, Optional<ResourceLocation> element, ItemStack shotFrom, Optional<Loadout> launchedWith,
                     boolean critical) {
            this.player = player;
            this.overTime = overTime;
            this.element = element;
            this.shotFrom = shotFrom;
            this.launchedWith = launchedWith;
            this.critical = critical;
        }
    }

    /**
     * The blow as the combat code sees it. Once the damage is in, it no longer names its attacker, so vanilla gives them no
     * kill credit and no "hurt an entity" advancement for hitting straw.
     */
    private static final class TrainingDamage extends DamageSource {
        private boolean dealt;

        private TrainingDamage(DamageSource source) {
            super(source.typeHolder(), source.getDirectEntity(), source.getEntity(), source.sourcePositionRaw());
        }

        @Override
        public @Nullable Entity getEntity() {
            return dealt ? null : super.getEntity();
        }
    }

    private @Nullable UUID owner;
    /** The profile whose numbers are on the attributes now. */
    private @Nullable TrainingBalance.Profile applied;

    // The rest only lives while the dummy is loaded.
    private @Nullable Blow blow;
    private Optional<ResourceLocation> nextElement = Optional.empty();
    private @Nullable UUID critical;
    private long criticalAt = -1;
    /** Whose statuses and fire are on the dummy. */
    private @Nullable UUID afflictedBy;
    private boolean tickingEffects;
    private long litAt = -1;
    private long hitAt = -1;
    private boolean fireIsTheirs;
    /** Shots launched before this game time do nothing to the dummy. */
    private long readySince;
    /** Who has finished a round here and has not asked for another. */
    private @Nullable UUID finishedBy;

    public TrainingDummy(EntityType<? extends TrainingDummy> type, Level level) {
        super(type, level);
        if (!level.isClientSide) {
            applyProfile();
        }
    }

    public static AttributeSupplier.Builder createAttributes() {
        return LivingEntity.createLivingAttributes()
                .add(Attributes.MAX_HEALTH, 100.0)
                .add(Attributes.KNOCKBACK_RESISTANCE, 1.0)
                .add(Attributes.EXPLOSION_KNOCKBACK_RESISTANCE, 1.0);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(PROFILE, "");
    }

    // ---- whose it is and what it stands in for

    public Optional<UUID> owner() {
        return Optional.ofNullable(owner);
    }

    public void setOwner(@Nullable UUID owner) {
        this.owner = owner;
    }

    public TrainingBalance.Profile profile() {
        return TrainingBalance.current().profile(entityData.get(PROFILE));
    }

    public void setProfile(TrainingBalance.Profile profile) {
        entityData.set(PROFILE, profile.id());
        applyProfile();
    }

    /** Puts the numbers of the profile on the attributes; a round measured against the old numbers is dropped. */
    private void applyProfile() {
        TrainingBalance.Profile now = profile();
        if (now.equals(applied)) {
            return;
        }
        applied = now;
        base(Attributes.ARMOR, now.armor());
        base(Attributes.ARMOR_TOUGHNESS, now.armorToughness());
        ready();
    }

    private void base(Holder<Attribute> attribute, double value) {
        getAttribute(attribute).setBaseValue(value);
    }

    /** Whether {@code player}'s blows land on this dummy. */
    public boolean canTrain(Player player) {
        if (owner != null) {
            return owner.equals(player.getUUID());
        }
        return TrainingRounds.participant(this).map(player.getUUID()::equals).orElse(true);
    }

    private boolean manages(Player player) {
        return owner != null ? owner.equals(player.getUUID()) : player.hasPermissions(2);
    }

    // ---- rounds

    /** Drops the round in progress, if any, and everything left on the dummy: the next blow starts a new one. */
    public void ready() {
        TrainingRounds.cancel(this);
        settle();
        finishedBy = null;
    }

    /** The round is over: blows land unmeasured until its player asks for another. */
    void finished(UUID player) {
        settle();
        finishedBy = player;
    }

    boolean awaitsRetry(UUID player) {
        return player.equals(finishedBy);
    }

    /** Takes the statuses and the fire off and shuts out the shots already in the air. */
    private void settle() {
        if (!level().isClientSide) {
            removeAllEffects();
        }
        setRemainingFireTicks(0);
        fireIsTheirs = false;
        afflictedBy = null;
        readySince = level().getGameTime();
    }

    // ---- what the combat code says about the blow

    /** The next blow on {@code target} carries {@code element} (an area skill). */
    public static void element(LivingEntity target, Optional<ResourceLocation> element) {
        if (target instanceof TrainingDummy dummy) {
            dummy.nextElement = element;
        }
    }

    /** The blow being dealt to {@code target} rolled a Mitofus critical hit. */
    public static void critical(LivingEntity target) {
        if (target instanceof TrainingDummy dummy && dummy.blow != null) {
            dummy.blow.critical = true;
        }
    }

    /** Vanilla decided whether {@code player}'s melee blow, about to land in this same tick, is a critical one. */
    void meleeCritical(Player player, boolean isCritical) {
        critical = isCritical ? player.getUUID() : null;
        criticalAt = level().getGameTime();
    }

    // ---- damage

    @Override
    public boolean hurt(DamageSource source, float amount) {
        Optional<ResourceLocation> element = nextElement;
        nextElement = Optional.empty();
        if (level().isClientSide || isRemoved()) {
            return false;
        }
        TrainingTargets.reachedDummy(source);
        Blow next = blowOf(source, element);
        if (next == null) {
            return false;
        }
        Blow before = blow; // a blow may cause another before it ends (the Mirror Arrow's double)
        blow = next;
        try {
            return super.hurt(next.overTime ? source : new TrainingDamage(source), amount);
        } finally {
            blow = before;
        }
    }

    /** Whose blow this is and how it came, or null when it is nobody's who may train here. */
    private @Nullable Blow blowOf(DamageSource source, Optional<ResourceLocation> element) {
        if (source.getEntity() == null) {
            boolean theirs = tickingEffects || source.is(DamageTypes.ON_FIRE) && fireIsTheirs;
            ServerPlayer player = theirs && afflictedBy != null && level().getPlayerByUUID(afflictedBy) instanceof ServerPlayer found ? found
                    : TrainingRounds.player(this).filter(p -> theirs && p.getUUID().equals(afflictedBy)).orElse(null);
            return player == null ? null : new Blow(player, true, Optional.empty(), ItemStack.EMPTY, Optional.empty(), false);
        }
        if (!(source.getEntity() instanceof ServerPlayer player) || !canTrain(player)) {
            return null;
        }
        Entity direct = source.getDirectEntity();
        boolean own = direct == player;
        if (!own && direct != null && Shots.before(readySince, direct)) {
            return null;
        }
        boolean crit = own && source.is(DamageTypes.PLAYER_ATTACK) && player.getUUID().equals(critical) && criticalAt == level().getGameTime();
        if (own) {
            critical = null;
        }
        ItemStack shotFrom = ItemStack.EMPTY;
        if (direct instanceof AbstractArrow arrow) {
            crit = arrow.isCritArrow();
            shotFrom = arrow.getWeaponItem() == null ? ItemStack.EMPTY : arrow.getWeaponItem();
        }
        return new Blow(player, false, element.or(() -> ProjectileElement.of(direct)), shotFrom, TrainingTargets.launchedWith(direct), crit);
    }

    @Override
    protected void actuallyHurt(DamageSource source, float amount) {
        super.actuallyHurt(source, amount);
        float dealt = damageContainers.peek().getNewDamage();
        if (source instanceof TrainingDamage training) {
            training.dealt = true;
        }
        if (blow == null || dealt <= 0) {
            return;
        }
        if (!blow.overTime) {
            afflictedBy(blow.player);
            hitAt = level().getGameTime();
            if (litAt == hitAt) {
                fireIsTheirs = true; // a flaming arrow lights it just before it hits
            }
        }
        TrainingHitPayload.send(this, blow, dealt);
        TrainingRounds.record(this, blow, dealt);
    }

    /** What is on the dummy belongs to one player: another one's first blow clears it. */
    private void afflictedBy(ServerPlayer player) {
        if (afflictedBy != null && !afflictedBy.equals(player.getUUID())) {
            removeAllEffects();
            clearFire();
        }
        afflictedBy = player.getUUID();
    }

    /** Straw does not tire: whatever is taken off is back at once, so it is never dying. */
    @Override
    public void setHealth(float health) {
        super.setHealth(getMaxHealth());
    }

    @Override
    public void setRemainingFireTicks(int ticks) {
        if (ticks > getRemainingFireTicks()) {
            if (!level().isClientSide && Shots.actingBefore(readySince)) {
                return; // a flaming arrow from before
            }
            // Fire does not say who lit it: it is the player's when one of their blows lands in the same tick.
            litAt = level().getGameTime();
            fireIsTheirs = litAt == hitAt;
        }
        super.setRemainingFireTicks(ticks);
    }

    @Override
    public void tick() {
        super.tick();
        if (!level().isClientSide && !isRemoved()) {
            applyProfile(); // a /reload may have changed the numbers
            TrainingRounds.tick(this);
        }
    }

    // ---- statuses

    @Override
    public boolean canBeAffected(MobEffectInstance effect) {
        return effect.getEffect().value().getCategory() == MobEffectCategory.HARMFUL && !SPAWNING_EFFECTS.contains(effect.getEffect())
                && super.canBeAffected(effect);
    }

    /**
     * Only the statuses of a player who may train here take hold. The source is kept here and not passed on: a status put on
     * straw is not a contribution to a fight.
     */
    @Override
    public boolean addEffect(MobEffectInstance effect, @Nullable Entity source) {
        if (level().isClientSide || !(source instanceof ServerPlayer player) || !canTrain(player) || Shots.actingBefore(readySince)) {
            return false;
        }
        afflictedBy(player);
        return super.addEffect(effect, null);
    }

    @Override
    protected void tickEffects() {
        tickingEffects = true;
        try {
            super.tickEffects();
        } finally {
            tickingEffects = false;
        }
    }

    // ---- hands

    /**
     * Empty hand: start over if a round is running or finished, else the next profile. Sneaking with an empty hand picks the
     * dummy up; sneaking with a weapon starts over without putting it away. Items with a use of their own (a bow, a shield)
     * keep it.
     */
    @Override
    public InteractionResult interact(Player player, InteractionHand hand) {
        ItemStack held = player.getItemInHand(hand);
        boolean mine = manages(player);
        if (held.is(Items.NAME_TAG)) {
            return mine || level().isClientSide ? InteractionResult.PASS : InteractionResult.FAIL;
        }
        if (hand != InteractionHand.MAIN_HAND || !held.isEmpty() && (!player.isSecondaryUseActive() || held.getUseAnimation() != UseAnim.NONE)) {
            return InteractionResult.PASS;
        }
        if (!(player instanceof ServerPlayer server)) {
            return InteractionResult.SUCCESS;
        }
        boolean training = TrainingRounds.participant(this).map(player.getUUID()::equals).orElse(false) || awaitsRetry(player.getUUID());
        if (!mine && !training) {
            tell(server, Component.translatable("message.mitofus.training.not_yours"));
        } else if (held.isEmpty() && player.isSecondaryUseActive() && mine) {
            recover(server);
        } else if (training || !held.isEmpty()) {
            ready();
            tell(server, Component.translatable("message.mitofus.training.ready", profile().name()));
        } else {
            setProfile(TrainingBalance.current().after(entityData.get(PROFILE)));
            tell(server, Component.translatable("message.mitofus.training.profile", profile().name()));
        }
        return InteractionResult.CONSUME;
    }

    /** Back into the bag of its owner, once. */
    private void recover(ServerPlayer player) {
        if (isRemoved() || !player.mayBuild()) {
            return;
        }
        discard();
        ItemStack item = new ItemStack(ModItems.TRAINING_DUMMY.get());
        if (!player.getInventory().add(item)) {
            player.drop(item, false);
        }
        playSound(SoundEvents.ARMOR_STAND_BREAK, 0.75f, 0.8f);
    }

    static void tell(ServerPlayer player, Component message) {
        player.displayClientMessage(message, true);
    }

    // ---- it stays where it was put

    @Override
    public void travel(Vec3 input) {
        setDeltaMovement(0, Math.min(0, getDeltaMovement().y), 0); // it falls if the ground goes, nothing else moves it
        super.travel(Vec3.ZERO);
    }

    @Override
    public void move(MoverType type, Vec3 movement) {
        if (type == MoverType.SELF) {
            super.move(type, movement);
        }
    }

    @Override
    public PushReaction getPistonPushReaction() {
        return PushReaction.IGNORE;
    }

    @Override
    public void knockback(double strength, double x, double z) {
    }

    @Override
    public void push(double x, double y, double z) {
    }

    @Override
    public void push(Entity entity) {
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    protected void doPush(Entity entity) {
    }

    @Override
    protected void pushEntities() {
    }

    @Override
    public boolean isPushedByFluid() {
        return false;
    }

    @Override
    public boolean startRiding(Entity vehicle, boolean force) {
        return false;
    }

    @Override
    public boolean canUsePortal(boolean allowPassengers) {
        return false;
    }

    /** Mobs do not pick it as a target; players still hit it. */
    @Override
    public boolean attackable() {
        return false;
    }

    // ---- leaving the world

    @Override
    public void die(DamageSource source) {
        discard(); // never by a blow; whatever forces it leaves no death behind
    }

    @Override
    public void kill() {
        discard();
    }

    @Override
    protected void onBelowWorld() {
        discard();
    }

    @Override
    public void onRemovedFromLevel() {
        if (!level().isClientSide) {
            TrainingRounds.cancel(this); // picked up, unloaded or gone
        }
        super.onRemovedFromLevel();
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.remove("active_effects");
        if (owner != null) {
            tag.putUUID(OWNER_TAG, owner);
        }
        tag.putString(PROFILE_TAG, entityData.get(PROFILE));
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        CompoundTag clean = tag.copy();
        clean.remove("active_effects"); // whose they were is not known any more
        super.readAdditionalSaveData(clean);
        super.setRemainingFireTicks(0);
        owner = tag.hasUUID(OWNER_TAG) ? tag.getUUID(OWNER_TAG) : null;
        entityData.set(PROFILE, tag.getString(PROFILE_TAG));
        applied = null;
        applyProfile();
    }

    // ---- the rest of a living creature

    @Override
    public Iterable<ItemStack> getArmorSlots() {
        return List.of();
    }

    @Override
    public ItemStack getItemBySlot(EquipmentSlot slot) {
        return ItemStack.EMPTY;
    }

    @Override
    public void setItemSlot(EquipmentSlot slot, ItemStack stack) {
    }

    @Override
    public HumanoidArm getMainArm() {
        return HumanoidArm.RIGHT;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return SoundEvents.ARMOR_STAND_HIT;
    }

    @Override
    public ItemStack getPickResult() {
        return new ItemStack(ModItems.TRAINING_DUMMY.get());
    }
}
