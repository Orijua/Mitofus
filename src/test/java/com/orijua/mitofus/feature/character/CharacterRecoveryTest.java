package com.orijua.mitofus.feature.character;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.StringTag;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CharacterRecoveryTest {
    @Test
    void oldSavesStillDecodeAndEncodeWithoutRecovery() {
        CompoundTag old = new CompoundTag();
        old.putString("live", "mitofus");
        old.put("stored", unreadableCharacter());

        CharacterVault vault = CharacterVault.CODEC.parse(NbtOps.INSTANCE, old).getOrThrow();

        assertFalse(vault.recovering());
        assertEquals(old, CharacterVault.CODEC.encodeStart(NbtOps.INSTANCE, vault).getOrThrow());
    }

    @Test
    void recoveryKeepsBothCopiesAndTheExactReturnLocation() {
        CompoundTag inactive = unreadableCharacter();
        CompoundTag outgoing = new CompoundTag();
        outgoing.putFloat("health", 9.0f);
        var origin = new CharacterRecovery.Origin(Level.NETHER, new Vec3(1.25, 73.0, -2.75), 120.0f, 40.0f);
        var recovery = new CharacterRecovery(Optional.of(outgoing), Optional.of(origin), true);
        CharacterVault original = CharacterVault.of(WorldSide.REAL, inactive);
        CharacterVault pending = original.withRecovery(recovery);
        outgoing.putFloat("health", 4.0f);
        inactive.remove("inventory");
        ((CompoundTag) pending.recovery().orElseThrow()).remove("outgoing");

        var encoded = CharacterVault.CODEC.encodeStart(NbtOps.INSTANCE, pending).getOrThrow();
        CharacterVault reloaded = CharacterVault.CODEC.parse(NbtOps.INSTANCE, encoded).getOrThrow();
        CharacterRecovery record = reloaded.readRecovery().orElseThrow();

        assertEquals(Optional.of(origin), record.origin());
        assertTrue(record.forcedExit());
        assertEquals(9.0f, record.outgoing().orElseThrow().getFloat("health"));
        assertEquals(unreadableCharacter(), reloaded.stored().orElseThrow());
        assertEquals(original, reloaded.withoutRecovery());
    }

    @Test
    void unreadableRecoveryRemainsPresentAndDoesNotDropEitherRawTag() {
        CompoundTag tag = new CompoundTag();
        tag.putString("live", "mitofus");
        tag.put("stored", unreadableCharacter());
        tag.put("recovery", StringTag.valueOf("unreadable"));

        CharacterVault vault = CharacterVault.CODEC.parse(NbtOps.INSTANCE, tag).getOrThrow();

        assertTrue(vault.recovering());
        assertTrue(vault.readRecovery().isEmpty());
        assertEquals(tag, CharacterVault.CODEC.encodeStart(NbtOps.INSTANCE, vault).getOrThrow());
    }

    private static CompoundTag unreadableCharacter() {
        CompoundTag raw = new CompoundTag();
        raw.putString("inventory", "unreadable");
        return raw;
    }
}
