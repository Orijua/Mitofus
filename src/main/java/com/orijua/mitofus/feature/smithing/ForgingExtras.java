package com.orijua.mitofus.feature.smithing;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.orijua.mitofus.feature.equipment.ItemRating;
import com.orijua.mitofus.feature.equipment.option.FixedOption;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;

import java.util.List;
import java.util.Optional;

/**
 * The optional fields of a special forging recipe, such as a blueprint's (Guadalete): who may forge it
 * ({@code required_job}), the ratings it can come out with ({@code min_rating}/{@code max_rating}) and
 * {@code fixed_options}, given instead of random ones. {@code graded_planks} lets planks above Common be its material, which adds
 * skill to the roll ({@code woodcutting.GradedPlanks}). They sit flat in the recipe JSON next to the others.
 */
public record ForgingExtras(Optional<ResourceLocation> requiredJob, ItemRating minRating, ItemRating maxRating,
                            List<FixedOption> fixedOptions, boolean gradedPlanks) {
    public static final ForgingExtras NONE = new ForgingExtras(Optional.empty(), ItemRating.COMMON, ItemRating.HIGHEST, List.of());

    /** Without graded planks, as almost every recipe. */
    public ForgingExtras(Optional<ResourceLocation> requiredJob, ItemRating minRating, ItemRating maxRating, List<FixedOption> fixedOptions) {
        this(requiredJob, minRating, maxRating, fixedOptions, false);
    }

    public static final MapCodec<ForgingExtras> MAP_CODEC = RecordCodecBuilder.<ForgingExtras>mapCodec(instance -> instance.group(
            ResourceLocation.CODEC.optionalFieldOf("required_job").forGetter(ForgingExtras::requiredJob),
            ItemRating.CODEC.optionalFieldOf("min_rating", ItemRating.COMMON).forGetter(ForgingExtras::minRating),
            ItemRating.CODEC.optionalFieldOf("max_rating", ItemRating.HIGHEST).forGetter(ForgingExtras::maxRating),
            FixedOption.CODEC.listOf().optionalFieldOf("fixed_options", List.of()).forGetter(ForgingExtras::fixedOptions),
            Codec.BOOL.optionalFieldOf("graded_planks", false).forGetter(ForgingExtras::gradedPlanks)
    ).apply(instance, ForgingExtras::new)).validate(extras -> extras.minRating().compareTo(extras.maxRating()) <= 0
            ? DataResult.success(extras)
            : DataResult.error(() -> "min_rating is above max_rating"));

    public static final StreamCodec<ByteBuf, ForgingExtras> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.optional(ResourceLocation.STREAM_CODEC), ForgingExtras::requiredJob,
            ItemRating.STREAM_CODEC, ForgingExtras::minRating,
            ItemRating.STREAM_CODEC, ForgingExtras::maxRating,
            FixedOption.LIST_STREAM_CODEC, ForgingExtras::fixedOptions,
            ByteBufCodecs.BOOL, ForgingExtras::gradedPlanks,
            ForgingExtras::new);

    /** Whether a smith with job {@code job} (empty: no job) may forge this. */
    public boolean allows(Optional<ResourceLocation> job) {
        return requiredJob.isEmpty() || requiredJob.equals(job);
    }
}
