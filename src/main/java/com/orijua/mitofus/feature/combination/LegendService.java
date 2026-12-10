package com.orijua.mitofus.feature.combination;

import com.orijua.mitofus.core.registry.Definitions;
import com.orijua.mitofus.core.registry.ModAttachments;
import com.orijua.mitofus.core.registry.ModDatapackRegistries;
import com.orijua.mitofus.feature.notification.NotificationEvents;
import com.orijua.mitofus.feature.notification.SystemNotification;
import com.orijua.mitofus.feature.progression.ProgressionService;
import com.orijua.mitofus.feature.skill.PlayerSkills;
import com.orijua.mitofus.feature.skill.SkillService;
import com.orijua.mitofus.feature.talent.GrantSkillTalentEffect;
import com.orijua.mitofus.feature.talent.TalentEffect;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * The talents and legendary status of the final classes. Earned ones are kept for ever ({@link PlayerLegends}); they count only
 * while the player holds that combination's three branches, in any slot order, and sleep otherwise. The skills they teach
 * follow the same rule: forgotten with their cooldown paused while asleep, learned again when the trio comes back.
 */
public final class LegendService {
    private LegendService() {
    }

    public static PlayerLegends get(Player player) {
        return player.getData(ModAttachments.PLAYER_LEGENDS);
    }

    /** The written final class the player holds now (a full trio with a combination file), if any. Works on both sides. */
    public static Optional<Definitions.Entry<CombinationDefinition>> held(Player player) {
        List<ResourceLocation> key = CombinationRules.key(player.getData(ModAttachments.PLAYER_CLASSES).classIds());
        if (key.size() != CombinationRules.MAX_BRANCHES) {
            return Optional.empty();
        }
        return Definitions.all(player.level(), ModDatapackRegistries.COMBINATION).stream()
                .sorted(java.util.Comparator.comparing(entry -> entry.id().toString()))
                .filter(entry -> CombinationRules.key(entry.value().branches()).equals(key))
                .findFirst();
    }

    /** The combination talents that work now: the earned ones of the final class held. Works on both sides. */
    public static List<CombinationTalent> active(Player player) {
        Optional<Definitions.Entry<CombinationDefinition>> held = held(player);
        if (held.isEmpty()) {
            return List.of();
        }
        PlayerLegends legends = get(player);
        List<CombinationTalent> result = new ArrayList<>();
        for (CombinationTalent talent : held.get().value().talents()) {
            if (legends.owns(held.get().id(), talent.id())) {
                result.add(talent);
            }
        }
        return result;
    }

    /** Every effect of {@link #active}, for the talent effects. */
    public static List<TalentEffect> activeEffects(Player player) {
        List<TalentEffect> effects = new ArrayList<>();
        active(player).forEach(talent -> effects.addAll(talent.effects()));
        return effects;
    }

    /** The legendary name of the final class held, when the player is legendary in it. Works on both sides. */
    public static Optional<Component> legendaryName(Player player) {
        return held(player).filter(entry -> get(player).isLegendary(entry.id()))
                .flatMap(entry -> entry.value().legendary().map(CombinationDefinition.Legendary::name));
    }

    /**
     * Gives {@code talent} of {@code combination}. @return false (nothing changed) if either does not exist or it was already
     * owned. The player is told, and it starts working at once if they hold the trio.
     */
    public static boolean grantTalent(ServerPlayer player, ResourceLocation combination, String talent) {
        Optional<CombinationTalent> found = Definitions.get(player.level(), ModDatapackRegistries.COMBINATION, combination)
                .flatMap(definition -> definition.talent(talent));
        PlayerLegends legends = get(player);
        if (found.isEmpty() || legends.owns(combination, talent)) {
            return false;
        }
        player.setData(ModAttachments.PLAYER_LEGENDS, legends.withTalent(combination, talent));
        refresh(player);
        NotificationEvents.send(player, SystemNotification.Kind.SKILL, List.of(found.get().name(), found.get().description()));
        return true;
    }

    /**
     * Makes the player legendary in {@code combination}: the status and the talent its legendary gives. Only while they hold its
     * three branches. @return false (nothing changed, the player is told why) if they don't, it has no legendary or they already are.
     */
    public static boolean makeLegendary(ServerPlayer player, ResourceLocation combination) {
        Optional<CombinationDefinition> definition = Definitions.get(player.level(), ModDatapackRegistries.COMBINATION, combination);
        if (definition.isEmpty() || definition.get().legendary().isEmpty()) {
            return false;
        }
        if (get(player).isLegendary(combination)) {
            player.displayClientMessage(Component.translatable("message.mitofus.legend_already"), true);
            return false;
        }
        if (!held(player).map(entry -> entry.id().equals(combination)).orElse(false)) {
            player.displayClientMessage(Component.translatable("message.mitofus.legend_needs_trio", definition.get().name()), true);
            return false;
        }
        CombinationDefinition.Legendary legendary = definition.get().legendary().get();
        player.setData(ModAttachments.PLAYER_LEGENDS, get(player).withLegendary(combination).withTalent(combination, legendary.talent()));
        refresh(player);
        List<Component> lines = new ArrayList<>(List.of(legendary.name()));
        player.getData(ModAttachments.PLAYER_CLASSES).classIds().forEach(branch -> lines.add(CombinationText.branchName(player.level(), branch)));
        NotificationEvents.send(player, SystemNotification.Kind.FINAL_CLASS, lines);
        com.orijua.mitofus.feature.vfx.VfxEvents.finalClassToOthers(player);
        player.sendSystemMessage(Component.translatable("message.mitofus.legend_reached", legendary.name()));
        player.level().playSound(null, player.blockPosition(), SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, SoundSource.PLAYERS, 1.0f, 1.0f);
        return true;
    }

    /**
     * Gives every talent of {@code combination} and, if it has one, its legendary status, whatever the player holds (a test
     * command). @return false if the combination does not exist or has no talents.
     */
    public static boolean giveAll(ServerPlayer player, ResourceLocation combination) {
        Optional<CombinationDefinition> definition = Definitions.get(player.level(), ModDatapackRegistries.COMBINATION, combination);
        if (definition.isEmpty() || definition.get().talents().isEmpty()) {
            return false;
        }
        PlayerLegends legends = get(player);
        for (CombinationTalent talent : definition.get().talents()) {
            legends = legends.withTalent(combination, talent.id());
        }
        if (definition.get().legendary().isPresent()) {
            legends = legends.withLegendary(combination);
        }
        player.setData(ModAttachments.PLAYER_LEGENDS, legends);
        refresh(player);
        return true;
    }

    /** Forgets every earned talent and legendary status (a test command). */
    public static void reset(ServerPlayer player) {
        player.setData(ModAttachments.PLAYER_LEGENDS, PlayerLegends.EMPTY);
        refresh(player);
    }

    /** After anything that changes the earned talents or the held branches: skills and stats follow the talents that work now. */
    public static void refresh(ServerPlayer player) {
        sync(player);
        ProgressionService.refreshEffects(player);
    }

    /**
     * The skills the combination talents teach: those of the active talents are learned, every other one the player knows is
     * forgotten with its cooldown paused (as a form's skills are).
     */
    public static void sync(ServerPlayer player) {
        Set<ResourceLocation> every = new HashSet<>();
        Definitions.all(player.level(), ModDatapackRegistries.COMBINATION).forEach(entry ->
                entry.value().talents().forEach(talent -> every.addAll(skills(talent))));
        Set<ResourceLocation> wanted = new HashSet<>();
        active(player).forEach(talent -> wanted.addAll(skills(talent)));
        for (ResourceLocation skill : every) {
            PlayerSkills skills = SkillService.get(player);
            if (skills.knows(skill) && !wanted.contains(skill)) {
                player.setData(ModAttachments.PLAYER_SKILLS, skills.pauseCooldown(skill, player.level().getGameTime()));
                SkillService.forget(player, skill);
            }
        }
        wanted.forEach(skill -> SkillService.learn(player, skill));
    }

    private static List<ResourceLocation> skills(CombinationTalent talent) {
        List<ResourceLocation> result = new ArrayList<>();
        talent.effects().forEach(effect -> {
            if (effect instanceof GrantSkillTalentEffect grant) {
                result.add(grant.skill());
            }
        });
        return result;
    }
}
