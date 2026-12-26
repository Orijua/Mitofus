/*
 * SPDX-License-Identifier: MPL-2.0
 * Copyright (c) 2026 Orijua
 *
 * This Source Code Form is subject to the terms of the
 * Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file,
 * You can obtain one at https://mozilla.org/MPL/2.0/.
 */
package com.orijua.mitofus.feature.weapon;

import com.orijua.mitofus.Mitofus;
import com.orijua.mitofus.feature.equipment.SignatureDefinition;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.Optional;

/**
 * The in-flight look of an arrow shot by a named bow or crossbow ({@code arrow_look} in its signature JSON), e.g. the
 * Watchtower Crossbow bolt. Only the look changes: the arrow stays a vanilla arrow with its own pickup item, damage and
 * flight. The look is chosen once, at launch, from the weapon that shot it, so swapping hands afterwards changes
 * nothing. Only plain arrows get it; tipped and spectral arrows keep their vanilla look. It is kept in the arrow's
 * saved data and sent to each player who starts tracking the arrow; a client without it draws the vanilla arrow.
 */
public final class ArrowLooks {
    /** Key in the arrow's persistent data that holds the look id. */
    public static final String KEY = "mitofus.arrow_look";

    private ArrowLooks() {
    }

    public static void register(IEventBus gameBus) {
        gameBus.addListener(ArrowLooks::onStartTracking);
    }

    /** Gives {@code arrow} the look of {@code weapon}, if the weapon has one and the ammunition is a plain arrow. */
    public static void mark(AbstractArrow arrow, ItemStack weapon, ItemStack ammo) {
        if (arrow.level().isClientSide || !ammo.is(Items.ARROW)) {
            return;
        }
        SignatureDefinition.of(weapon.getItem()).flatMap(SignatureDefinition::arrowLook)
                .ifPresent(look -> arrow.getPersistentData().putString(KEY, look.toString()));
    }

    /** The look an arrow carries, on either side once the server has sent it. */
    public static Optional<ResourceLocation> of(Entity arrow) {
        String look = arrow.getPersistentData().getString(KEY);
        return look.isEmpty() ? Optional.empty() : Optional.ofNullable(ResourceLocation.tryParse(look));
    }

    private static void onStartTracking(PlayerEvent.StartTracking event) {
        if (event.getTarget() instanceof AbstractArrow arrow && event.getEntity() instanceof ServerPlayer player) {
            of(arrow).ifPresent(look -> PacketDistributor.sendToPlayer(player, new Payload(arrow.getId(), look)));
        }
    }

    /** Client side: the server says which look the arrow {@code entityId} has. Arrives after the arrow's spawn packet. */
    public static void receive(Payload payload, Player player) {
        if (player != null && player.level().getEntity(payload.entityId()) instanceof AbstractArrow arrow) {
            arrow.getPersistentData().putString(KEY, payload.look().toString());
        }
    }

    /** The look of one tracked arrow. */
    public record Payload(int entityId, ResourceLocation look) implements CustomPacketPayload {
        public static final Type<Payload> TYPE = new Type<>(Mitofus.id("arrow_look"));
        public static final StreamCodec<ByteBuf, Payload> STREAM_CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, Payload::entityId,
                ResourceLocation.STREAM_CODEC, Payload::look,
                Payload::new);

        @Override
        public Type<Payload> type() {
            return TYPE;
        }
    }
}
