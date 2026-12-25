package com.orijua.mitofus.feature.equipment;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.orijua.mitofus.core.registry.ModLoot;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.functions.LootItemConditionalFunction;
import net.minecraft.world.level.storage.loot.functions.LootItemFunctionType;
import net.minecraft.world.level.storage.loot.parameters.LootContextParam;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.level.storage.loot.predicates.LootItemCondition;

import java.util.List;
import java.util.Set;

/**
 * Loot function {@code mitofus:found_bow}: makes an ordinary bow a found one ({@link FoundBows#prepare}) with the odds of its source:
 * <pre>{ "function": "mitofus:found_bow", "rare_chance": 0.05, "maker": "mitofus:ferran", "maker_chance": 0.15 }</pre>
 */
public final class FoundBowFunction extends LootItemConditionalFunction {
    public static final MapCodec<FoundBowFunction> CODEC = RecordCodecBuilder.mapCodec(instance -> commonFields(instance).and(instance.group(
            Codec.doubleRange(0.0, 1.0).fieldOf("rare_chance").forGetter(f -> f.rareChance),
            ResourceLocation.CODEC.fieldOf("maker").forGetter(f -> f.maker),
            Codec.doubleRange(0.0, 1.0).fieldOf("maker_chance").forGetter(f -> f.makerChance)
    )).apply(instance, FoundBowFunction::new));

    private final double rareChance;
    private final ResourceLocation maker;
    private final double makerChance;

    private FoundBowFunction(List<LootItemCondition> conditions, double rareChance, ResourceLocation maker, double makerChance) {
        super(conditions);
        this.rareChance = rareChance;
        this.maker = maker;
        this.makerChance = makerChance;
    }

    @Override
    public LootItemFunctionType<FoundBowFunction> getType() {
        return ModLoot.FOUND_BOW.get();
    }

    @Override
    public Set<LootContextParam<?>> getReferencedContextParams() {
        return Set.of(LootContextParams.ORIGIN);
    }

    @Override
    protected ItemStack run(ItemStack stack, LootContext context) {
        FoundBows.prepare(context.getLevel(), BlockPos.containing(context.getParam(LootContextParams.ORIGIN)), stack,
                rareChance, maker, makerChance, context.getRandom());
        return stack;
    }
}
