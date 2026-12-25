package com.orijua.mitofus.feature.skill;

import com.orijua.mitofus.Mitofus;
import com.orijua.mitofus.core.registry.Definitions;
import com.orijua.mitofus.feature.talent.SkillVariants;
import com.orijua.mitofus.feature.talent.TalentEffects;
import com.orijua.mitofus.core.registry.ModAttachments;
import com.orijua.mitofus.core.registry.ModDatapackRegistries;
import com.orijua.mitofus.core.config.SkillBalance;
import com.orijua.mitofus.feature.effect.ActiveTraits;
import com.orijua.mitofus.feature.effect.BonusType;
import com.orijua.mitofus.feature.effect.EffectContext;
import com.orijua.mitofus.feature.effect.EffectEngine;
import com.orijua.mitofus.feature.effect.EffectSource;
import com.orijua.mitofus.feature.effect.EffectTargets;
import com.orijua.mitofus.feature.equipment.AppraisalService;
import com.orijua.mitofus.feature.equipment.EquipmentEvents;
import com.orijua.mitofus.feature.vfx.VfxEvents;
import com.orijua.mitofus.feature.mob.Restraint;
import com.orijua.mitofus.feature.equipment.option.RolledOption;
import com.orijua.mitofus.feature.progression.ProgressionService;
import com.orijua.mitofus.feature.training.TrainingTargets;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.common.NeoForge;

import java.util.Optional;

/** Server-side skill operations: learning, slotting and casting. Every rule is checked here. */
public final class SkillService {
    /** The fourth skill key: casts the held weapon's own skill instead of a learned one. */
    public static final int WEAPON_SLOT = SlotRules.MAX_SLOTS;

    public enum Result { SUCCESS, EMPTY_SLOT, UNKNOWN_SKILL, WRONG_ITEM, REQUIREMENTS_UNMET, ON_COOLDOWN, NO_MANA, RESTRAINED, CONDITION_UNMET }

    /** What only the player hears when a skill reaches a new mastery rank; the levels inside a rank only show their message. */
    public static final ResourceLocation MASTERY_RANK_CUE = Mitofus.id("mastery/rank_up");

    /** The game time of each player's last cast, for the pause between skills. Not saved: a restart simply starts with no pause. */
    private static final java.util.Map<java.util.UUID, Long> lastCast = new java.util.concurrent.ConcurrentHashMap<>();

    /** How far a skill that needs a target looks for it. */
    public static final double TARGET_RANGE = 16.0;

    private SkillService() {
    }

    public static PlayerSkills get(ServerPlayer player) {
        return player.getData(ModAttachments.PLAYER_SKILLS);
    }

    public static Optional<SkillDefinition> definition(ServerPlayer player, ResourceLocation id) {
        return Definitions.get(player.level(), ModDatapackRegistries.SKILL, id);
    }

    /** @return false if the skill was not known. Used when a talent that taught it is refunded. */
    public static boolean forget(ServerPlayer player, ResourceLocation skill) {
        PlayerSkills skills = get(player);
        if (!skills.knows(skill)) {
            return false;
        }
        player.setData(ModAttachments.PLAYER_SKILLS, skills.forget(skill));
        ActiveTraits.apply(player);
        return true;
    }

    /** @return false if the skill doesn't exist or is already known. */
    public static boolean learn(ServerPlayer player, ResourceLocation skill) {
        PlayerSkills skills = get(player);
        if (skills.knows(skill) || definition(player, skill).isEmpty()) {
            return false;
        }
        // Access is back: a cooldown paused when it was lost (see FormService.sync) runs again with the time it had left.
        player.setData(ModAttachments.PLAYER_SKILLS, skills.learn(skill, ProgressionService.get(player).level())
                .resumeCooldown(skill, player.level().getGameTime()));
        ActiveTraits.apply(player); // a skill's passive counts from the moment it is learned
        return true;
    }

    public static void assign(ServerPlayer player, int slot, Optional<ResourceLocation> skill) {
        PlayerSkills skills = get(player);
        if (!SlotRules.isOpen(ProgressionService.get(player).level(), slot) || skill.filter(s -> !skills.knows(s)).isPresent()) {
            return;
        }
        player.setData(ModAttachments.PLAYER_SKILLS, skills.withSlot(slot, skill));
    }

    /** Casts the skill in slot {@code slot} (0-44, page after page), or the held weapon's skill for {@link #WEAPON_SLOT}. */
    public static Result use(ServerPlayer player, int slot) {
        if (slot != WEAPON_SLOT && !SlotRules.isOpen(ProgressionService.get(player).level(), slot)) {
            return Result.EMPTY_SLOT;
        }
        Optional<ResourceLocation> id = slot == WEAPON_SLOT ? weaponSkill(player.getMainHandItem()) : get(player).slot(slot);
        if (id.isEmpty()) {
            return Result.EMPTY_SLOT;
        }
        return cast(player, id.get(), slot == WEAPON_SLOT);
    }

    /**
     * The skill a weapon lets its holder cast (a skill option, e.g. Bisection on a Legendary Guadalete), if any.
     * Works on both sides, so the HUD can show it.
     */
    public static Optional<ResourceLocation> weaponSkill(ItemStack weapon) {
        for (RolledOption rolled : AppraisalService.activeOptions(weapon)) {
            Optional<ResourceLocation> skill = Definitions.get(ModDatapackRegistries.ITEM_OPTION, rolled.option())
                    .flatMap(def -> def.effect().grantedSkill());
            if (skill.isPresent()) {
                return skill;
            }
        }
        return Optional.empty();
    }

    /**
     * Checks the item, requirements, cooldown and mana, then casts and wears the held weapon (see {@link WeaponWearRules}).
     * The skill need not be learned (weapon skills). A learned skill with a chosen variant (see {@link SkillVariants}) plays the
     * variant's effects, conditions and name; cost, cooldown, wear, talent boosts and mastery stay those of the base skill.
     */
    private static Result cast(ServerPlayer player, ResourceLocation id, boolean fromWeaponSlot) {
        PlayerSkills skills = get(player);
        Optional<SkillDefinition> found = definition(player, id);
        if (found.isEmpty()) {
            return Result.UNKNOWN_SKILL;
        }
        SkillDefinition skill = found.get();
        SkillDefinition played = fromWeaponSlot || !skills.knows(id) ? skill
                : SkillVariants.active(player, id).flatMap(variant -> definition(player, variant)).orElse(skill);
        long now = player.level().getGameTime();

        if (played.dealsDamage() && Restraint.isRestrained(player)) {
            return fail(player, Result.RESTRAINED, Component.translatable("message.mitofus.restraint.skill_refused"));
        }
        if (!skill.canUseWith(player.getMainHandItem())) {
            return fail(player, Result.WRONG_ITEM, Component.translatable("message.mitofus.wrong_item", skill.name()));
        }
        if (!EquipmentEvents.meetsRequirements(player, player.getMainHandItem())) {
            return fail(player, Result.REQUIREMENTS_UNMET, Component.translatable("message.mitofus.requirements_unmet"));
        }
        // One cast at a time: a short pause between two active skills, so they cannot all go off at once.
        if (now - lastCast.getOrDefault(player.getUUID(), Long.MIN_VALUE / 2) < SkillBalance.current().globalCooldownTicks()) {
            return Result.ON_COOLDOWN;
        }
        long remaining = skills.cooldownRemaining(id, now);
        if (remaining > 0) {
            return fail(player, Result.ON_COOLDOWN, Component.translatable("message.mitofus.cooldown",
                    skill.name(), String.format("%.1f", remaining / 20.0)));
        }
        TalentEffects.SkillTuning tuning = TalentEffects.tuning(player, id);
        float manaCost = tuning.mana(skill.manaCost());
        float mana = player.getData(ModAttachments.MANA);
        if (mana < manaCost) {
            return fail(player, Result.NO_MANA, Component.translatable("message.mitofus.no_mana", skill.name()));
        }

        EffectContext context = EffectContext.of(player, EffectSource.skill(id, played.name()), ProgressionService.effectiveStats(player));
        if (played.countersBlock()) {
            // A counter strikes back at the attacker whose blow was blocked, wherever the player is looking.
            Optional<LivingEntity> attacker = CounterWindow.attacker(player);
            if (attacker.isPresent()) {
                context = context.aimedAt(attacker.get());
            }
        } else if (played.needsTarget()) {
            Optional<LivingEntity> target = EffectTargets.lookTarget(player, TARGET_RANGE);
            if (target.isPresent()) {
                context = context.withTarget(target.get());
            }
        }
        // Conditions are checked before anything is spent: a refused cast costs nothing (and a counter keeps its window).
        if (!EffectEngine.canApply(played.conditions(), context)) {
            return fail(player, Result.CONDITION_UNMET, Component.translatable(played.countersBlock()
                    ? "message.mitofus.counter_unmet" : "message.mitofus.condition_unmet", played.name()));
        }
        // Item skills (Bisection) and skills not learned don't grow.
        boolean grows = !fromWeaponSlot && skills.knows(id);
        SkillMastery mastery = player.getData(ModAttachments.SKILL_MASTERY);
        int level = grows ? mastery.level(id) : 1;
        EffectContext ready = context.withSkillLevel(level).withMagnitude((float) tuning.damage());
        TrainingTargets.Cast<EffectEngine.Outcome> cast = TrainingTargets.cast(player, played.dealsDamage(),
                () -> EffectEngine.run(played.effects(), played.conditions(), ready));
        if (played.swingsArm()) {
            // The vanilla arm swing, seen by the caster and everyone tracking them; poses, if installed, play on top.
            player.swing(InteractionHand.MAIN_HAND, true);
        }
        if (grows && cast.outcome() == EffectEngine.Outcome.ACTED && !cast.onlyTraining()) {
            recordUse(player, id, skill, mastery, level);
        }
        if (played.countersBlock()) {
            CounterWindow.close(player); // one counter per block
        }
        int wear = WeaponWearRules.wear(skill.requiredItem().isPresent(), fromWeaponSlot, skill.weaponWear(),
                player.hasInfiniteMaterials());
        if (wear > 0) {
            player.getMainHandItem().hurtAndBreak(wear, player, EquipmentSlot.MAINHAND);
        }
        lastCast.put(player.getUUID(), now);
        player.setData(ModAttachments.MANA, mana - manaCost);
        player.setData(ModAttachments.PLAYER_SKILLS, skills.withCooldown(id, now + Math.round(tuning.cooldownTicks(skill.cooldownTicks())
                * Math.max(0, 1 - ActiveTraits.total(player, BonusType.COOLDOWN_REDUCTION)))));
        player.displayClientMessage(played.name(), true);
        NeoForge.EVENT_BUS.post(new SkillUsedEvent(player, id));
        return Result.SUCCESS;
    }

    /** One successful use more; tells the player when the skill reaches a new level. */
    private static void recordUse(ServerPlayer player, ResourceLocation id, SkillDefinition skill, SkillMastery before, int levelBefore) {
        SkillMastery after = before.withUse(id);
        player.setData(ModAttachments.SKILL_MASTERY, after);
        int levelAfter = after.level(id);
        if (levelAfter > levelBefore) {
            player.sendSystemMessage(Component.translatable("message.mitofus.skill_level_up", skill.name(),
                    MasteryText.rank(levelAfter), MasteryRules.levelInRank(levelAfter)));
            if (MasteryRules.rank(levelAfter) > MasteryRules.rank(levelBefore)) {
                VfxEvents.toSelf(player, MASTERY_RANK_CUE);
            }
        }
    }

    private static Result fail(ServerPlayer player, Result result, Component message) {
        player.displayClientMessage(message, true);
        return result;
    }
}
