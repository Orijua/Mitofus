package com.orijua.mitofus.feature.form;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;

import java.util.Optional;

/**
 * What other players see of a player's form: the element of the equipped form and its aura step (0 = no aura,
 * 1.. = the steps of {@link ElementVfx#auraSteps()} its form level reached). It is all the client needs to draw the aura,
 * so the player's full {@link PlayerForms} stays private to its owner. It is saved only so every attachment has a saved
 * shape; {@link FormLooks} rebuilds it on login.
 */
public record FormLook(Optional<ResourceLocation> element, int step) {
    public static final FormLook NONE = new FormLook(Optional.empty(), 0);

    public static final Codec<FormLook> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            ResourceLocation.CODEC.optionalFieldOf("element").forGetter(FormLook::element),
            Codec.intRange(0, 255).optionalFieldOf("step", 0).forGetter(FormLook::step)
    ).apply(instance, FormLook::new));

    public static final StreamCodec<ByteBuf, FormLook> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.optional(ResourceLocation.STREAM_CODEC), FormLook::element,
            ByteBufCodecs.VAR_INT, FormLook::step,
            FormLook::new);
}
