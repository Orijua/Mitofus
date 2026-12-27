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
 * Loot function {@code mitofus:found_weapon}: makes an ordinary bow or iron sword a found one ({@link FoundWeapons#prepare}) with the odds of its source:
 * <pre>{ "function": "mitofus:found_weapon", "rare_chance": 0.05, "maker": "mitofus:ferran", "maker_chance": 0.15 }</pre>
 */
public final class FoundWeaponFunction extends LootItemConditionalFunction {
    public static final MapCodec<FoundWeaponFunction> CODEC = RecordCodecBuilder.mapCodec(instance -> commonFields(instance).and(instance.group(
            Codec.doubleRange(0.0, 1.0).fieldOf("rare_chance").forGetter(f -> f.rareChance),
            ResourceLocation.CODEC.fieldOf("maker").forGetter(f -> f.maker),
            Codec.doubleRange(0.0, 1.0).fieldOf("maker_chance").forGetter(f -> f.makerChance)
    )).apply(instance, FoundWeaponFunction::new));

    private final double rareChance;
    private final ResourceLocation maker;
    private final double makerChance;

    private FoundWeaponFunction(List<LootItemCondition> conditions, double rareChance, ResourceLocation maker, double makerChance) {
        super(conditions);
        this.rareChance = rareChance;
        this.maker = maker;
        this.makerChance = makerChance;
    }

    @Override
    public LootItemFunctionType<FoundWeaponFunction> getType() {
        return ModLoot.FOUND_WEAPON.get();
    }

    @Override
    public Set<LootContextParam<?>> getReferencedContextParams() {
        return Set.of(LootContextParams.ORIGIN);
    }

    @Override
    protected ItemStack run(ItemStack stack, LootContext context) {
        FoundWeapons.prepare(context.getLevel(), BlockPos.containing(context.getParam(LootContextParams.ORIGIN)), stack,
                rareChance, maker, makerChance, context.getRandom());
        return stack;
    }
}
