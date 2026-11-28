package com.orijua.mitofus.feature.character;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import java.util.Optional;

/**
 * Server-only information needed to recover a character after an interrupted swap.
 * The vault's stored tag remains the inactive character. The outgoing copy is the
 * authoritative active character until settlement or rollback completes.
 */
record CharacterRecovery(Optional<CompoundTag> outgoing, Optional<Origin> origin, boolean forcedExit,
                         Optional<CompoundTag> refund, boolean requiresReview) {
    static final Codec<CharacterRecovery> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            CompoundTag.CODEC.optionalFieldOf("outgoing").forGetter(CharacterRecovery::outgoing),
            Origin.CODEC.optionalFieldOf("origin").forGetter(CharacterRecovery::origin),
            Codec.BOOL.optionalFieldOf("forced_exit", false).forGetter(CharacterRecovery::forcedExit),
            CompoundTag.CODEC.optionalFieldOf("refund").forGetter(CharacterRecovery::refund),
            Codec.BOOL.optionalFieldOf("requires_review", false).forGetter(CharacterRecovery::requiresReview)
    ).apply(instance, CharacterRecovery::new));

    CharacterRecovery {
        outgoing = outgoing.map(CompoundTag::copy);
        refund = refund.map(CompoundTag::copy);
    }

    CharacterRecovery(Optional<CompoundTag> outgoing, Optional<Origin> origin, boolean forcedExit) {
        this(outgoing, origin, forcedExit, Optional.empty(), false);
    }

    CharacterRecovery withOutgoing(CompoundTag snapshot) {
        return new CharacterRecovery(Optional.of(snapshot), origin, forcedExit, refund, requiresReview);
    }

    CharacterRecovery withForcedExit() {
        return new CharacterRecovery(outgoing, origin, true, refund, requiresReview);
    }

    CharacterRecovery withRefund(CompoundTag stack) {
        return new CharacterRecovery(outgoing, origin, forcedExit, Optional.of(stack), requiresReview);
    }

    CharacterRecovery forOperatorReview() {
        return new CharacterRecovery(outgoing, origin, forcedExit, refund, true);
    }

    @Override
    public Optional<CompoundTag> outgoing() {
        return outgoing.map(CompoundTag::copy);
    }

    @Override
    public Optional<CompoundTag> refund() {
        return refund.map(CompoundTag::copy);
    }

    record Origin(ResourceKey<Level> dimension, Vec3 position, float yaw, float pitch) {
        private static final Codec<Origin> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Level.RESOURCE_KEY_CODEC.fieldOf("dimension").forGetter(Origin::dimension),
                Vec3.CODEC.fieldOf("position").forGetter(Origin::position),
                Codec.FLOAT.fieldOf("yaw").forGetter(Origin::yaw),
                Codec.FLOAT.fieldOf("pitch").forGetter(Origin::pitch)
        ).apply(instance, Origin::new));
    }
}
