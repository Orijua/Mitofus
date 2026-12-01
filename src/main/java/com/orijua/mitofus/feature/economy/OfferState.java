package com.orijua.mitofus.feature.economy;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;

/**
 * Everything the shop tab needs, decided by the server and sent whenever it changes: what can be bought and the last
 * message.
 *
 * @param today       the server's game day
 * @param freeSlots   free main slots of the player's inventory
 * @param offer       today's offer, in position order (empty: no offer)
 * @param boughtToday the positions of the offer this player already bought today
 * @param message     the result of the last action, if any
 */
public record OfferState(long today, int freeSlots, List<OfferEntry> offer, Set<Integer> boughtToday, Optional<Component> message) {
    public static final StreamCodec<RegistryFriendlyByteBuf, OfferState> STREAM_CODEC = StreamCodec.of(OfferState::write, OfferState::read);

    private static final StreamCodec<RegistryFriendlyByteBuf, Optional<Component>> MESSAGE = ByteBufCodecs.optional(ComponentSerialization.STREAM_CODEC);

    private static void write(RegistryFriendlyByteBuf buf, OfferState state) {
        buf.writeLong(state.today);
        buf.writeVarInt(state.freeSlots);
        buf.writeVarInt(state.offer.size());
        for (OfferEntry entry : state.offer) {
            OfferEntry.STREAM_CODEC.encode(buf, entry);
        }
        buf.writeVarInt(state.boughtToday.size());
        for (int position : state.boughtToday) {
            buf.writeVarInt(position);
        }
        MESSAGE.encode(buf, state.message);
    }

    private static OfferState read(RegistryFriendlyByteBuf buf) {
        long today = buf.readLong();
        int free = buf.readVarInt();
        int offerSize = buf.readVarInt();
        if (offerSize < 0 || offerSize > OfferBought.MAX_POSITIONS) {
            throw new IllegalArgumentException("the offer has " + offerSize + " pieces");
        }
        List<OfferEntry> offer = new ArrayList<>(offerSize);
        for (int i = 0; i < offerSize; i++) {
            offer.add(OfferEntry.STREAM_CODEC.decode(buf));
        }
        int boughtSize = buf.readVarInt();
        if (boughtSize < 0 || boughtSize > OfferBought.MAX_POSITIONS) {
            throw new IllegalArgumentException("the bought set has " + boughtSize + " positions");
        }
        Set<Integer> bought = new TreeSet<>();
        for (int i = 0; i < boughtSize; i++) {
            bought.add(buf.readVarInt());
        }
        Optional<Component> message = MESSAGE.decode(buf);
        return new OfferState(today, free, List.copyOf(offer), Set.copyOf(bought), message);
    }
}
