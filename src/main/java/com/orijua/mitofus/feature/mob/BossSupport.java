package com.orijua.mitofus.feature.mob;

import com.orijua.mitofus.core.registry.Definitions;
import com.orijua.mitofus.core.registry.ModDatapackRegistries;
import com.orijua.mitofus.feature.form.ElementRules;
import com.orijua.mitofus.feature.form.ElementTypeDefinition;
import com.orijua.mitofus.feature.form.FormService;
import com.orijua.mitofus.feature.form.MatchupCues;
import com.orijua.mitofus.feature.vfx.VfxEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Predicate;

/**
 * What the region bosses share (#403): who sees the boss bar and its title, healing when left alone, and an elemental blow
 * to the players around a point. Each boss keeps its own phases and mechanic.
 */
public final class BossSupport {
    /** Players within this many blocks see a boss bar. */
    public static final double BAR_RANGE = 32.0;

    private BossSupport() {
    }

    /** Only players nearby see the bar, not everyone within entity tracking range. Call once a second. */
    public static void showBarNear(Mob boss, ServerBossEvent bar) {
        Set<ServerPlayer> near = new HashSet<>(((ServerLevel) boss.level()).getPlayers(
                player -> player.isAlive() && !player.isSpectator() && boss.distanceToSqr(player) <= BAR_RANGE * BAR_RANGE));
        for (ServerPlayer viewer : List.copyOf(bar.getPlayers())) {
            if (!near.contains(viewer)) {
                bar.removePlayer(viewer);
            }
        }
        near.forEach(bar::addPlayer);
    }

    /** The boss bar title: gold like every named character (see {@code NameColors}), unless the name already has a color. */
    public static Component barName(Mob boss) {
        Component name = boss.getDisplayName();
        return name.getStyle().getColor() == null ? name.copy().withStyle(ChatFormatting.GOLD) : name;
    }

    /** Tells every player who sees the bar, above the hotbar: {@code key} with the boss's name. */
    public static void announce(Mob boss, ServerBossEvent bar, String key) {
        for (ServerPlayer player : bar.getPlayers()) {
            player.displayClientMessage(Component.translatable(key, boss.getDisplayName()), true);
        }
    }

    /**
     * Left alone for {@code outOfCombatTicks}, the boss heals {@code percent} of its max health (call once a second). Returns
     * whether this heal made it whole, so the boss can calm back to phase one.
     */
    public static boolean healIfLeftAlone(Mob boss, int ticksSinceHurt, int outOfCombatTicks, double percent) {
        if (ticksSinceHurt < outOfCombatTicks || boss.getHealth() >= boss.getMaxHealth()) {
            return false;
        }
        boss.heal(boss.getMaxHealth() * (float) (percent / 100.0));
        return boss.getHealth() >= boss.getMaxHealth();
    }

    /**
     * Hurts the survival players among {@code players} within {@code radius} blocks of {@code center} with {@code damage} of
     * {@code element}, against each one's form, and shows each blow that lands ({@link #showLanded}). Returns
     * those caught and the damage each was dealt.
     */
    public static Map<Player, Float> hitAround(Mob boss, Vec3 center, List<? extends Player> players, double radius, double damage,
                                               ResourceLocation element) {
        return hitWhere(boss, players, player -> player.distanceToSqr(center) <= radius * radius, damage, element);
    }

    /** The same blow, on the survival players among {@code players} for whom {@code inside} holds (such as a ground zone). */
    public static Map<Player, Float> hitWhere(Mob boss, List<? extends Player> players, Predicate<Player> inside, double damage,
                                              ResourceLocation element) {
        ServerLevel level = (ServerLevel) boss.level();
        Optional<ResourceLocation> attack = Optional.of(element);
        Optional<ElementTypeDefinition> attackType = Definitions.get(level, ModDatapackRegistries.ELEMENT_TYPE, element);
        Map<Player, Float> caught = new LinkedHashMap<>();
        for (Player player : players) {
            if (!player.isAlive() || player.isSpectator() || player.isCreative() || player.level() != level || !inside.test(player)) {
                continue;
            }
            Optional<ResourceLocation> defense = FormService.defenseElement(player);
            double multiplier = ElementRules.multiplier(attack, attackType, defense,
                    defense.flatMap(id -> Definitions.get(level, ModDatapackRegistries.ELEMENT_TYPE, id)));
            float dealt = (float) (damage * multiplier);
            if (player.hurt(boss.damageSources().mobAttack(boss), dealt)) {
                showLanded(level, boss, player, element, multiplier);
            }
            caught.put(player, dealt);
        }
        return caught;
    }

    /**
     * One cue for a boss's blow that landed on {@code player}: the strong or weak matchup cue, which already draws an impact,
     * or else the plain impact of the {@code element}. Call it only when the player's {@code hurt} accepted the damage, so a
     * blocked, immune or repeated blow shows nothing.
     */
    static void showLanded(ServerLevel level, Mob boss, Player player, ResourceLocation element, double multiplier) {
        VfxEvents.blow(boss, MatchupCues.cue(level, Optional.of(element), multiplier).orElseGet(() -> impactCue(element)), player);
    }

    /** The impact cue the skills of {@code element} share, by name: {@code mitofus:shadow} has {@code mitofus:shadow_impact}. */
    public static ResourceLocation impactCue(ResourceLocation element) {
        return element.withSuffix("_impact");
    }
}
