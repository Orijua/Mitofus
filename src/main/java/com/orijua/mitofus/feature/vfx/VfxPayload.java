/*
 * SPDX-License-Identifier: MPL-2.0
 * Copyright (c) 2026 Orijua
 *
 * This Source Code Form is subject to the terms of the
 * Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file,
 * You can obtain one at https://mozilla.org/MPL/2.0/.
 */

package com.orijua.mitofus.feature.vfx;

import com.orijua.mitofus.Mitofus;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/**
 * One visual event, server to client: which cue to play and the real parameters of the action it shows. The client builds
 * the particles and sounds from it; nothing here changes gameplay.
 *
 * @param cue     the cue ID
 * @param source  entity ID of whoever acted (the caster), so the client can tell own effects from other players'
 * @param x       where the action happened: the caster's eyes at the cast, or the target's centre for a hit. The position
 *                is a double, as in vanilla position packets: a float only tells whole blocks apart far from the world origin
 * @param yaw     direction the hit test used, in Minecraft degrees
 * @param reach   real reach in blocks (0 when it has none)
 * @param arc     real cone in degrees (0 when it has none)
 * @param palette {@link VfxPalette} index of the element, 0 = steel
 * @param flags   bit 0: a hit event (it sounds on the target); other bits reserved
 * @param level   strength step, such as the skill level, capped at 255
 */
public record VfxPayload(ResourceLocation cue, int source, double x, double y, double z, float yaw, float pitch,
                         float reach, float arc, byte palette, byte flags, byte level) implements CustomPacketPayload {
    public static final byte FLAG_HIT = 1;
    public static final Type<VfxPayload> TYPE = new Type<>(Mitofus.id("vfx"));
    public static final StreamCodec<FriendlyByteBuf, VfxPayload> STREAM_CODEC = StreamCodec.of(VfxPayload::write, VfxPayload::read);

    private static void write(FriendlyByteBuf buf, VfxPayload payload) {
        buf.writeResourceLocation(payload.cue);
        buf.writeVarInt(payload.source);
        buf.writeDouble(payload.x);
        buf.writeDouble(payload.y);
        buf.writeDouble(payload.z);
        buf.writeFloat(payload.yaw);
        buf.writeFloat(payload.pitch);
        buf.writeFloat(payload.reach);
        buf.writeFloat(payload.arc);
        buf.writeByte(payload.palette);
        buf.writeByte(payload.flags);
        buf.writeByte(payload.level);
    }

    private static VfxPayload read(FriendlyByteBuf buf) {
        return new VfxPayload(buf.readResourceLocation(), buf.readVarInt(), buf.readDouble(), buf.readDouble(), buf.readDouble(),
                buf.readFloat(), buf.readFloat(), buf.readFloat(), buf.readFloat(), buf.readByte(), buf.readByte(), buf.readByte());
    }

    @Override
    public Type<VfxPayload> type() {
        return TYPE;
    }
}
