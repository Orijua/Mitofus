package com.orijua.mitofus.feature.combination;

import com.orijua.mitofus.core.registry.ModDatapackRegistries;
import net.minecraft.core.RegistryAccess;
import net.minecraft.resources.ResourceLocation;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/** Reads the loaded registries into what {@link CombinationRules#validate} needs. */
public final class CombinationScanner {
    private CombinationScanner() {
    }

    public static List<String> problems(RegistryAccess access) {
        Set<ResourceLocation> classes = access.registry(ModDatapackRegistries.PLAYER_CLASS).map(registry -> Set.copyOf(registry.keySet())).orElse(Set.of());
        List<CombinationRules.Facts> facts = new ArrayList<>();
        access.registry(ModDatapackRegistries.COMBINATION).ifPresent(registry -> registry.entrySet().forEach(e ->
                facts.add(new CombinationRules.Facts(e.getKey().location(), e.getValue().branches()))));
        List<String> problems = new ArrayList<>(CombinationRules.validate(classes, facts));
        problems.addAll(LegendRules.validate(legendFacts(access), rewards(access)));
        return problems;
    }

    private static java.util.Map<ResourceLocation, LegendRules.Facts> legendFacts(RegistryAccess access) {
        java.util.Map<ResourceLocation, LegendRules.Facts> result = new java.util.HashMap<>();
        access.registry(ModDatapackRegistries.COMBINATION).ifPresent(registry -> registry.entrySet().forEach(e -> {
            CombinationDefinition definition = e.getValue();
            result.put(e.getKey().location(), new LegendRules.Facts(CombinationRules.key(definition.branches()).size(),
                    definition.talents().stream().map(CombinationTalent::id).toList(),
                    definition.legendary().map(CombinationDefinition.Legendary::talent)));
        }));
        return result;
    }

    /** Every talent reward and Golden Orb given by a quest. */
    private static List<LegendRules.Reward> rewards(RegistryAccess access) {
        List<LegendRules.Reward> result = new ArrayList<>();
        access.registry(ModDatapackRegistries.QUEST).ifPresent(registry -> registry.entrySet().forEach(e -> {
            String from = "quest " + e.getKey().location();
            e.getValue().talentReward().ifPresent(reward ->
                    result.add(new LegendRules.Reward(from, reward.combination(), java.util.Optional.of(reward.talent()))));
            for (net.minecraft.world.item.ItemStack stack : e.getValue().itemRewards()) {
                ResourceLocation combination = stack.get(com.orijua.mitofus.core.registry.ModDataComponents.LEGEND);
                if (combination != null) {
                    result.add(new LegendRules.Reward(from, combination, java.util.Optional.empty()));
                }
            }
        }));
        return result;
    }
}
