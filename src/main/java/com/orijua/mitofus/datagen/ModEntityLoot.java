package com.orijua.mitofus.datagen;

import com.orijua.mitofus.core.registry.ModEntities;
import com.orijua.mitofus.core.registry.ModItems;
import com.orijua.mitofus.feature.equipment.ItemRating;
import com.orijua.mitofus.feature.equipment.RateEquipmentFunction;
import com.orijua.mitofus.feature.world.MitofusWorld;
import net.minecraft.advancements.critereon.LocationPredicate;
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
import net.minecraft.world.level.storage.loot.predicates.LocationCheck;
import net.minecraft.world.level.storage.loot.predicates.LootItemKilledByPlayerCondition;
import net.minecraft.world.level.storage.loot.predicates.LootItemRandomChanceCondition;
import net.minecraft.world.level.storage.loot.providers.number.ConstantValue;
import net.minecraft.world.level.storage.loot.providers.number.UniformGenerator;

import java.util.List;
import java.util.stream.Stream;

/** Loot tables of the mod's entities. */
final class ModEntityLoot extends EntityLootSubProvider {
    /** What the Bone Lord can drop: one piece, always Epic or better. */
    private static final List<Item> BONE_LORD_REWARDS = List.of(Items.DIAMOND_SWORD, Items.DIAMOND_AXE,
            Items.DIAMOND_HELMET, Items.DIAMOND_CHESTPLATE, Items.DIAMOND_LEGGINGS, Items.DIAMOND_BOOTS);

    /** The rated piece of an early boss, La Tarasca (#403) or the Cuélebre: iron, always Rare or better. */
    private static final List<Item> EARLY_BOSS_REWARDS = List.of(Items.IRON_SWORD, Items.IRON_AXE,
            Items.IRON_HELMET, Items.IRON_CHESTPLATE, Items.IRON_LEGGINGS, Items.IRON_BOOTS);

    /** Chance of the extra named piece of a boss (trial value). The Altamira Keeper has the same pool in its own hand-written table. */
    private static final float NAMED_PIECE_CHANCE = 0.5f;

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
                        .add(LootItem.lootTableItem(Items.BONE).apply(SetItemCountFunction.setCount(UniformGenerator.between(4, 10)))))
                .withPool(namedPiece(List.of(ModItems.BLACK_HEATHER_STEEL.get(), ModItems.TAIFA_SWORD.get(),
                        ModItems.TAIFA_RODELA.get(), ModItems.MESNADERO_GREATSWORD.get()))));
        // La Tarasca (#403): her shell every kill, one rated piece and 3 gold coins.
        add(ModEntities.TARASCA.get(), LootTable.lootTable()
                .withPool(LootPool.lootPool().setRolls(ConstantValue.exactly(1)).add(LootItem.lootTableItem(ModItems.TARASCA_SHELL.get())))
                .withPool(earlyBossPiece())
                .withPool(LootPool.lootPool().setRolls(ConstantValue.exactly(1))
                        .add(LootItem.lootTableItem(ModItems.GOLD_COIN.get()).apply(SetItemCountFunction.setCount(ConstantValue.exactly(3)))))
                .withPool(namedPiece(List.of(ModItems.BELL_MACE.get()))));
        // The Cuélebre: its stone every kill, one rated piece and 3 gold coins.
        add(ModEntities.CUELEBRE.get(), LootTable.lootTable()
                .withPool(LootPool.lootPool().setRolls(ConstantValue.exactly(1)).add(LootItem.lootTableItem(ModItems.CUELEBRE_STONE.get())))
                .withPool(earlyBossPiece())
                .withPool(LootPool.lootPool().setRolls(ConstantValue.exactly(1))
                        .add(LootItem.lootTableItem(ModItems.GOLD_COIN.get()).apply(SetItemCountFunction.setCount(ConstantValue.exactly(3))))));
        // The region mobs of the northern plateau (#403): plain drops; rated pieces come from the elite rules.
        add(ModEntities.GUESTIA_WANDERER.get(), LootTable.lootTable()
                .withPool(LootPool.lootPool().setRolls(ConstantValue.exactly(1))
                        .add(LootItem.lootTableItem(Items.ROTTEN_FLESH).apply(SetItemCountFunction.setCount(UniformGenerator.between(0, 2)))))
                .withPool(LootPool.lootPool().setRolls(ConstantValue.exactly(1))
                        .add(LootItem.lootTableItem(Items.CANDLE).when(LootItemRandomChanceCondition.randomChance(0.1f)))));
        add(ModEntities.LOBISHOME.get(), LootTable.lootTable()
                .withPool(LootPool.lootPool().setRolls(ConstantValue.exactly(1))
                        .add(LootItem.lootTableItem(Items.BONE).apply(SetItemCountFunction.setCount(UniformGenerator.between(0, 2)))))
                .withPool(LootPool.lootPool().setRolls(ConstantValue.exactly(1))
                        .add(LootItem.lootTableItem(Items.LEATHER).apply(SetItemCountFunction.setCount(UniformGenerator.between(0, 1))))));
        // The lavandeira: as plain as theirs.
        add(ModEntities.LAVANDEIRA.get(), LootTable.lootTable()
                .withPool(LootPool.lootPool().setRolls(ConstantValue.exactly(1))
                        .add(LootItem.lootTableItem(Items.STRING).apply(SetItemCountFunction.setCount(UniformGenerator.between(0, 2)))))
                .withPool(LootPool.lootPool().setRolls(ConstantValue.exactly(1))
                        .add(LootItem.lootTableItem(Items.WHITE_WOOL).when(LootItemRandomChanceCondition.randomChance(0.1f)))));
    }

    private static LootPool.Builder earlyBossPiece() {
        LootPool.Builder piece = LootPool.lootPool().setRolls(ConstantValue.exactly(1));
        EARLY_BOSS_REWARDS.forEach(item -> piece.add(LootItem.lootTableItem(item).apply(RateEquipmentFunction.rate(20, ItemRating.RARE))));
        return piece;
    }

    /**
     * A boss's bonus pool: with a chance, one of its named pieces (equal weights) on top of its other rewards, as it is, with no
     * rating. Only for a kill credited to a player in Mitofus. It goes last in the table, so the other pools roll as before.
     */
    private static LootPool.Builder namedPiece(List<Item> pieces) {
        LootPool.Builder pool = LootPool.lootPool().setRolls(ConstantValue.exactly(1))
                .when(LootItemKilledByPlayerCondition.killedByPlayer())
                .when(LocationCheck.checkLocation(LocationPredicate.Builder.location().setDimension(MitofusWorld.LEVEL)))
                .when(LootItemRandomChanceCondition.randomChance(NAMED_PIECE_CHANCE));
        pieces.forEach(piece -> pool.add(LootItem.lootTableItem(piece)));
        return pool;
    }

    /** Only our entities: the blacksmith has no loot table on purpose. */
    @Override
    protected Stream<EntityType<?>> getKnownEntityTypes() {
        return Stream.of(ModEntities.BONE_LORD.get(), ModEntities.GUESTIA_WANDERER.get(), ModEntities.LOBISHOME.get(), ModEntities.LAVANDEIRA.get(),
                ModEntities.TARASCA.get(), ModEntities.CUELEBRE.get());
    }
}
