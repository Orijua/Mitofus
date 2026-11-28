package com.orijua.mitofus.feature.character;

import com.mojang.serialization.Codec;
import com.mojang.serialization.Dynamic;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;

import java.util.Optional;

/**
 * The two characters of a player. {@code live} says which world's things the player is carrying right now (empty
 * until the first settle: the player is "adopted" where they stand); {@code stored} is the snapshot of the OTHER
 * world's character. Saved with the player and kept on death, never synced.
 *
 * <p>The tag is mutable, so every way in and out copies it: nobody shares the vault's tag.
 *
 * <p>Nothing but {@link Characters#settle} moves items between the characters. The only documented exception is the
 * purchases of {@code TerminalShop}, which only add entries (gold and pieces of the offer) to the stored inventory.
 */
public record CharacterVault(Optional<WorldSide> live, Optional<CompoundTag> stored, Optional<Tag> recovery) {
    public static final CharacterVault EMPTY = new CharacterVault(Optional.empty(), Optional.empty());

    public static final Codec<CharacterVault> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            WorldSide.CODEC.optionalFieldOf("live").forGetter(CharacterVault::live),
            CompoundTag.CODEC.optionalFieldOf("stored").forGetter(CharacterVault::stored),
            Codec.PASSTHROUGH.optionalFieldOf("recovery").forGetter(vault ->
                    vault.recovery().map(tag -> new Dynamic<>(NbtOps.INSTANCE, tag)))
    ).apply(instance, (live, stored, recovery) ->
            new CharacterVault(live, stored, recovery.map(data -> data.convert(NbtOps.INSTANCE).getValue()))));

    public CharacterVault(Optional<WorldSide> live, Optional<CompoundTag> stored) {
        this(live, stored, Optional.empty());
    }

    public CharacterVault {
        stored = stored.map(CompoundTag::copy);
        recovery = recovery.map(Tag::copy);
    }

    @Override
    public Optional<CompoundTag> stored() {
        return stored.map(CompoundTag::copy);
    }

    @Override
    public Optional<Tag> recovery() {
        return recovery.map(Tag::copy);
    }

    /** An unreadable recovery record must still keep the player protected and round-trip unmodified. */
    public boolean recovering() {
        return recovery.isPresent();
    }

    public CharacterVault withStored(CompoundTag snapshot) {
        return new CharacterVault(live, Optional.of(snapshot), recovery);
    }

    Optional<CharacterRecovery> readRecovery() {
        return recovery.flatMap(tag -> CharacterRecovery.CODEC.parse(NbtOps.INSTANCE, tag).result());
    }

    CharacterVault withRecovery(CharacterRecovery record) {
        Tag tag = CharacterRecovery.CODEC.encodeStart(NbtOps.INSTANCE, record).getOrThrow();
        return new CharacterVault(live, stored, Optional.of(tag));
    }

    CharacterVault withoutRecovery() {
        return new CharacterVault(live, stored);
    }

    /** The player is carrying {@code side}'s things and {@code snapshot} holds the other world's. */
    public static CharacterVault of(WorldSide side, CompoundTag snapshot) {
        return new CharacterVault(Optional.of(side), Optional.of(snapshot));
    }

    /** First time: no swap, the things the player carries are taken as {@code side}'s. */
    public CharacterVault adopted(WorldSide side) {
        return new CharacterVault(Optional.of(side), stored, recovery);
    }
}
