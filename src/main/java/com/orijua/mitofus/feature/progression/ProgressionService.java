package com.orijua.mitofus.feature.progression;

import com.orijua.mitofus.core.config.Balance;
import com.orijua.mitofus.core.registry.Definitions;
import com.orijua.mitofus.feature.effect.BonusType;
import com.orijua.mitofus.feature.effect.ActiveTraits;
import com.orijua.mitofus.core.registry.ModAttachments;
import com.orijua.mitofus.core.save.PreservedAttachments;
import com.orijua.mitofus.feature.talent.TalentEffects;
import com.orijua.mitofus.core.registry.ModDatapackRegistries;
import com.orijua.mitofus.feature.equipment.AppraisalService;
import com.orijua.mitofus.feature.equipment.EquipLevels;
import com.orijua.mitofus.feature.equipment.EquipRequirements;
import com.orijua.mitofus.feature.equipment.EquipmentBonuses;
import com.orijua.mitofus.feature.equipment.option.RolledOption;
import com.orijua.mitofus.feature.world.MitofusWorld;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.common.NeoForge;

import java.util.ArrayList;
import java.util.List;

/**
 * Progression of a player: the only place that writes PlayerStats, and the one place that
 * gathers the stat sources (allocated points, class, titles) into the effective stats.
 */
public final class ProgressionService {
    private ProgressionService() {
    }

    /** Allocated stats only, as shown on the "+" rows. */
    public static PlayerStats get(Player player) {
        return player.getData(ModAttachments.PLAYER_STATS);
    }

    /** Allocated stats plus every other source in {@link #modifiers}. Use this for every gameplay check; works on both sides. */
    public static PlayerStats effectiveStats(Player player) {
        return ProgressionRules.effective(get(player), modifiers(player));
    }

    /** The blacksmith level with what its mastery adds: what every forge, smelter and apprentice rule uses. */
    public static int effectiveSmithingLevel(Player player) {
        return blacksmith(player).total();
    }

    /** The blacksmith level: smithing XP (earned by everyone) up to what the profession may reach now, plus what its mastery adds. */
    public static BlacksmithLevel blacksmith(Player player) {
        int bonus = ProfessionService.activeForms(player).stream().mapToInt(JobDefinition::smithingBonus).sum();
        return BlacksmithLevel.of(get(player).smithingXp(), bonus, ProfessionService.cap(player, ClassService.BLACKSMITH),
                ProfessionService.get(player).mastered(ClassService.BLACKSMITH));
    }

    /** The definitions of the classes the player has placed in their slots, in slot order. */
    public static List<PlayerClassDefinition> classes(Player player) {
        List<PlayerClassDefinition> result = new ArrayList<>();
        for (ClassSlot slot : player.getData(ModAttachments.PLAYER_CLASSES).slots()) {
            Definitions.get(player.level(), ModDatapackRegistries.PLAYER_CLASS, slot.classId()).ifPresent(result::add);
        }
        return result;
    }

    /**
     * Every contribution to the base stats, each tagged with where it comes from (the stat tooltip lists them).
     * A new source (equipment, talents, sets, buffs, guild...) only needs to add its modifiers here.
     */
    public static List<StatModifier> modifiers(Player player) {
        return withActiveEquipment(player, baseModifiers(player), ItemStack.EMPTY);
    }

    /** Stats without what the worn equipment gives (allocation, class, titles). */
    public static PlayerStats statsWithoutEquipment(Player player) {
        return ProgressionRules.effective(get(player), baseModifiers(player));
    }

    /**
     * The stats item requirements are checked against: allocation, class and titles plus what the other worn
     * equipment gives (the user's decision of 2026-11-17: gear stats count as the character's own). An item can
     * never meet its own requirements with the stats it gives, see {@link #withActiveEquipment}.
     */
    public static PlayerStats statsForRequirements(Player player) {
        return effectiveStats(player);
    }

    /**
     * The same stats without what {@code piece} itself gives when it is worn, to show next to its own requirements. Whether they are
     * met never differs from {@link #statsForRequirements(Player)}: equipment only adds stats, and a piece counts only once the rest meet them.
     */
    public static PlayerStats statsForRequirements(Player player, ItemStack piece) {
        return ProgressionRules.effective(get(player), withActiveEquipment(player, baseModifiers(player), piece));
    }

    private static List<StatModifier> baseModifiers(Player player) {
        List<StatModifier> modifiers = new ArrayList<>(StatModifier.base());
        modifiers.addAll(StatModifier.allocated(get(player)));
        // The bonuses of every class in a slot add up. Of the professions only a legendary form has any, while its mastery is held.
        classes(player).forEach(c -> modifiers.addAll(StatModifier.fromBonuses(new StatSource(c.name()), c.bonusStats())));
        ProfessionService.activeForms(player).forEach(form -> modifiers.addAll(StatModifier.fromBonuses(new StatSource(form.name()), form.bonusStats())));
        modifiers.addAll(TalentEffects.statModifiers(player));
        for (var titleId : player.getData(ModAttachments.PLAYER_IDENTITY).titles()) {
            Definitions.get(player.level(), ModDatapackRegistries.TITLE, titleId)
                    .ifPresent(t -> modifiers.addAll(StatModifier.fromBonuses(new StatSource(t.name()), t.bonusStats())));
        }
        return modifiers;
    }

    /**
     * The base modifiers plus those of the worn items whose requirements are met, and so whose stat options count. It grows from the base stats
     * one round at a time: an item joins when the base stats plus what the already active items give meet its
     * requirements, so no item (or pair of items) can lift itself over its own requirements. The stack {@code except} is left out.
     */
    private static List<StatModifier> withActiveEquipment(Player player, List<StatModifier> base, ItemStack except) {
        List<StatModifier> modifiers = new ArrayList<>(base);
        List<ItemStack> pending = new ArrayList<>(EquipmentBonuses.wornEquipment(player));
        pending.removeIf(stack -> stack == except);
        boolean changed = true;
        while (changed) {
            changed = false;
            PlayerStats stats = ProgressionRules.effective(get(player), modifiers);
            for (var it = pending.iterator(); it.hasNext(); ) {
                ItemStack stack = it.next();
                EquipRequirements requirements = EquipLevels.requirements(stack).orElse(null);
                if (requirements == null || requirements.metBy(stats)) {
                    it.remove();
                    changed = true;
                    StatSource source = new StatSource(stack.getHoverName());
                    for (RolledOption rolled : AppraisalService.activeOptions(stack)) {
                        Definitions.get(player.level(), ModDatapackRegistries.ITEM_OPTION, rolled.option())
                                .ifPresent(def -> def.effect().statModifiers(source, rolled.value(), modifiers::add));
                    }
                }
            }
        }
        return modifiers;
    }

    /** What a free respec request did: only {@link #DONE} changed anything. */
    public enum FreeRespec { DONE, ALREADY_USED, NOTHING_INVESTED }

    /**
     * The one free attribute respec of the character (K, Profile): every invested attribute point comes back and the free respec is
     * spent in the same change. Level, XP, talents and everything else stay. Refused, with nothing spent, once it is used or when no
     * point is invested, so a repeated or stale request does nothing. Later respecs use the paid respec scroll.
     */
    public static FreeRespec freeRespec(ServerPlayer player) {
        PlayerStats before = get(player);
        if (before.freeRespecUsed()) {
            player.displayClientMessage(Component.translatable("message.mitofus.free_respec_used"), true);
            return FreeRespec.ALREADY_USED;
        }
        if (before.investedPoints() <= 0) {
            player.displayClientMessage(Component.translatable("message.mitofus.respec_nothing"), true);
            return FreeRespec.NOTHING_INVESTED;
        }
        PlayerStats after = ProgressionRules.refundAll(before).withFreeRespecUsed();
        set(player, after);
        player.displayClientMessage(Component.translatable("message.mitofus.free_respec_done", after.freePoints()), true);
        player.level().playSound(null, player.blockPosition(), SoundEvents.BOOK_PAGE_TURN, SoundSource.PLAYERS, 1.0f, 1.0f);
        return FreeRespec.DONE;
    }

    /** What a paid respec request did: only {@link #DONE} changed anything. */
    public enum PaidRespec { DONE, NO_SCROLL, NOTHING_INVESTED }

    /**
     * The paid attribute respec (K, Profile): every invested attribute point comes back and one Respec Scroll from the inventory is
     * used (Creative keeps it). Refused, with nothing consumed, without a scroll or when no point is invested. It never touches the
     * free respec.
     */
    public static PaidRespec paidRespec(ServerPlayer player) {
        PlayerStats before = get(player);
        if (before.investedPoints() <= 0) {
            player.displayClientMessage(Component.translatable("message.mitofus.respec_nothing"), true);
            return PaidRespec.NOTHING_INVESTED;
        }
        net.minecraft.world.item.Item scroll = com.orijua.mitofus.core.registry.ModItems.RESPEC_SCROLL.get();
        int slot = -1;
        for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
            if (player.getInventory().getItem(i).is(scroll)) {
                slot = i;
                break;
            }
        }
        if (slot < 0) {
            player.displayClientMessage(Component.translatable("message.mitofus.respec_no_scroll"), true);
            return PaidRespec.NO_SCROLL;
        }
        PlayerStats after = ProgressionRules.refundAll(before);
        set(player, after);
        player.getInventory().getItem(slot).consume(1, player);
        player.displayClientMessage(Component.translatable("message.mitofus.respec_done", after.freePoints()), true);
        player.level().playSound(null, player.blockPosition(), SoundEvents.BOOK_PAGE_TURN, SoundSource.PLAYERS, 1.0f, 1.0f);
        return PaidRespec.DONE;
    }

    public static void set(ServerPlayer player, PlayerStats stats) {
        player.setData(ModAttachments.PLAYER_STATS, stats);
        refreshEffects(player);
    }

    /** Re-applies attribute modifiers; call after anything that changes effective stats (requirements may change too). */
    public static void refreshEffects(Player player) {
        StatEffects.apply(player, effectiveStats(player));
        ActiveTraits.apply(player);
        EquipmentBonuses.apply(player);
    }

    public static void awardXp(ServerPlayer player, int amount) {
        ProgressionRules.XpResult result = ProgressionRules.addXp(Balance.current(), get(player), amount);
        XpRateService.record(player, amount);
        ClassService.awardClassXp(player, amount);
        set(player, result.stats());
        if (result.levelsGained() > 0) {
            player.displayClientMessage(Component.translatable("message.mitofus.level_up", result.stats().level()), true);
            player.level().playSound(null, player.blockPosition(), SoundEvents.PLAYER_LEVELUP, SoundSource.PLAYERS, 1.0f, 1.2f);
            int newLevel = result.stats().level();
            NeoForge.EVENT_BUS.post(new LevelUpEvent(player, newLevel - result.levelsGained(), newLevel));
            // After the event: what it grants (titles, class) can raise the maximums, and the refill goes to the final ones.
            restoreOnLevelUp(player);
        }
    }

    /** Maximum mana: from intelligence, plus what the player's passives add. */
    public static float maxMana(Player player) {
        return ProgressionRules.maxMana(Balance.current(), effectiveStats(player).intelligence())
                + (float) ActiveTraits.total(player, BonusType.MAX_MANA);
    }

    /** Mana regenerated per second: from intelligence, plus the passives' extra percentage. */
    public static float manaRegenPerSecond(Player player) {
        return ProgressionRules.manaRegenPerSecond(Balance.current(), effectiveStats(player).intelligence())
                * (1 + (float) ActiveTraits.total(player, BonusType.MANA_REGEN));
    }

    /** Gaining a level fully heals the player and refills their mana (to the maximum their stats give now). */
    public static void restoreOnLevelUp(ServerPlayer player) {
        player.setHealth(player.getMaxHealth());
        player.setData(ModAttachments.MANA, maxMana(player));
    }

    public static void allocatePoints(ServerPlayer player, List<Integer> amounts) {
        PlayerStats before = get(player);
        PlayerStats after = ProgressionRules.allocate(before, amounts);
        if (after != before) {
            set(player, after);
        } else {
            player.displayClientMessage(Component.translatable("message.mitofus.allocation_rejected"), false);
        }
    }

    /** At login: a character created with fewer starting points gets the missing ones, once. */
    static void grantMissingStartingPoints(ServerPlayer player) {
        PlayerStats before = get(player);
        PlayerStats after = before.withStartingPoints(Balance.current().startingStatPoints());
        if (after != before && !PreservedAttachments.unresolved(player, "player_stats")) {
            set(player, after);
        }
    }

    /** Adds smithing experience, raised by the titles that boost it (Velasco's Disciple); outside Mitofus, the dimension's share. */
    public static void addSmithingXp(ServerPlayer player, int amount) {
        if (!MitofusWorld.is(player.level())) {
            amount = ProgressionRules.outsideXp(com.orijua.mitofus.core.config.OutsideBalance.current().rewards().in(player.level().dimension()).xp(), amount);
        }
        PlayerStats stats = get(player);
        long total = (long) stats.smithingXp() + ProgressionRules.boostedSmithingXp(amount, titleSmithingXpBonus(player));
        // What was earned past the limit before the masteries stays: it wakes up with the mastery.
        int limit = Math.max(stats.smithingXp(), ProfessionService.smithingXpLimit(player));
        set(player, stats.withSmithingXp((int) Math.min(limit, total)));
        ProfessionService.tellIfReady(player, ClassService.BLACKSMITH, stats.smithingLevel());
    }

    /** The sum of the {@code smithing_xp_bonus} of every title the player holds. */
    public static double titleSmithingXpBonus(Player player) {
        double bonus = 0;
        for (var titleId : player.getData(ModAttachments.PLAYER_IDENTITY).titles()) {
            bonus += Definitions.get(player.level(), ModDatapackRegistries.TITLE, titleId).map(TitleDefinition::smithingXpBonus).orElse(0.0);
        }
        return bonus;
    }
}
