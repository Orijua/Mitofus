package com.orijua.mitofus.core.network;

import com.orijua.mitofus.Mitofus;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** Server → client: the skill and passive definitions as they are after a {@code /reload} (see ReloadableDefinitions). */
public record DefinitionsReloadPayload(CompoundTag definitions) implements CustomPacketPayload {
    public static final Type<DefinitionsReloadPayload> TYPE = new Type<>(Mitofus.id("definitions_reload"));
    public static final StreamCodec<RegistryFriendlyByteBuf, DefinitionsReloadPayload> STREAM_CODEC =
            ByteBufCodecs.TRUSTED_COMPOUND_TAG.map(DefinitionsReloadPayload::new, DefinitionsReloadPayload::definitions).cast();

    @Override
    public Type<DefinitionsReloadPayload> type() {
        return TYPE;
    }
}
