package com.orijua.mitofus.feature.equipment;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.orijua.mitofus.core.registry.Definitions;
import com.orijua.mitofus.core.registry.ModDataComponents;
import com.orijua.mitofus.core.registry.ModDatapackRegistries;
import com.orijua.mitofus.feature.equipment.option.RolledOption;
import com.orijua.mitofus.feature.vfx.Vfx;
import com.orijua.mitofus.feature.weapon.AgingState;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * What a named weapon or armor piece always does, from data/<namespace>/mitofus/signature/<item path>.json; the file's id
 * is the item's id (data/mitofus/mitofus/signature/dry_amber_sword.json is mitofus:dry_amber_sword).
 * <ul>
 * <li>{@code options}: item options with a set value that every copy of the item has, on top of any rolled ones, so a
 * change in the JSON reaches the copies players already own.</li>
 * <li>{@code piercing} and {@code extra_charge_ticks}: crossbows. Enemies a bolt passes through, and ticks added to (or,
 * negative, taken from) the vanilla charge time.</li>
 * <li>{@code aging}: pieces that age with blows (see {@link Aging}).</li>
 * <li>{@code bow}: bows (see {@link Bow}).</li>
 * <li>{@code sweep_extra_degrees}: degrees the weapon adds, in the main hand, to the arc of skills that opt in with
 * {@code widened_by_weapon} (the Heavy Strike sweep); see {@code AreaDamageEffect}.</li>
 * <li>{@code worn_at}: share of durability left (0.25 = 25 %) at or below which the item shows its worn look; 0 = never.
 * Only the look changes.</li>
 * <li>{@code arrow_look}: bows and crossbows. The look of the plain arrows they shoot, e.g. {@code mitofus:watchtower_bolt}
 * for {@code textures/entity/projectiles/watchtower_bolt.png}; see {@code ArrowLooks}. Only the look changes.</li>
 * <li>{@code spell_status}: what the weapon adds, in the main hand, to the damaging spells of one element (the Almond
 * Staff); see {@link SpellStatus}.</li>
 * <li>{@code flask}: the liquids the weapon's flask takes (the Alchemist's Staff); see {@link Flask}.</li>
 * </ul>
 */
public record SignatureDefinition(List<RolledOption> options, int piercing, int extraChargeTicks, Optional<Aging> aging,
                                  Optional<Bow> bow, int sweepExtraDegrees, float wornAt,
                                  Optional<ResourceLocation> arrowLook, Optional<SpellStatus> spellStatus,
                                  Optional<Flask> flask) {
    public static final Codec<SignatureDefinition> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            RolledOption.CODEC.listOf().optionalFieldOf("options", List.of()).forGetter(SignatureDefinition::options),
            Codec.intRange(0, 5).optionalFieldOf("piercing", 0).forGetter(SignatureDefinition::piercing),
            Codec.intRange(-20, 40).optionalFieldOf("extra_charge_ticks", 0).forGetter(SignatureDefinition::extraChargeTicks),
            Aging.CODEC.optionalFieldOf("aging").forGetter(SignatureDefinition::aging),
            Bow.CODEC.optionalFieldOf("bow").forGetter(SignatureDefinition::bow),
            Codec.intRange(0, 90).optionalFieldOf("sweep_extra_degrees", 0).forGetter(SignatureDefinition::sweepExtraDegrees),
            Codec.floatRange(0, 1).optionalFieldOf("worn_at", 0f).forGetter(SignatureDefinition::wornAt),
            ResourceLocation.CODEC.optionalFieldOf("arrow_look").forGetter(SignatureDefinition::arrowLook),
            SpellStatus.CODEC.optionalFieldOf("spell_status").forGetter(SignatureDefinition::spellStatus),
            Flask.CODEC.optionalFieldOf("flask").forGetter(SignatureDefinition::flask)
    ).apply(instance, SignatureDefinition::new));

    /**
     * Stages reached with blows: stage 0 from new, stage i once {@code stage_hits[i - 1]} blows are counted (rising).
     * {@code stage_options[i]} are the extra options of stage i, so there is one list more than thresholds.
     */
    public record Aging(List<Integer> stageHits, List<List<RolledOption>> stageOptions) {
        public static final Codec<Aging> CODEC = RecordCodecBuilder.<Aging>create(instance -> instance.group(
                Codec.intRange(1, AgingState.MAX_HITS).listOf().fieldOf("stage_hits").forGetter(Aging::stageHits),
                RolledOption.CODEC.listOf().listOf().fieldOf("stage_options").forGetter(Aging::stageOptions)
        ).apply(instance, Aging::new)).validate(Aging::validate);

        private static DataResult<Aging> validate(Aging aging) {
            for (int i = 1; i < aging.stageHits.size(); i++) {
                if (aging.stageHits.get(i) <= aging.stageHits.get(i - 1)) {
                    return DataResult.error(() -> "stage_hits must rise: " + aging.stageHits);
                }
            }
            return aging.stageOptions.size() == aging.stageHits.size() + 1 ? DataResult.success(aging)
                    : DataResult.error(() -> "stage_options needs one list per stage (" + (aging.stageHits.size() + 1) + ")");
        }

        /** The stage {@code hits} blows reach. */
        public int stage(int hits) {
            int stage = 0;
            while (stage < stageHits.size() && hits >= stageHits.get(stage)) {
                stage++;
            }
            return stage;
        }
    }

    /**
     * {@code draw_speed}: how much faster the bow draws (1.2 = 20% faster). {@code mark_every} with {@code mark_effect} and
     * {@code mark_duration}: every Nth arrow carries that effect. {@code homing_turn} (radians a tick) and
     * {@code homing_range}: a fully drawn arrow steers toward the creature the archer aimed at.
     */
    public record Bow(float drawSpeed, int markEvery, Optional<Holder<MobEffect>> markEffect, int markDuration,
                      float homingTurn, double homingRange) {
        public static final Codec<Bow> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Codec.floatRange(0.5f, 3f).optionalFieldOf("draw_speed", 1f).forGetter(Bow::drawSpeed),
                Codec.intRange(0, 20).optionalFieldOf("mark_every", 0).forGetter(Bow::markEvery),
                BuiltInRegistries.MOB_EFFECT.holderByNameCodec().optionalFieldOf("mark_effect").forGetter(Bow::markEffect),
                Codec.intRange(1, 72_000).optionalFieldOf("mark_duration", 40).forGetter(Bow::markDuration),
                Codec.floatRange(0f, 1f).optionalFieldOf("homing_turn", 0f).forGetter(Bow::homingTurn),
                Codec.doubleRange(0, 128).optionalFieldOf("homing_range", 0d).forGetter(Bow::homingRange)
        ).apply(instance, Bow::new));
    }

    /**
     * A damaging spell of {@code element} cast with this weapon in the main hand plays {@code cast_cue} on the caster (hit
     * or miss), and each target its hit reaches gets {@code status} for {@code duration_ticks} at {@code chance}, with the
     * status's own limits and immunity; {@code hit_cue} plays on each target that got it. A {@code chance} of 1 always
     * gives the status (the status's {@code max_chance} does not cut it); only immunity can stop it.
     */
    public record SpellStatus(ResourceLocation element, ResourceLocation status, double chance, int durationTicks,
                              Optional<ResourceLocation> castCue, Optional<ResourceLocation> hitCue) {
        public static final Codec<SpellStatus> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                ResourceLocation.CODEC.fieldOf("element").forGetter(SpellStatus::element),
                ResourceLocation.CODEC.fieldOf("status").forGetter(SpellStatus::status),
                Codec.doubleRange(0, 1).optionalFieldOf("chance", 1.0).forGetter(SpellStatus::chance),
                Codec.intRange(1, 600).fieldOf("duration_ticks").forGetter(SpellStatus::durationTicks),
                ResourceLocation.CODEC.optionalFieldOf("cast_cue").forGetter(SpellStatus::castCue),
                ResourceLocation.CODEC.optionalFieldOf("hit_cue").forGetter(SpellStatus::hitCue)
        ).apply(instance, SpellStatus::new));
    }

    /**
     * A flask filled from a bucket ({@code feature.weapon.FlaskStaffItem}). The liquid gives its element to the neutral spells
     * that take it ({@code takes_weapon_element}), cast with this weapon in the main hand. Casting does not use it up.
     */
    public record Flask(List<Fill> fills) {
        public static final Codec<Flask> CODEC = RecordCodecBuilder.<Flask>create(instance -> instance.group(
                Fill.CODEC.listOf().fieldOf("fills").forGetter(Flask::fills)
        ).apply(instance, Flask::new)).validate(Flask::validate);

        private static DataResult<Flask> validate(Flask flask) {
            if (flask.fills.stream().anyMatch(fill -> fill.bucket() == Items.BUCKET)) {
                return DataResult.error(() -> "minecraft:bucket empties the flask, it cannot fill it");
            }
            return flask.fills.stream().map(Fill::bucket).distinct().count() == flask.fills.size() ? DataResult.success(flask)
                    : DataResult.error(() -> "each bucket can fill the flask with one liquid only");
        }
    }

    /**
     * One liquid: the {@code bucket} it comes in and the {@code element} it gives. {@code ignites} false: the spell's bolts are
     * not fire and set nothing on fire. {@code burn_seconds} above 0: a creature its bolts hurt burns at least that long, instead of
     * the 5 seconds of a plain fire bolt. {@code vfx} replaces the spell's own cues.
     */
    public record Fill(Item bucket, ResourceLocation element, boolean ignites, int burnSeconds, Optional<Vfx> vfx) {
        public static final Codec<Fill> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                BuiltInRegistries.ITEM.byNameCodec().fieldOf("bucket").forGetter(Fill::bucket),
                ResourceLocation.CODEC.fieldOf("element").forGetter(Fill::element),
                Codec.BOOL.optionalFieldOf("ignites", true).forGetter(Fill::ignites),
                Codec.intRange(0, 60).optionalFieldOf("burn_seconds", 0).forGetter(Fill::burnSeconds),
                Vfx.CODEC.optionalFieldOf("vfx").forGetter(Fill::vfx)
        ).apply(instance, Fill::new));
    }

    /** What the flask of {@code stack} holds; empty for an empty flask, a liquid its signature does not list, or no flask. */
    public static Optional<Fill> flaskFill(ItemStack stack) {
        ResourceLocation element = stack.get(ModDataComponents.FLASK);
        return element == null ? Optional.empty() : of(stack.getItem()).flatMap(SignatureDefinition::flask)
                .flatMap(flask -> flask.fills().stream().filter(fill -> fill.element().equals(element)).findFirst());
    }

    /** The liquid {@code bucket} would put in the flask of {@code stack}, if it takes it. */
    public static Optional<Fill> flaskFillFrom(ItemStack stack, ItemStack bucket) {
        return of(stack.getItem()).flatMap(SignatureDefinition::flask)
                .flatMap(flask -> flask.fills().stream().filter(fill -> bucket.is(fill.bucket())).findFirst());
    }

    /** The {@code spell_status} rule of {@code stack} for spells of {@code element}; empty for any other weapon or element. */
    public static Optional<SpellStatus> spellStatus(ItemStack stack, Optional<ResourceLocation> element) {
        if (stack.isEmpty() || element.isEmpty()) {
            return Optional.empty();
        }
        return of(stack.getItem()).flatMap(SignatureDefinition::spellStatus).filter(rule -> rule.element().equals(element.get()));
    }

    public static Optional<SignatureDefinition> of(Item item) {
        return Definitions.get(ModDatapackRegistries.SIGNATURE, BuiltInRegistries.ITEM.getKey(item));
    }

    /** Degrees {@code stack} adds to a weapon-widened sweep (0 for an empty hand or an item without the rule). */
    public static int sweepExtraDegrees(ItemStack stack) {
        return stack.isEmpty() ? 0 : of(stack.getItem()).map(SignatureDefinition::sweepExtraDegrees).orElse(0);
    }

    /** Whether the stack shows its worn look: its durability left is at or below its signature's {@code worn_at}. */
    public static boolean isWorn(ItemStack stack) {
        if (stack.isEmpty() || !stack.isDamageableItem()) {
            return false;
        }
        float wornAt = of(stack.getItem()).map(SignatureDefinition::wornAt).orElse(0f);
        int max = stack.getMaxDamage();
        return wornAt > 0 && max - stack.getDamageValue() <= max * wornAt;
    }

    /** The aging stage of the stack (0 for a piece that does not age). */
    public static int agingStage(ItemStack stack) {
        int hits = stack.getOrDefault(ModDataComponents.AGING, AgingState.NEW).hits();
        return of(stack.getItem()).flatMap(SignatureDefinition::aging).map(aging -> aging.stage(hits)).orElse(0);
    }

    /** The fixed options of the stack's item, with those of its aging stage; empty for items with no signature. */
    public static List<RolledOption> optionsOf(ItemStack stack) {
        if (stack.isEmpty()) {
            return List.of();
        }
        return of(stack.getItem()).map(signature -> signature.optionsFor(stack)).orElse(List.of());
    }

    private List<RolledOption> optionsFor(ItemStack stack) {
        if (aging.isEmpty()) {
            return options;
        }
        int hits = stack.getOrDefault(ModDataComponents.AGING, AgingState.NEW).hits();
        List<RolledOption> all = new ArrayList<>(options);
        all.addAll(aging.get().stageOptions().get(aging.get().stage(hits)));
        return all;
    }
}
