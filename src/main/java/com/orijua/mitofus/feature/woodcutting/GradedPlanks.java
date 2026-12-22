package com.orijua.mitofus.feature.woodcutting;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.orijua.mitofus.core.config.WoodcuttingBalance;
import com.orijua.mitofus.core.registry.ModDataComponents;
import com.orijua.mitofus.core.registry.ModItems;
import com.orijua.mitofus.feature.equipment.ItemRating;
import com.orijua.mitofus.feature.smithing.ForgingRecipe;
import io.netty.buffer.ByteBuf;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import java.util.Optional;

/**
 * What a stack of graded planks is: the ordinary planks they came out as and their grade, both fixed. It is a crafting material and not
 * equipment, so it shares the names of the ratings ({@link ItemRating}) but not the component of rated gear: nothing that appraises,
 * enhances, equips or sells gear sees it. Common planks have none: they are the game's own planks.
 */
public record GradedPlanks(ResourceLocation planks, ItemRating grade) {
    public static final Codec<GradedPlanks> CODEC = RecordCodecBuilder.<GradedPlanks>create(instance -> instance.group(
            ResourceLocation.CODEC.fieldOf("planks").forGetter(GradedPlanks::planks),
            ItemRating.CODEC.fieldOf("grade").forGetter(GradedPlanks::grade)
    ).apply(instance, GradedPlanks::new)).validate(planks -> graded(planks.grade())
            ? DataResult.success(planks)
            : DataResult.error(() -> "planks have no grade " + planks.grade().getSerializedName()));

    public static final StreamCodec<ByteBuf, GradedPlanks> STREAM_CODEC = ByteBufCodecs.fromCodec(CODEC);

    /** What the item is when nothing says otherwise (a {@code /give} without data). */
    public static final GradedPlanks PLAIN = new GradedPlanks(ResourceLocation.withDefaultNamespace("oak_planks"), ItemRating.RARE);

    private static boolean graded(ItemRating grade) {
        return grade != ItemRating.COMMON && grade.compareTo(WoodcuttingBalance.BEST) <= 0;
    }

    public static Optional<GradedPlanks> of(ItemStack stack) {
        return stack.is(ModItems.GRADED_PLANKS) ? Optional.ofNullable(stack.get(ModDataComponents.GRADED_PLANKS)) : Optional.empty();
    }

    /** {@code count} planks of this grade: the game's own planks when it is Common. */
    public static ItemStack stack(Item planks, ItemRating grade, int count) {
        if (!graded(grade)) {
            return new ItemStack(planks, count);
        }
        ItemStack stack = new ItemStack(ModItems.GRADED_PLANKS.get(), count);
        stack.set(ModDataComponents.GRADED_PLANKS, new GradedPlanks(BuiltInRegistries.ITEM.getKey(planks), grade));
        return stack;
    }

    /** The ordinary planks these are, or empty if the mod they came from is gone or they never were planks: then they are of no use, but stay. */
    public Optional<Item> ordinary() {
        return planks(planks);
    }

    /** The item {@code id}, only if it is planks. */
    static Optional<Item> planks(ResourceLocation id) {
        return BuiltInRegistries.ITEM.getOptional(id).filter(item -> item instanceof BlockItem && new ItemStack(item).is(ItemTags.PLANKS));
    }

    /**
     * Whether {@code material} is what {@code recipe} asks for: its own ingredient or, only in a recipe that says so, graded planks of
     * a wood that ingredient takes.
     */
    public static boolean fits(ForgingRecipe recipe, ItemStack material) {
        return recipe.material().test(material) || recipe.extras().gradedPlanks()
                && of(material).flatMap(GradedPlanks::ordinary).filter(planks -> recipe.material().test(new ItemStack(planks))).isPresent();
    }

    /** The skill points {@code material} adds to one piece of {@code recipe}. The anvil and its screen both ask here. */
    public static int forgeSkill(ForgingRecipe recipe, ItemStack material) {
        return recipe.extras().gradedPlanks()
                ? of(material).map(planks -> WoodcuttingBalance.current().forgeSkill().of(planks.grade())).orElse(0) : 0;
    }
}
