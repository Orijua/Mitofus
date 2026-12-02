package com.orijua.mitofus.feature.vrhelmet;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;

import java.util.Optional;

/**
 * What the server remembers of a player's trips through the helmet: the spot in the real world they step back to
 * ({@code exit}, set while they are in Mitofus) and where they last left Mitofus. Saved with the player, never synced.
 * Older saves carry extra fields (body, yaw); they are ignored.
 */
public record VrHelmetState(Optional<GlobalPos> exit, Optional<BlockPos> lastSave) {
    public static final VrHelmetState EMPTY = new VrHelmetState(Optional.empty(), Optional.empty());

    public static final Codec<VrHelmetState> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            GlobalPos.CODEC.optionalFieldOf("exit").forGetter(VrHelmetState::exit),
            BlockPos.CODEC.optionalFieldOf("last_save").forGetter(VrHelmetState::lastSave)
    ).apply(instance, VrHelmetState::new));

    /** The player entered Mitofus from {@code exit}. */
    public VrHelmetState entered(GlobalPos exit) {
        return new VrHelmetState(Optional.of(exit), lastSave);
    }

    /** The player left Mitofus at {@code at}: that is where the next trip in starts. */
    public VrHelmetState left(BlockPos at) {
        return new VrHelmetState(Optional.empty(), Optional.of(at));
    }
}
