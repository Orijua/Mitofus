package com.orijua.mitofus.core.save;

import com.mojang.logging.LogUtils;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.orijua.mitofus.core.registry.ModAttachments;
import net.minecraft.core.HolderLookup;
import net.minecraft.network.chat.Component;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.attachment.IAttachmentHolder;
import net.neoforged.neoforge.attachment.IAttachmentSerializer;
import org.slf4j.Logger;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Set;
import java.util.WeakHashMap;
import java.util.Map;
import java.util.function.Supplier;

/**
 * Keeps the original of every player attachment this build cannot read, or reads only in part, so a downgrade, a
 * corrupt value or a newer schema never turns it into defaults on the next save.
 *
 * <p>NeoForge skips an attachment that fails to decode and writes nothing for it afterwards. Each serializer here
 * copies the raw tag, before decoding, into the {@link ModAttachments#UNREADABLE} record when decoding fails, or when
 * encoding the decoded value gives something else (fields this build does not know). The record is saved with the
 * player. At login {@link #recover} puts the original back once this build can read it, and drops the copy only after
 * a later load shows the restored value was saved.
 */
public final class PreservedAttachments {
    private static final Logger LOGGER = LogUtils.getLogger();

    static final String RAW = "raw";
    static final String BASELINE = "baseline";
    static final String RESTORED = "restored";
    static final String CONFLICT = "conflict";
    static final String PREVIOUS_RAW = "previous_raw";
    /** Holds the saved record itself when it is not a compound: kept as it was, and it blocks the character. */
    static final String INVALID_RECORD = "_invalid_record";

    private static final Map<String, Tracked<?>> TRACKED = new HashMap<>();
    /**
     * Restorations done by this login of this player (a new object on every login, even with the same UUID): their saved
     * copy is confirmed by a later login, never by the one that restored them.
     */
    private static final Map<ServerPlayer, Set<String>> RESTORED_THIS_LOGIN = new WeakHashMap<>();

    private record Tracked<T>(Supplier<AttachmentType<T>> type, Codec<T> codec, Supplier<T> defaultValue) {
        Tag encode(T value, HolderLookup.Provider provider) {
            return codec.encodeStart(provider.createSerializationContext(NbtOps.INSTANCE), value).getOrThrow();
        }
    }

    private PreservedAttachments() {
    }

    /** Serializer for {@code name}: the same codec the engine would use, plus the copy of what it cannot keep. */
    public static <T> IAttachmentSerializer<Tag, T> serializer(String name, Codec<T> codec) {
        return new IAttachmentSerializer<>() {
            @Override
            public T read(IAttachmentHolder holder, Tag tag, HolderLookup.Provider provider) {
                var ops = provider.createSerializationContext(NbtOps.INSTANCE);
                DataResult<T> parsed = codec.parse(ops, tag);
                if (parsed.isError()) {
                    capture(holder, name, tag, null);
                    throw new IllegalStateException("Cannot read " + name + ": " + parsed.error().orElseThrow().message());
                }
                T value = parsed.getOrThrow();
                Tag back = codec.encodeStart(ops, value).result().orElse(null);
                if (back == null) {
                    // A value that decodes but cannot be encoded again would be lost on the next save: keep the original.
                    capture(holder, name, tag, null);
                } else if (!NbtUtils.compareNbt(tag, back, false)) {
                    // Something the codec does not hold: the original has more than the value re-encodes to.
                    capture(holder, name, tag, back);
                }
                return value;
            }

            @Override
            public Tag write(T attachment, HolderLookup.Provider provider) {
                return codec.encodeStart(provider.createSerializationContext(NbtOps.INSTANCE), attachment).getOrThrow();
            }
        };
    }

    /** The record's own serializer: merges what was captured earlier in the same load with what the file holds. */
    public static IAttachmentSerializer<Tag, CompoundTag> recordSerializer() {
        return new IAttachmentSerializer<>() {
            @Override
            public CompoundTag read(IAttachmentHolder holder, Tag tag, HolderLookup.Provider provider) {
                CompoundTag merged = new CompoundTag();
                if (tag instanceof CompoundTag file) {
                    merged = file.copy();
                } else {
                    // Never replaced by an empty record: the unreadable one stays, and the character stays protected.
                    merged.put(INVALID_RECORD, tag.copy());
                    LOGGER.error("The record of unreadable attachments is not a compound; it is kept as it is");
                }
                CompoundTag captured = holder.getExistingDataOrNull(ModAttachments.UNREADABLE.get());
                if (captured != null) {
                    for (String key : captured.getAllKeys()) {
                        if (!merged.contains(key)) {
                            merged.put(key, captured.get(key).copy());
                        } else if (merged.get(key) instanceof CompoundTag filed && filed.getBoolean(RESTORED)
                                && captured.get(key) instanceof CompoundTag fresh) {
                            // The attachment was read before the record: its capture of a restored value reopens the copy.
                            CompoundTag reopened = fresh.copy();
                            if (filed.contains(RAW)) {
                                reopened.put(PREVIOUS_RAW, filed.get(RAW).copy());
                            }
                            merged.put(key, reopened);
                        }
                    }
                }
                return merged;
            }

            @Override
            public Tag write(CompoundTag attachment, HolderLookup.Provider provider) {
                return attachment.isEmpty() ? null : attachment.copy();
            }
        };
    }

    public static <T> void track(String name, Supplier<AttachmentType<T>> type, Codec<T> codec, Supplier<T> defaultValue) {
        TRACKED.put(name, new Tracked<>(type, codec, defaultValue));
    }

    private static void capture(IAttachmentHolder holder, String name, Tag raw, Tag baseline) {
        CompoundTag record = holder.getExistingDataOrNull(ModAttachments.UNREADABLE.get());
        record = record == null ? new CompoundTag() : record.copy();
        if (record.contains(name)) {
            CompoundTag old = record.getCompound(name);
            if (old.getBoolean(RESTORED)) {
                // The value restored earlier is unreadable or only partly understood again (a second downgrade). The
                // file now holds the latest data, so it becomes the original and the earlier original is kept beside it.
                CompoundTag reopened = new CompoundTag();
                reopened.put(RAW, raw.copy());
                if (baseline != null) {
                    reopened.put(BASELINE, baseline.copy());
                }
                if (old.contains(RAW)) {
                    reopened.put(PREVIOUS_RAW, old.get(RAW).copy());
                }
                record.put(name, reopened);
                holder.setData(ModAttachments.UNREADABLE.get(), record);
                LOGGER.error("The restored attachment {} cannot be fully read again; its copy is reopened", name);
            }
            // Otherwise the oldest original wins: a re-encoded copy of an earlier load is never the better one.
            return;
        }
        CompoundTag entry = new CompoundTag();
        entry.put(RAW, raw.copy());
        if (baseline != null) {
            entry.put(BASELINE, baseline.copy());
        }
        record.put(name, entry);
        holder.setData(ModAttachments.UNREADABLE.get(), record);
        LOGGER.error("Kept a copy of the saved attachment {}: {} (the original stays in the player file)", name,
                baseline == null ? "this build cannot read it" : "this build reads only part of it");
    }

    /** What is still unresolved (the original has not come back yet). */
    public static boolean unresolved(ServerPlayer player, String name) {
        CompoundTag record = player.getExistingDataOrNull(ModAttachments.UNREADABLE.get());
        if (record == null || !record.contains(name)) {
            return false;
        }
        return !record.getCompound(name).getBoolean(RESTORED);
    }

    /**
     * Whether the original of {@code name} is still waiting to come back. Operations that read or change that
     * attachment are paused meanwhile (and the player is told once), so nothing is spent from, added to or duplicated
     * beside a value that is not the real one.
     */
    public static boolean blocked(ServerPlayer player, String name) {
        if (!unresolved(player, name)) {
            return false;
        }
        player.displayClientMessage(Component.translatable("message.mitofus.save.blocked"), true);
        return true;
    }

    /** Operations that move belongings between the characters are refused when this build cannot read them safely. */
    public static boolean blocksCharacter(ServerPlayer player) {
        CompoundTag record = player.getExistingDataOrNull(ModAttachments.UNREADABLE.get());
        return unresolved(player, "character_vault")
                // An unreadable stamp is not "version 1": nothing is migrated or adopted until it is understood.
                || unresolved(player, "save_version")
                || record != null && record.contains(INVALID_RECORD)
                || player.getData(ModAttachments.SAVE_VERSION.get()) > SaveMigrations.CURRENT;
    }

    /** At login: restores the originals that can be read now, and drops those whose restoration has been saved. */
    public static void recover(ServerPlayer player) {
        CompoundTag record = player.getExistingDataOrNull(ModAttachments.UNREADABLE.get());
        if (record == null || record.isEmpty()) {
            return;
        }
        CompoundTag next = record.copy();
        var provider = player.registryAccess();
        for (String name : record.getAllKeys()) {
            if (record.get(name) instanceof CompoundTag entry) {
                try {
                    recoverOne(player, provider, next, name, entry);
                } catch (RuntimeException e) {
                    // One attachment that fails to recover must not stop the others, nor the login: its copy stays as it is.
                    LOGGER.error("Could not recover the attachment {} of {}; its copy is kept", name,
                            player.getGameProfile().getName(), e);
                    next.put(name, entry.copy());
                }
            }
        }
        if (!next.equals(record)) {
            player.setData(ModAttachments.UNREADABLE.get(), next);
        }
    }

    private static boolean restoredThisLogin(ServerPlayer player, String name) {
        synchronized (RESTORED_THIS_LOGIN) {
            Set<String> names = RESTORED_THIS_LOGIN.get(player);
            return names != null && names.contains(name);
        }
    }

    private static <T> void recoverOne(ServerPlayer player, HolderLookup.Provider provider, CompoundTag next,
                                       String name, CompoundTag entry) {
        if (!entry.contains(RAW)) {
            LOGGER.error("The copy of {} for {} has no original; it is kept as it is", name, player.getGameProfile().getName());
            return;
        }
        @SuppressWarnings("unchecked")
        Tracked<T> tracked = (Tracked<T>) TRACKED.get(name);
        if (tracked == null) {
            return;
        }
        AttachmentType<T> type = tracked.type().get();
        boolean has = player.hasData(type);
        if (entry.getBoolean(RESTORED)) {
            // Only a later login can confirm it: in the session that restored it, nothing has been saved and read back yet.
            if (has && !restoredThisLogin(player, name)) {
                // The restored value came back from the saved file: the copy has done its job.
                next.remove(name);
                LOGGER.info("The attachment {} of {} was restored and saved; its copy is dropped", name, player.getGameProfile().getName());
            }
            return;
        }
        DataResult<T> parsed = tracked.codec().parse(provider.createSerializationContext(NbtOps.INSTANCE), entry.get(RAW));
        if (parsed.isError() || !NbtUtils.compareNbt(entry.get(RAW), tracked.encode(parsed.getOrThrow(), provider), false)) {
            // Still unreadable, or still only partly understood: the original stays as it is.
            return;
        }
        boolean untouched = entry.contains(BASELINE)
                ? has && tracked.encode(player.getData(type), provider).equals(entry.get(BASELINE))
                // Never saved while unreadable: absent, or the default a read created in the meantime.
                : !has || tracked.encode(player.getData(type), provider).equals(tracked.encode(tracked.defaultValue().get(), provider));
        CompoundTag updated = entry.copy();
        if (untouched) {
            player.setData(type, parsed.getOrThrow());
            updated.putBoolean(RESTORED, true);
            synchronized (RESTORED_THIS_LOGIN) {
                RESTORED_THIS_LOGIN.computeIfAbsent(player, ignored -> new HashSet<>()).add(name);
            }
            updated.remove(CONFLICT);
            LOGGER.info("Restored the original {} of {}", name, player.getGameProfile().getName());
        } else {
            updated.putBoolean(CONFLICT, true);
            LOGGER.warn("The original {} of {} changed since it was kept: both versions stay saved for review", name,
                    player.getGameProfile().getName());
        }
        next.put(name, updated);
    }
}
