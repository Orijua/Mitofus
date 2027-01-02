package com.orijua.mitofus.feature.equipment.client;

import com.orijua.mitofus.feature.equipment.DurabilityLevel;
import net.minecraft.world.entity.EquipmentSlot;
import org.jetbrains.annotations.Nullable;

import java.util.EnumMap;
import java.util.Map;
import java.util.Optional;

/**
 * Decides when the low-durability notice shows: only when a slot gets worse while it is being watched, all the slots of
 * that moment together, and never twice within {@link #GAP_MS}. What happens meanwhile is not kept for later.
 */
final class DurabilityWatch {
    static final long DURATION_MS = 2000;
    /** From the start of a notice to the start of the next. */
    static final long GAP_MS = 5000;

    /** {@code since}: milliseconds it has been on the screen. */
    record Notice(Map<EquipmentSlot, DurabilityLevel> slots, long since) {
    }

    /** What the slots had the last time; null when not watching, so the next state is taken as it is, in silence. */
    @Nullable
    private Map<EquipmentSlot, DurabilityLevel> known;
    private Map<EquipmentSlot, DurabilityLevel> noticed = Map.of();
    /** When the last notice started; null before the first. */
    @Nullable
    private Long startedAt;

    /** {@code levels}: every watched slot with its level, or null while nothing may be shown or the slots are not known yet. */
    void update(long now, @Nullable Map<EquipmentSlot, DurabilityLevel> levels) {
        if (levels == null) {
            known = null;
            noticed = Map.of();
            return;
        }
        Map<EquipmentSlot, DurabilityLevel> worse = new EnumMap<>(EquipmentSlot.class);
        if (known != null) {
            levels.forEach((slot, level) -> {
                if (level.compareTo(known.getOrDefault(slot, DurabilityLevel.NONE)) > 0) {
                    worse.put(slot, level);
                }
            });
        }
        known = new EnumMap<>(levels);
        if (!worse.isEmpty() && (startedAt == null || now - startedAt >= GAP_MS)) {
            noticed = worse;
            startedAt = now;
            return;
        }
        // The notice on the screen tells the truth of now: a slot repaired or emptied leaves it.
        Map<EquipmentSlot, DurabilityLevel> still = new EnumMap<>(EquipmentSlot.class);
        for (EquipmentSlot slot : noticed.keySet()) {
            DurabilityLevel level = levels.getOrDefault(slot, DurabilityLevel.NONE);
            if (level != DurabilityLevel.NONE) {
                still.put(slot, level);
            }
        }
        noticed = still;
    }

    Optional<Notice> notice(long now) {
        if (noticed.isEmpty() || startedAt == null || now - startedAt >= DURATION_MS) {
            return Optional.empty();
        }
        return Optional.of(new Notice(noticed, now - startedAt));
    }
}
