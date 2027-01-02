package com.orijua.mitofus.feature.equipment;

import com.orijua.mitofus.core.config.EnhanceBalance;
import com.orijua.mitofus.core.config.EquipLevelBalance;
import com.orijua.mitofus.core.config.TradeBalance;
import com.orijua.mitofus.core.registry.Definitions;
import com.orijua.mitofus.core.registry.ModDataComponents;
import com.orijua.mitofus.core.registry.ModDatapackRegistries;
import com.orijua.mitofus.feature.economy.MoneyText;
import com.orijua.mitofus.feature.economy.TradeGoods;
import com.orijua.mitofus.feature.economy.TradeRules;
import com.orijua.mitofus.feature.equipment.option.ItemOptionDefinition;
import com.orijua.mitofus.feature.equipment.option.OptionEffect;
import com.orijua.mitofus.feature.equipment.option.RolledOption;
import com.orijua.mitofus.feature.progression.PlayerStats;
import com.orijua.mitofus.feature.progression.ProgressionService;
import com.orijua.mitofus.feature.progression.StatType;
import com.orijua.mitofus.feature.smithing.HammerRules;
import com.orijua.mitofus.feature.smithing.SmithingHammers;
import net.minecraft.ChatFormatting;
import net.minecraft.core.HolderLookup;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * The lines the mod adds to the tooltip of equipment: state of the appraisal, rating, enhancement, options, requirements and
 * value. A datum an unappraised piece has not revealed is left out, not marked; what it has revealed is shown dimmed, as
 * information and not as an effect in force. It touches no client class, so a test can
 * build the lines on the server. It reads the economy for the value line (see {@link AppraisalService}).
 */
public final class EquipmentTooltip {
    private EquipmentTooltip() {
    }

    /** The lines to insert after the item's name. {@code player} is null when there is none (then no requirements are shown). */
    public static List<Component> lines(ItemStack stack, @Nullable HolderLookup.Provider registries, @Nullable Player player) {
        List<Component> lines = new ArrayList<>();
        boolean unappraised = AppraisalService.isUnappraised(stack);

        if (unappraised) {
            boolean nothingRevealed = stack.get(ModDataComponents.APPRAISAL).revealed().isEmpty();
            lines.add(Component.translatable(nothingRevealed ? "tooltip.mitofus.unappraised" : "tooltip.mitofus.partly_appraised")
                    .withStyle(ChatFormatting.GRAY));
        }

        ItemRating rating = stack.get(ModDataComponents.ITEM_RATING);
        if (rating != null && AppraisalService.isRevealed(stack, AppraisalRules.RATING)) {
            if (unappraised) {
                // The damage bonus is not applied yet, so only the rank is shown, dimmed.
                lines.add(pending(Component.translatable("tooltip.mitofus.rating", rating.displayName())));
            } else {
                if (SmithingHammers.isHammer(stack) && HammerRules.ratingBonus(rating) > 0) {
                    // A hammer adds forging skill, not damage.
                    lines.add(Component.translatable("tooltip.mitofus.rating_forge", rating.displayName(),
                            HammerRules.format(HammerRules.ratingBonus(rating))));
                } else {
                    lines.add(Component.translatable("tooltip.mitofus.rating", rating.displayName()));
                }
            }
        }

        int enhancement = stack.getOrDefault(ModDataComponents.ENHANCEMENT, 0);
        if (enhancement > 0) {
            Component line = EquipmentBonuses.enhancementBonus(stack, EnhanceBalance.current())
                    .map(bonus -> Component.translatable(
                            bonus.attribute().equals(Attributes.ARMOR) ? "tooltip.mitofus.enhancement_armor" : "tooltip.mitofus.enhancement",
                            enhancement, EquipmentRules.formatBonus(bonus.amount()), EquipmentRules.formatPercent(bonus.factor() - 1)))
                    .orElseGet(() -> Component.translatable("tooltip.mitofus.enhancement_plain", enhancement));
            lines.add(line.copy().withStyle(ChatFormatting.AQUA));
        }

        // The rating's damage is an effect like any other: its own line, formatted as a rolled bonus, only once it is in force.
        Optional<Component> ratingDamage = BowRarity.appliesTo(stack)
                ? damageLine("tooltip.mitofus.rating_arrow_damage", BowRarity.arrowDamage(stack))
                : Optional.ofNullable(AppraisalService.activeRating(stack))
                        .filter(active -> EquipmentBonuses.isWeapon(stack))
                        .flatMap(active -> damageLine("tooltip.mitofus.rating_damage", EquipmentRules.attackBonus(stack, active)));
        if (registries == null) {
            ratingDamage.ifPresent(lines::add);
        }

        if (registries != null) {
            // Effects: a named piece's own (signature) effects lead the group, in the same format as rolled bonuses and
            // marked by a label, not by color alone. They need no appraisal: they are part of the item.
            for (RolledOption fixed : SignatureDefinition.optionsOf(stack)) {
                Definitions.get(registries, ModDatapackRegistries.ITEM_OPTION, fixed.option()).ifPresent(d ->
                        lines.add(signatureLine(appendEffect(Component.empty(), d.name(), d.effect().formatValue(fixed.value())))));
            }
            SignatureDefinition.of(stack.getItem()).ifPresent(signature -> signatureRuleLines(signature).forEach(text ->
                    lines.add(signatureLine(text))));
            ratingDamage.ifPresent(lines::add);
            List<RolledOption> options = stack.getOrDefault(ModDataComponents.ITEM_OPTIONS, List.<RolledOption>of());
            for (int i = 0; i < options.size(); i++) {
                if (!AppraisalService.isRevealed(stack, AppraisalRules.optionKey(i))) {
                    continue;
                }
                RolledOption rolled = options.get(i);
                Optional<ItemOptionDefinition> def =
                        Definitions.get(registries, ModDatapackRegistries.ITEM_OPTION, rolled.option());
                def.ifPresent(d -> {
                    Component line = appendEffect(Component.literal("  "), d.name(), d.effect().formatValue(rolled.value()));
                    lines.add(unappraised ? pending(line) : line.copy().withStyle(ChatFormatting.GREEN));
                });
                def.flatMap(d -> weaponSkillCostLine(registries, d.effect(), unappraised)).ifPresent(lines::add);
            }
            // Item state after the effects: worn (only the look changes), what the flask holds, the aging stage and the wax.
            if (SignatureDefinition.isWorn(stack)) {
                lines.add(Component.translatable("tooltip.mitofus.worn").withStyle(ChatFormatting.GRAY));
            }
            if (SignatureDefinition.of(stack.getItem()).flatMap(SignatureDefinition::flask).isPresent()) {
                lines.add(Component.translatable("tooltip.mitofus.flask", SignatureDefinition.flaskFill(stack)
                        .map(fill -> Component.translatable("element." + fill.element().getNamespace() + "." + fill.element().getPath()))
                        .orElse(Component.translatable("tooltip.mitofus.flask.empty"))).withStyle(ChatFormatting.GRAY));
                SignatureDefinition.flaskFill(stack).filter(fill -> fill.burnSeconds() > 0).ifPresent(fill ->
                        lines.add(Component.translatable("tooltip.mitofus.flask.burn", fill.burnSeconds()).withStyle(ChatFormatting.GRAY)));
                lines.add(Component.translatable("tooltip.mitofus.flask.how").withStyle(ChatFormatting.DARK_GRAY));
            }
            SignatureDefinition.of(stack.getItem()).flatMap(SignatureDefinition::aging).ifPresent(aging -> {
                com.orijua.mitofus.feature.weapon.AgingState state =
                        stack.getOrDefault(ModDataComponents.AGING, com.orijua.mitofus.feature.weapon.AgingState.NEW);
                lines.add(Component.translatable("tooltip.mitofus.aging",
                        Component.translatable("tooltip.mitofus.aging." + aging.stage(state.hits())), state.hits())
                        .withStyle(ChatFormatting.GRAY));
                if (state.waxed()) {
                    lines.add(Component.translatable("tooltip.mitofus.waxed").withStyle(ChatFormatting.GRAY));
                }
            });
        }

        if (player != null) {
            Optional<EquipRequirements> truth = EquipLevels.trueRequirements(stack);
            if (truth.isPresent()) {
                PlayerStats stats = ProgressionService.statsForRequirements(player, stack);
                if (unappraised) {
                    lines.addAll(unappraisedRequirementLines(stack, truth.get(), stats, player));
                } else {
                    lines.addAll(requirementLines(truth.get(), stats));
                    if (!truth.get().metBy(stats)) {
                        lines.add(EquipLock.tooltipLine(player, stack).copy().withStyle(ChatFormatting.RED));
                    }
                }
            }
        }

        if (TradeGoods.apprenticeMade(stack)) {
            lines.add(Component.translatable("tooltip.mitofus.apprentice_made").withStyle(ChatFormatting.GRAY));
        }
        if (registries != null && stack.has(ModDataComponents.MAKER)) {
            // Not a datum to appraise: it is the smith's mark on the piece, in sight from the start.
            Definitions.get(registries, ModDatapackRegistries.MAKER, stack.get(ModDataComponents.MAKER)).ifPresent(maker ->
                    lines.add(Component.translatable("tooltip.mitofus.made_by", maker.name()).withStyle(ChatFormatting.GRAY)));
        }
        if (rating != null && TradeGoods.refusal(stack).isEmpty() && AppraisalService.isRevealed(stack, AppraisalRules.VALUE)) {
            TradeBalance trade = TradeBalance.current();
            long value = TradeRules.sellPriceIron(TradeGoods.trueReference(stack, trade), TradeGoods.share(stack, trade), 0, trade);
            lines.add(Component.translatable(unappraised ? "tooltip.mitofus.value_unappraised" : "tooltip.mitofus.value",
                    MoneyText.iron(value)).withStyle(ChatFormatting.GOLD));
        }
        return lines;
    }

    /** The green line of a rating's damage bonus; empty if it gives none. */
    private static Optional<Component> damageLine(String key, double bonus) {
        return bonus <= 0 ? Optional.empty() : Optional.of(appendEffect(Component.literal("  "), Component.translatable(key),
                com.orijua.mitofus.feature.equipment.option.AttributeOptionEffect.flat(bonus)).withStyle(ChatFormatting.GREEN));
    }

    /** A line of something revealed but not yet in force: dimmed, never green or red. */
    private static Component pending(Component line) {
        return line.copy().withStyle(ChatFormatting.DARK_GRAY);
    }

    /** Cost of the skill an option grants, as an indented grey line (dimmed if unappraised); empty if the option grants none. */
    private static Optional<Component> weaponSkillCostLine(HolderLookup.Provider registries, OptionEffect effect, boolean unappraised) {
        return effect.grantedSkill()
                .flatMap(id -> Definitions.get(registries, ModDatapackRegistries.SKILL, id))
                .map(skill -> {
                    Component line = Component.literal("    ").append(skill.costLine(true));
                    return unappraised ? pending(line) : line.copy().withStyle(ChatFormatting.GRAY);
                });
    }

    private static List<Component> requirementLines(EquipRequirements requirements, PlayerStats stats) {
        List<Component> lines = new ArrayList<>();
        lines.add(Component.translatable("tooltip.mitofus.requires").withStyle(ChatFormatting.GRAY));
        for (EquipRequirements.Row row : requirements.rows(stats)) {
            lines.add(requirementLine(row.stat().map(StatType::displayName)
                    .orElseGet(() -> Component.translatable("tooltip.mitofus.requirement_level")), row));
        }
        return lines;
    }

    /**
     * What an unappraised piece asks for: the level of a Normal piece (the requirement in force), plus the real level and the
     * real stat requirements that have been revealed; while the real level is hidden, a warning that it may be higher.
     */
    private static List<Component> unappraisedRequirementLines(ItemStack stack, EquipRequirements truth, PlayerStats stats,
                                                               Player player) {
        List<Component> lines = new ArrayList<>();
        int inForce = EquipLevels.normalLevel(stack.getItem(), EquipLevelBalance.current());
        EquipRequirements.Row level = new EquipRequirements.Row(Optional.empty(), stats.level(), inForce);
        lines.add(Component.translatable("tooltip.mitofus.requires").withStyle(ChatFormatting.GRAY));
        lines.add(requirementLine(Component.translatable("tooltip.mitofus.requirement_level_unappraised"), level));
        if (AppraisalService.isRevealed(stack, AppraisalRules.LEVEL)) {
            lines.add(pending(Component.literal("  ").append(
                    Component.translatable("tooltip.mitofus.requires_level_appraised", truth.level()))));
        } else {
            // Said of every piece whose level is still hidden, a Common one too, so it gives nothing away.
            lines.add(pending(Component.literal("  ").append(Component.translatable("tooltip.mitofus.level_may_rise"))));
        }
        for (StatType stat : StatType.values()) {
            Integer needed = truth.stats().get(stat);
            if (needed != null && AppraisalService.isRevealed(stack, AppraisalRules.statKey(stat.getSerializedName()))) {
                lines.add(pending(Component.literal("  ").append(
                        Component.translatable("tooltip.mitofus.requires_stat_appraised", needed, stat.displayName()))));
            }
        }
        if (!level.met()) {
            lines.add(EquipLock.tooltipLine(player, stack).copy().withStyle(ChatFormatting.RED));
        }
        return lines;
    }

    private static Component requirementLine(Component label, EquipRequirements.Row row) {
        return Component.literal("  ").append(requirement(label, row)).withStyle(row.met() ? ChatFormatting.GRAY : ChatFormatting.RED);
    }

    /** What the player has of what is asked, and in words whether it is enough: "Strength: 17/20 · Missing 3". The refusal says it too. */
    static Component requirement(Component label, EquipRequirements.Row row) {
        if (row.met()) {
            return Component.translatable("tooltip.mitofus.requirement_met", label, row.current(), row.needed());
        }
        return Component.translatable(row.missing() == 1 ? "tooltip.mitofus.requirement_missing.one" : "tooltip.mitofus.requirement_missing.many",
                label, row.current(), row.needed(), row.missing());
    }

    /** An effect's name and value, as both signature and rolled lines show it (no trailing space for value-less effects). */
    private static MutableComponent appendEffect(MutableComponent line, Component name, Component value) {
        line.append(name);
        return value.getString().isEmpty() ? line : line.append(" ").append(value);
    }

    /** A signature effect line: indented like a rolled bonus and green like any effect in force, led by its label. */
    private static Component signatureLine(Component effect) {
        return Component.literal("  ")
                .append(Component.translatable("tooltip.mitofus.signature").withStyle(ChatFormatting.GOLD))
                .append(Component.literal(" · ").withStyle(ChatFormatting.GRAY))
                .append(effect.copy().withStyle(ChatFormatting.GREEN));
    }

    /** The signature rules that are not item options: crossbow piercing and load time, a wider sweep, bow draw, marked and homing arrows, spell statuses, a flask. */
    static List<Component> signatureRuleLines(SignatureDefinition signature) {
        List<Component> rules = new ArrayList<>();
        if (signature.piercing() > 0) {
            rules.add(Component.translatable(signature.piercing() == 1 ? "tooltip.mitofus.signature_piercing.one"
                    : "tooltip.mitofus.signature_piercing.many", signature.piercing()));
        }
        if (signature.extraChargeTicks() != 0) {
            String seconds = EquipmentRules.formatBonus(Math.abs(signature.extraChargeTicks()) / 20.0);
            rules.add(Component.translatable(signature.extraChargeTicks() > 0 ? "tooltip.mitofus.signature_charge.slower"
                    : "tooltip.mitofus.signature_charge.faster", seconds));
        }
        if (signature.sweepExtraDegrees() > 0) {
            rules.add(Component.translatable("tooltip.mitofus.signature_sweep", signature.sweepExtraDegrees()));
        }
        signature.bow().ifPresent(bow -> {
            if (bow.drawSpeed() != 1f) {
                rules.add(Component.translatable(bow.drawSpeed() > 1f ? "tooltip.mitofus.signature_draw.faster"
                        : "tooltip.mitofus.signature_draw.slower", EquipmentRules.formatPercent(Math.abs(bow.drawSpeed() - 1f))));
            }
            if (bow.markEvery() > 0 && bow.markEffect().isPresent()) {
                rules.add(Component.translatable("tooltip.mitofus.signature_mark", bow.markEvery(),
                        Component.translatable(bow.markEffect().get().value().getDescriptionId()),
                        EquipmentRules.formatBonus(bow.markDuration() / 20.0)));
            }
            if (bow.homingTurn() > 0) {
                rules.add(Component.translatable("tooltip.mitofus.signature_homing", EquipmentRules.formatBonus(bow.homingRange())));
            }
        });
        signature.spellStatus().ifPresent(spell -> {
            Component element = Component.translatable("element." + spell.element().getNamespace() + "." + spell.element().getPath());
            Component status = Component.translatable("status." + spell.status().getNamespace() + "." + spell.status().getPath());
            String seconds = EquipmentRules.formatBonus(spell.durationTicks() / 20.0);
            rules.add(spell.chance() >= 1.0
                    ? Component.translatable("tooltip.mitofus.signature_spell_status", element, status, seconds)
                    : Component.translatable("tooltip.mitofus.signature_spell_status.chance", element,
                    EquipmentRules.formatPercent((float) spell.chance()), status, seconds));
        });
        signature.flask().ifPresent(flask -> rules.add(Component.translatable("tooltip.mitofus.signature_flask")));
        return rules;
    }
}
