package com.orijua.mitofus.feature.mob;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.entity.PartEntity;

/**
 * A piece of the coils, the neck or the tail of the {@link Cuelebre}. It takes blows and clicks for the whole serpent, and
 * never stops or pushes anybody. It is not saved, sent or ticked: the serpent lays it where {@link CuelebreBody} says.
 */
public final class CuelebrePart extends PartEntity<Cuelebre> {
    /** Coils lie over the edge of the gold, so a click on them is always one on the heap. */
    private final boolean coil;

    CuelebrePart(Cuelebre boss, boolean coil) {
        super(boss);
        this.coil = coil;
    }

    void lie(AABB box) {
        Vec3 middle = box.getCenter();
        setPosRaw(middle.x, box.minY, middle.z);
        setOldPosAndRot();
        setBoundingBox(box);
    }

    @Override
    public boolean isPickable() {
        return getParent().isAlive();
    }

    @Override
    public boolean is(Entity entity) {
        return this == entity || getParent() == entity;
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        return getParent().hurtOn(this, source, amount);
    }

    /** As a click on the head. With the head away, a neck in front of the crosshair does not stop a bow or a shield. */
    @Override
    public InteractionResult interact(Player player, InteractionHand hand) {
        return coil || getParent().canBeRobbedNow() ? getParent().interact(player, hand) : InteractionResult.PASS;
    }

    @Override
    public Component getName() {
        return getParent().getName();
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
    }
}
