package com.orijua.mitofus.feature.combination;

import com.orijua.mitofus.core.registry.Definitions;
import com.orijua.mitofus.core.registry.ModDatapackRegistries;
import com.orijua.mitofus.feature.progression.PlayerClassDefinition;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** The name of the player's class: the written name of their combination, or the names of its branches joined with a dash. Works on both sides. */
public final class CombinationText {
    private CombinationText() {
    }

    public static Component branchName(Level level, ResourceLocation branch) {
        return Definitions.get(level, ModDatapackRegistries.PLAYER_CLASS, branch).map(PlayerClassDefinition::name).orElse(Component.literal(branch.toString()));
    }

    /** @return empty text when the player holds no branch yet */
    public static Component name(Level level, List<ResourceLocation> held) {
        if (held.isEmpty()) {
            return Component.empty();
        }
        return CombinationRules.find(written(level), held).orElseGet(() -> generated(level, held));
    }

    /** The name of {@code player}'s class: the legendary name when they are legendary in the final class they hold. */
    public static Component name(net.minecraft.world.entity.player.Player player) {
        return LegendService.legendaryName(player).orElseGet(() ->
                name(player.level(), player.getData(com.orijua.mitofus.core.registry.ModAttachments.PLAYER_CLASSES).classIds()));
    }

    /** Every written combination name, by its key. */
    public static Map<List<ResourceLocation>, Component> written(Level level) {
        Map<List<ResourceLocation>, Component> written = new HashMap<>();
        // Sorted by id and first one wins, so two files naming the same set never flip between reloads.
        Definitions.all(level, ModDatapackRegistries.COMBINATION).stream().sorted(java.util.Comparator.comparing(entry -> entry.id().toString()))
                .forEach(entry -> written.putIfAbsent(CombinationRules.key(entry.value().branches()), entry.value().name()));
        return written;
    }

    /** The name of the final class {@code held} forms: a full trio with a written name, or empty. */
    public static java.util.Optional<Component> finalClass(Level level, List<ResourceLocation> held) {
        return CombinationRules.key(held).size() == CombinationRules.MAX_BRANCHES ? CombinationRules.find(written(level), held) : java.util.Optional.empty();
    }

    private static Component generated(Level level, List<ResourceLocation> held) {
        MutableComponent text = Component.empty();
        List<ResourceLocation> ordered = CombinationRules.key(held);
        for (int i = 0; i < ordered.size(); i++) {
            text.append(i == 0 ? Component.empty() : Component.literal("-")).append(branchName(level, ordered.get(i)));
        }
        return text;
    }
}
