package com.orijua.mitofus.feature.training;

import com.orijua.mitofus.Mitofus;
import com.orijua.mitofus.core.registry.Definitions;
import com.orijua.mitofus.core.registry.ModDatapackRegistries;
import com.orijua.mitofus.feature.form.ElementTypeDefinition;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.neoforged.neoforge.network.PacketDistributor;

import javax.annotation.Nullable;
import java.util.function.Consumer;

/**
 * The damage a player just dealt to a training dummy, for the number that floats over it. Only that player gets it.
 *
 * @param dummy    entity ID of the dummy
 * @param damage   damage after the dummy's defences
 * @param color    RGB of the blow's element, white with none
 * @param critical the blow was a critical hit
 * @param overTime a tick of a status or of fire, not a hit
 */
public record TrainingHitPayload(int dummy, float damage, int color, boolean critical, boolean overTime) implements CustomPacketPayload {
    public static final int NO_ELEMENT = 0xFFFFFF;
    public static final Type<TrainingHitPayload> TYPE = new Type<>(Mitofus.id("training_hit"));
    public static final StreamCodec<ByteBuf, TrainingHitPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, TrainingHitPayload::dummy,
            ByteBufCodecs.FLOAT, TrainingHitPayload::damage,
            ByteBufCodecs.INT, TrainingHitPayload::color,
            ByteBufCodecs.BOOL, TrainingHitPayload::critical,
            ByteBufCodecs.BOOL, TrainingHitPayload::overTime,
            TrainingHitPayload::new);

    /** Where a game test reads what was sent. */
    private static @Nullable Consumer<TrainingHitPayload> recorder;

    static void send(TrainingDummy dummy, TrainingDummy.Blow blow, float damage) {
        int color = blow.element.flatMap(element -> Definitions.get(dummy.level(), ModDatapackRegistries.ELEMENT_TYPE, element))
                .map(ElementTypeDefinition::color).orElse(NO_ELEMENT);
        TrainingHitPayload payload = new TrainingHitPayload(dummy.getId(), damage, color, blow.critical, blow.overTime);
        if (recorder != null) {
            recorder.accept(payload);
        }
        PacketDistributor.sendToPlayer(blow.player, payload);
    }

    /** Records every number sent while {@code body} runs. For game tests. */
    public static void recording(Consumer<TrainingHitPayload> sink, Runnable body) {
        recorder = sink;
        try {
            body.run();
        } finally {
            recorder = null;
        }
    }

    @Override
    public Type<TrainingHitPayload> type() {
        return TYPE;
    }
}
