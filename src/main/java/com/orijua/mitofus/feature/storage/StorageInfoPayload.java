package com.orijua.mitofus.feature.storage;

import com.orijua.mitofus.Mitofus;
import com.orijua.mitofus.feature.dialogue.DialogueDefinition;
import com.orijua.mitofus.feature.economy.Wallet;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.world.entity.player.Player;

import java.util.EnumSet;
import java.util.Set;

/**
 * Server → client: what the storekeeper's window shows. {@code rows} is 0 until the storage is bought, {@code usedSlots} the
 * slots with something in them, {@code openCost} what buying it costs and {@code nextRowCost} what one more row costs
 * (-1 at the most). The costs come from the server, so they are the ones that will be charged.
 */
public record StorageInfoPayload(int npc, int rows, int usedSlots, long openCost, long nextRowCost) implements CustomPacketPayload {
    public static final Type<StorageInfoPayload> TYPE = new Type<>(Mitofus.id("storage_info"));
    public static final StreamCodec<RegistryFriendlyByteBuf, StorageInfoPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, StorageInfoPayload::npc,
            ByteBufCodecs.VAR_INT, StorageInfoPayload::rows,
            ByteBufCodecs.VAR_INT, StorageInfoPayload::usedSlots,
            ByteBufCodecs.VAR_LONG, StorageInfoPayload::openCost,
            ByteBufCodecs.VAR_LONG, StorageInfoPayload::nextRowCost,
            StorageInfoPayload::new);

    public int slots() {
        return rows * StorageRules.SLOTS_PER_ROW;
    }

    public int freeSlots() {
        return Math.max(0, slots() - usedSlots);
    }

    /** What the window offers to buy now: the storage itself, one more row, or nothing (-1) at the most. */
    public long offeredCost() {
        return rows > 0 ? nextRowCost : openCost;
    }

    /** The service facts the storekeeper's line may follow (#457): only a purchase this window offers that {@code player} cannot pay. */
    public Set<DialogueDefinition.When> dialogueFacts(Player player) {
        Set<DialogueDefinition.When> facts = EnumSet.noneOf(DialogueDefinition.When.class);
        if (offeredCost() >= 0L && !Wallet.canAfford(player, offeredCost())) {
            facts.add(DialogueDefinition.When.STORAGE_UNAFFORDABLE);
        }
        return facts;
    }

    @Override
    public Type<StorageInfoPayload> type() {
        return TYPE;
    }
}
