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
import net.minecraft.world.entity.Entity;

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
 * @param flags   bit 0: a hit event (it sounds on the target); bit 1: that hit killed the target; bit 2: its marks move with
 *                the target; other bits reserved
 * @param level   strength step, such as the skill level, capped at 255
 * @param target  entity ID the cue follows, for a {@code text} layer or {@link #FLAG_CARRIED}, or leans; {@link #NO_TARGET} for every other event
 */
public record VfxPayload(ResourceLocation cue, int source, double x, double y, double z, float yaw, float pitch,
                         float reach, float arc, byte palette, byte flags, byte level, int target) implements CustomPacketPayload {
    public static final byte FLAG_HIT = 1;
    public static final byte FLAG_KILL = 2;
    /** The marks that stay in place (the impact flash, the matchup chevrons) move with the target instead. */
    public static final byte FLAG_CARRIED = 4;
    /** No entity has this ID: they count from 1. */
    public static final int NO_TARGET = 0;
    public static final Type<VfxPayload> TYPE = new Type<>(Mitofus.id("vfx"));
    public static final StreamCodec<FriendlyByteBuf, VfxPayload> STREAM_CODEC = StreamCodec.of(VfxPayload::write, VfxPayload::read);

    /** An event that follows no target. */
    public VfxPayload(ResourceLocation cue, int source, double x, double y, double z, float yaw, float pitch,
                      float reach, float arc, byte palette, byte flags, byte level) {
        this(cue, source, x, y, z, yaw, pitch, reach, arc, palette, flags, level, NO_TARGET);
    }

    public VfxPayload following(Entity entity) {
        return new VfxPayload(cue, source, x, y, z, yaw, pitch, reach, arc, palette, flags, level, entity.getId());
    }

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
        buf.writeVarInt(payload.target);
    }

    private static VfxPayload read(FriendlyByteBuf buf) {
        return new VfxPayload(buf.readResourceLocation(), buf.readVarInt(), buf.readDouble(), buf.readDouble(), buf.readDouble(),
                buf.readFloat(), buf.readFloat(), buf.readFloat(), buf.readFloat(), buf.readByte(), buf.readByte(), buf.readByte(),
                buf.readVarInt());
    }

    @Override
    public Type<VfxPayload> type() {
        return TYPE;
    }
}
