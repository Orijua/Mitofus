package com.orijua.mitofus.feature.trial;

import com.orijua.mitofus.feature.mob.MobLevel;
import com.orijua.mitofus.feature.mob.MobLevelService;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;

import javax.annotation.Nullable;
import java.util.Optional;
import java.util.UUID;

/**
 * The champion of a duel trial ({@link DuelTrial}): a knight called for one player, who fights only them and can be hurt only
 * by them. It leaves (vanishes) when the duel is lost, or when its duelist is gone for {@link #GIVE_UP_TICKS}.
 * The rules of the duel are in {@link DuelService}.
 */
public class DuelChampion extends PathfinderMob {
    /** Thirty seconds without its duelist near and it leaves. */
    static final int GIVE_UP_TICKS = 20 * 30;
    /** Further than this from its duelist counts as gone. */
    static final double DUEL_RANGE = 32.0;

    @Nullable
    private UUID duelist;
    @Nullable
    private ResourceLocation quest;
    private int hitsDealt;
    private int ticksAlone;

    public DuelChampion(EntityType<? extends DuelChampion> type, Level level) {
        super(type, level);
        setPersistenceRequired();
        setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.IRON_HELMET));
        setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.IRON_SWORD));
        for (EquipmentSlot slot : EquipmentSlot.values()) {
            setDropChance(slot, 0.0f);
        }
        xpReward = 0;
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Mob.createMobAttributes()
                .add(Attributes.MAX_HEALTH, 40.0)
                .add(Attributes.ATTACK_DAMAGE, 5.0)
                .add(Attributes.ARMOR, 8.0)
                .add(Attributes.KNOCKBACK_RESISTANCE, 0.3)
                .add(Attributes.FOLLOW_RANGE, DUEL_RANGE)
                .add(Attributes.MOVEMENT_SPEED, 0.3);
    }

    /** Called for {@code player} and quest {@code quest}, {@code level} as its level ({@link MobLevelService}). */
    public void callFor(ServerPlayer player, ResourceLocation quest, int level, double healthMultiplier) {
        this.duelist = player.getUUID();
        this.quest = quest;
        MobLevelService.assign(this, new MobLevel(level, false), com.orijua.mitofus.core.config.MobBalance.current());
        if (healthMultiplier != 1.0) {
            var health = getAttribute(Attributes.MAX_HEALTH);
            if (health != null) {
                health.setBaseValue(health.getBaseValue() * healthMultiplier);
            }
            setHealth(getMaxHealth());
        }
        setTarget(player);
    }

    public Optional<UUID> duelist() {
        return Optional.ofNullable(duelist);
    }

    public Optional<ResourceLocation> quest() {
        return Optional.ofNullable(quest);
    }

    public boolean isDuelOf(Player player) {
        return player.getUUID().equals(duelist);
    }

    /** One more hit landed on the duelist; @return the hits so far. */
    int landHit() {
        return ++hitsDealt;
    }

    public int hitsDealt() {
        return hitsDealt;
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(2, new MeleeAttackGoal(this, 1.2, true));
        goalSelector.addGoal(5, new LookAtPlayerGoal(this, Player.class, 8.0f));
        goalSelector.addGoal(6, new RandomLookAroundGoal(this));
    }

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        if (!(level() instanceof ServerLevel server)) {
            return;
        }
        ServerPlayer player = duelist == null ? null : server.getServer().getPlayerList().getPlayer(duelist);
        boolean near = player != null && player.isAlive() && player.level() == level() && player.distanceTo(this) <= DUEL_RANGE
                && DuelService.isRunning(player, this);
        if (near) {
            ticksAlone = 0;
            if (getTarget() != player && !player.isCreative() && !player.isSpectator()) {
                setTarget(player);
            }
        } else {
            setTarget(null);
            ticksAlone++;
        }
        if (duelist == null || ticksAlone > GIVE_UP_TICKS) {
            DuelService.leave(this, player);
        }
    }

    /** Only its duelist (or a creative player, or /kill) can hurt it. */
    @Override
    public boolean isInvulnerableTo(DamageSource source) {
        if (source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
            return false;
        }
        return !(source.getEntity() instanceof Player player && (player.isCreative() || isDuelOf(player)));
    }

    @Override
    public boolean requiresCustomPersistence() {
        return true;
    }

    @Override
    public boolean removeWhenFarAway(double distance) {
        return false;
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        if (duelist != null) {
            tag.putUUID("Duelist", duelist);
        }
        if (quest != null) {
            tag.putString("Quest", quest.toString());
        }
        tag.putInt("HitsDealt", hitsDealt);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        duelist = tag.hasUUID("Duelist") ? tag.getUUID("Duelist") : null;
        quest = tag.contains("Quest") ? ResourceLocation.tryParse(tag.getString("Quest")) : null;
        hitsDealt = tag.getInt("HitsDealt");
    }
}
