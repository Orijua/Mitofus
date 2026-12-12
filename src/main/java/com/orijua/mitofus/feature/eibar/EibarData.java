package com.orijua.mitofus.feature.eibar;

import com.orijua.mitofus.Mitofus;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;

/**
 * What happened to Eibar for the whole world, saved with the overworld (data/mitofus_eibar.dat): whether Velasco's
 * smithy was rebuilt after the contest was won. Old saves may also hold "velasco_dead", which is no longer read.
 */
final class EibarData extends SavedData {
    private static final String NAME = Mitofus.MODID + "_eibar";
    private static final String SMITHY_RESTORED = "smithy_restored";

    private boolean smithyRestored;

    static EibarData get(ServerLevel overworld) {
        return overworld.getDataStorage().computeIfAbsent(new SavedData.Factory<>(EibarData::new, EibarData::load), NAME);
    }

    private static EibarData load(CompoundTag tag, HolderLookup.Provider registries) {
        EibarData data = new EibarData();
        data.smithyRestored = tag.getBoolean(SMITHY_RESTORED);
        return data;
    }

    boolean smithyRestored() {
        return smithyRestored;
    }

    void setSmithyRestored() {
        smithyRestored = true;
        setDirty();
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        tag.putBoolean(SMITHY_RESTORED, smithyRestored);
        return tag;
    }
}
