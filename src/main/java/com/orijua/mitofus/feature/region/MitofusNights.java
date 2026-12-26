package com.orijua.mitofus.feature.region;

import com.orijua.mitofus.Mitofus;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;

/**
 * Counts the nights of a level: one more each time day turns into night. "Once a night" compares this number and not the
 * clock, so sleeping or {@code /time set}, which can bring the same hour back, always gives a new night after a day.
 */
public final class MitofusNights extends SavedData {
    private static final String NAME = Mitofus.MODID + "_nights";
    private static final String COUNT = "count";
    private static final String NIGHT = "night";

    private int count;
    private boolean night;

    public static MitofusNights of(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(new SavedData.Factory<>(MitofusNights::new, MitofusNights::load), NAME);
    }

    static MitofusNights load(CompoundTag tag, HolderLookup.Provider registries) {
        MitofusNights nights = new MitofusNights();
        nights.count = tag.getInt(COUNT);
        nights.night = tag.getBoolean(NIGHT);
        return nights;
    }

    /** Tells it whether it is night now. */
    public void observe(boolean isNight) {
        if (isNight != night) {
            night = isNight;
            count += isNight ? 1 : 0;
            setDirty();
        }
    }

    /** The number of this night, or of the last one by day. */
    public int count() {
        return count;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        tag.putInt(COUNT, count);
        tag.putBoolean(NIGHT, night);
        return tag;
    }
}
