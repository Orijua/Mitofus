package com.orijua.mitofus.datagen;

import com.orijua.mitofus.core.registry.ModEntities;
import com.orijua.mitofus.core.registry.ModItems;
import com.orijua.mitofus.feature.equipment.ItemRating;
import com.orijua.mitofus.feature.equipment.RateEquipmentFunction;
import net.minecraft.core.HolderLookup;
import net.minecraft.data.loot.EntityLootSubProvider;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.storage.loot.LootPool;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.entries.LootItem;
import net.minecraft.world.level.storage.loot.functions.SetItemCountFunction;
import net.minecraft.world.level.storage.loot.providers.number.ConstantValue;
import net.minecraft.world.level.storage.loot.providers.number.UniformGenerator;

import java.util.List;
import java.util.stream.Stream;

/** Loot tables of the mod's entities. */
final class ModEntityLoot extends EntityLootSubProvider {
    /** What the Bone Lord can drop: one piece, always Epic or better. */
    private static final List<Item> BONE_LORD_REWARDS = List.of(Items.DIAMOND_SWORD, Items.DIAMOND_AXE,
            Items.DIAMOND_HELMET, Items.DIAMOND_CHESTPLATE, Items.DIAMOND_LEGGINGS, Items.DIAMOND_BOOTS);

    /** La Tarasca's rated piece: iron, an early boss (#403); always Rare or better. */
    private static final List<Item> TARASCA_REWARDS = List.of(Items.IRON_SWORD, Items.IRON_AXE,
            Items.IRON_HELMET, Items.IRON_CHESTPLATE, Items.IRON_LEGGINGS, Items.IRON_BOOTS);

    ModEntityLoot(HolderLookup.Provider registries) {
        super(FeatureFlags.REGISTRY.allFlags(), registries);
    }

    @Override
    public void generate() {
        LootPool.Builder reward = LootPool.lootPool().setRolls(ConstantValue.exactly(1));
        BONE_LORD_REWARDS.forEach(item -> reward.add(LootItem.lootTableItem(item).apply(RateEquipmentFunction.rate(40, ItemRating.EPIC))));
        add(ModEntities.BONE_LORD.get(), LootTable.lootTable()
                .withPool(reward)
                .withPool(LootPool.lootPool().setRolls(ConstantValue.exactly(1))
                        .add(LootItem.lootTableItem(Items.BONE).apply(SetItemCountFunction.setCount(UniformGenerator.between(4, 10))))));
        // La Tarasca (#403): her shell every kill, one rated piece and 3 gold coins.
        LootPool.Builder piece = LootPool.lootPool().setRolls(ConstantValue.exactly(1));
        TARASCA_REWARDS.forEach(item -> piece.add(LootItem.lootTableItem(item).apply(RateEquipmentFunction.rate(20, ItemRating.RARE))));
        add(ModEntities.TARASCA.get(), LootTable.lootTable()
                .withPool(LootPool.lootPool().setRolls(ConstantValue.exactly(1)).add(LootItem.lootTableItem(ModItems.TARASCA_SHELL.get())))
                .withPool(piece)
                .withPool(LootPool.lootPool().setRolls(ConstantValue.exactly(1))
                        .add(LootItem.lootTableItem(ModItems.GOLD_COIN.get()).apply(SetItemCountFunction.setCount(ConstantValue.exactly(3))))));
        // The region mobs of the northern plateau (#403): plain drops; rated pieces come from the elite rules.
        add(ModEntities.GUESTIA_WANDERER.get(), LootTable.lootTable()
                .withPool(LootPool.lootPool().setRolls(ConstantValue.exactly(1))
                        .add(LootItem.lootTableItem(Items.ROTTEN_FLESH).apply(SetItemCountFunction.setCount(UniformGenerator.between(0, 2)))))
                .withPool(LootPool.lootPool().setRolls(ConstantValue.exactly(1))
                        .add(LootItem.lootTableItem(Items.CANDLE).when(net.minecraft.world.level.storage.loot.predicates.LootItemRandomChanceCondition.randomChance(0.1f)))));
        add(ModEntities.LOBISHOME.get(), LootTable.lootTable()
                .withPool(LootPool.lootPool().setRolls(ConstantValue.exactly(1))
                        .add(LootItem.lootTableItem(Items.BONE).apply(SetItemCountFunction.setCount(UniformGenerator.between(0, 2)))))
                .withPool(LootPool.lootPool().setRolls(ConstantValue.exactly(1))
                        .add(LootItem.lootTableItem(Items.LEATHER).apply(SetItemCountFunction.setCount(UniformGenerator.between(0, 1))))));
    }

    /** Only our entities: the blacksmith has no loot table on purpose. */
    @Override
    protected Stream<EntityType<?>> getKnownEntityTypes() {
        return Stream.of(ModEntities.BONE_LORD.get(), ModEntities.GUESTIA_WANDERER.get(), ModEntities.LOBISHOME.get(),
                ModEntities.TARASCA.get());
    }
}
