package com.orijua.mitofus.datagen;

import com.orijua.mitofus.Mitofus;
import com.orijua.mitofus.feature.equipment.FoundWeapons;
import com.orijua.mitofus.feature.equipment.ItemRating;
import com.orijua.mitofus.feature.equipment.RateEquipmentModifier;
import com.orijua.mitofus.feature.fishing.SpottedTroutModifier;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.data.PackOutput;
import net.minecraft.world.level.storage.loot.BuiltInLootTables;
import net.minecraft.world.level.storage.loot.predicates.LootItemCondition;
import net.neoforged.neoforge.common.data.GlobalLootModifierProvider;
import net.neoforged.neoforge.common.loot.AddTableLootModifier;
import net.neoforged.neoforge.common.loot.LootTableIdCondition;

import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;

/** Global loot modifiers: changes to the loot of tables that already exist (vanilla's and other mods'). */
final class ModLootModifierProvider extends GlobalLootModifierProvider {
    ModLootModifierProvider(PackOutput output, CompletableFuture<HolderLookup.Provider> lookup) {
        super(output, lookup, Mitofus.MODID);
    }

    @Override
    protected void start() {
        // Weapons and armor in any chest come rated, at base odds (the same as a novice smith). The camp tent rates its bow and its added iron sword itself.
        add("rate_chest_equipment", new RateEquipmentModifier(new LootItemCondition[0], "chests/", 0, ItemRating.COMMON,
                List.of(FoundWeapons.TENT_CHEST.location()),
                Map.of(FoundWeapons.TENT_CHEST.location(), FoundWeapons.TENT_SWORD)));
        // End City treasure chests may hold the Ender Lens; its chance is in the added table (Mitofus-docs#331).
        add("end_city_ender_lens", new AddTableLootModifier(new LootItemCondition[]{
                LootTableIdCondition.builder(ResourceLocation.withDefaultNamespace("chests/end_city_treasure")).build()},
                ResourceKey.create(Registries.LOOT_TABLE, Mitofus.id("chests/end_city_ender_lens"))));
        // A fish from a river may be a spotted trout; where and how often is in fishing/default.json.
        add("spotted_trout", new SpottedTroutModifier(new LootItemCondition[]{LootTableIdCondition.builder(BuiltInLootTables.FISHING.location()).build()}));
    }
}
