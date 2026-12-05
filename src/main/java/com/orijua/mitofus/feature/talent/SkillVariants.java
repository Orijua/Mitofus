package com.orijua.mitofus.feature.talent;

import com.orijua.mitofus.core.registry.Definitions;
import com.orijua.mitofus.core.registry.ModAttachments;
import com.orijua.mitofus.core.registry.ModDatapackRegistries;
import com.orijua.mitofus.feature.progression.ClassSlot;
import com.orijua.mitofus.feature.skill.SkillDefinition;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Which variant of a skill a player uses. A class slot may choose one of its bought {@code skill_variant} nodes; while that
 * node is still owned, its variant skill replaces the base skill's effects, conditions, name and icon. Anything else (no
 * choice, a refunded or removed node, a missing variant JSON) falls back to the plain skill, so nothing needs cleaning up.
 * Works on both sides: the slots and the definitions are synced.
 */
public final class SkillVariants {
    private SkillVariants() {
    }

    /** The variant node a slot uses, if it is a variant node the slot still owns. */
    public static Optional<SkillVariantTalentEffect> chosen(Map<ResourceLocation, ? extends TalentNode> all, ClassSlot slot) {
        return slot.variant()
                .filter(node -> TalentRules.owned(all, slot).contains(node))
                .flatMap(node -> variantOf(all.get(node)));
    }

    /** The variant skill that replaces {@code base} in this slot, if any. */
    public static Optional<ResourceLocation> variantSkill(Map<ResourceLocation, ? extends TalentNode> all, ClassSlot slot, ResourceLocation base) {
        return chosen(all, slot).filter(effect -> effect.skill().equals(base)).map(SkillVariantTalentEffect::variant);
    }

    /** The node's variant effect, if it is a variant node. */
    public static Optional<SkillVariantTalentEffect> variantOf(TalentNode node) {
        if (node == null) {
            return Optional.empty();
        }
        return node.effects().stream()
                .filter(SkillVariantTalentEffect.class::isInstance)
                .map(SkillVariantTalentEffect.class::cast)
                .findFirst();
    }

    /** The variant skill the player uses in place of {@code base}, if one is chosen, owned and defined. */
    public static Optional<ResourceLocation> active(Player player, ResourceLocation base) {
        Map<ResourceLocation, TalentDefinition> all = TalentService.all(player.level());
        for (ClassSlot slot : player.getData(ModAttachments.PLAYER_CLASSES).slots()) {
            Optional<ResourceLocation> variant = variantSkill(all, slot, base)
                    .filter(id -> Definitions.get(player.level(), ModDatapackRegistries.SKILL, id).isPresent());
            if (variant.isPresent()) {
                return variant;
            }
        }
        return Optional.empty();
    }

    /** Every variant skill the player uses now, one per slot at most. */
    public static List<ResourceLocation> activeSkills(Player player) {
        Map<ResourceLocation, TalentDefinition> all = TalentService.all(player.level());
        List<ResourceLocation> result = new ArrayList<>();
        for (ClassSlot slot : player.getData(ModAttachments.PLAYER_CLASSES).slots()) {
            chosen(all, slot).ifPresent(effect -> result.add(effect.variant()));
        }
        return result;
    }

    /** What the player sees and casts for {@code base}: the active variant's definition, or the base one. */
    public static Optional<SkillDefinition> shown(Player player, ResourceLocation base) {
        return active(player, base)
                .or(() -> Optional.of(base))
                .flatMap(id -> Definitions.get(player.level(), ModDatapackRegistries.SKILL, id));
    }
}
