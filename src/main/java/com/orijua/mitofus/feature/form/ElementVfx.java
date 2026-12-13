package com.orijua.mitofus.feature.form;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.resources.ResourceLocation;

import java.util.List;
import java.util.Optional;

/**
 * The look of the forms of one element, the {@code vfx} of its element type JSON. Every form of the element shares it.
 * <ul>
 *   <li>{@code equip} and {@code unequip}: the cues played when a form of this element is put on or taken off.</li>
 *   <li>{@code aura_steps}: the aura cue from each form level on, in rising order. The step a form shows is the number
 *       of these levels it has reached.</li>
 *   <li>{@code strong_hit}: the cue on a target this element hits with the advantage (the matchup multiplier above 1).</li>
 *   <li>{@code boss_aura}: the aura cue of a boss of this element in each of its phases, from phase one on. A boss in a
 *       later phase than the list holds keeps the last one.</li>
 * </ul>
 * The cues are client resources ({@code assets/<namespace>/vfx/}); the aura cue also holds the body layer.
 */
public record ElementVfx(Optional<ResourceLocation> equip, Optional<ResourceLocation> unequip, List<AuraStep> auraSteps,
                         Optional<ResourceLocation> strongHit, List<ResourceLocation> bossAura) {
    public static final ElementVfx NONE = new ElementVfx(Optional.empty(), Optional.empty(), List.of());

    public ElementVfx(Optional<ResourceLocation> equip, Optional<ResourceLocation> unequip, List<AuraStep> auraSteps) {
        this(equip, unequip, auraSteps, Optional.empty(), List.of());
    }

    /** From form level {@code level} on, the aura is {@code cue}. */
    public record AuraStep(int level, ResourceLocation cue) {
        public static final Codec<AuraStep> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Codec.intRange(1, FormRules.MAX_LEVEL).fieldOf("level").forGetter(AuraStep::level),
                ResourceLocation.CODEC.fieldOf("cue").forGetter(AuraStep::cue)
        ).apply(instance, AuraStep::new));
    }

    public static final Codec<ElementVfx> CODEC = RecordCodecBuilder.<ElementVfx>create(instance -> instance.group(
            ResourceLocation.CODEC.optionalFieldOf("equip").forGetter(ElementVfx::equip),
            ResourceLocation.CODEC.optionalFieldOf("unequip").forGetter(ElementVfx::unequip),
            AuraStep.CODEC.listOf().optionalFieldOf("aura_steps", List.of()).forGetter(ElementVfx::auraSteps),
            ResourceLocation.CODEC.optionalFieldOf("strong_hit").forGetter(ElementVfx::strongHit),
            ResourceLocation.CODEC.listOf().optionalFieldOf("boss_aura", List.of()).forGetter(ElementVfx::bossAura)
    ).apply(instance, ElementVfx::new)).validate(ElementVfx::validate);

    private static DataResult<ElementVfx> validate(ElementVfx vfx) {
        for (int i = 1; i < vfx.auraSteps.size(); i++) {
            if (vfx.auraSteps.get(i).level() <= vfx.auraSteps.get(i - 1).level()) {
                return DataResult.error(() -> "aura_steps must be in rising level order");
            }
        }
        return DataResult.success(vfx);
    }

    /** The aura step of a form at {@code formLevel}: how many step levels it has reached (0 = no aura). */
    public int step(int formLevel) {
        int step = 0;
        for (AuraStep aura : auraSteps) {
            if (formLevel >= aura.level()) {
                step++;
            }
        }
        return step;
    }

    /** The aura cue of a step, if the element has that step. */
    public Optional<ResourceLocation> auraCue(int step) {
        return step >= 1 && step <= auraSteps.size() ? Optional.of(auraSteps.get(step - 1).cue()) : Optional.empty();
    }

    /** The aura cue of a boss of this element in {@code phase} (from 1); past the end of the list, the last one. */
    public Optional<ResourceLocation> bossAuraCue(int phase) {
        if (phase < 1 || bossAura.isEmpty()) {
            return Optional.empty();
        }
        return Optional.of(bossAura.get(Math.min(phase, bossAura.size()) - 1));
    }
}
