package com.orijua.mitofus.core.save;

import com.mojang.logging.LogUtils;
import com.orijua.mitofus.Mitofus;
import com.orijua.mitofus.core.registry.ModAttachments;
import com.orijua.mitofus.feature.progression.ClassService;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import org.slf4j.Logger;

import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

/**
 * The version of the mod's saved player data, and the steps that bring an older save up to date.
 *
 * <p>Every player carries the version their data was last saved with ({@link ModAttachments#SAVE_VERSION}). When they
 * join, the steps they are missing run in order, before any other system reads the data, and the player is stamped
 * with {@link #CURRENT}.
 *
 * <p>Two ways to change saved data:
 * <ul>
 *   <li><b>Compatible</b> (a new field with a default, a new attachment): read it with {@code optionalFieldOf} and
 *       nothing else is needed. No version bump.</li>
 *   <li><b>Incompatible</b> (a field renamed or removed, a value that changes meaning or scale, an id renamed): raise
 *       {@link #CURRENT}, add a {@link Step} to {@link #STEPS} and add the fixture {@code saves/v<N>.snbt} of the new
 *       shape to the unit tests. The codec must still <em>read</em> the old shape (the step runs after loading), so
 *       keep the old field as optional until the step has moved it.</li>
 * </ul>
 * The fixtures of older versions are never edited or deleted: {@code SavedDataCompatibilityTest} loads them all with
 * today's codecs, so a change that would lose players' data fails the build.
 *
 * <p>A step also runs on players that never had the old data (their version is the baseline too), so it must be
 * harmless on default values.
 */
public final class SaveMigrations {
    private static final Logger LOGGER = LogUtils.getLogger();

    /** The version of every save from before versions existed, and the default of the attachment. */
    public static final int BASELINE = 1;

    /** The version this build of the mod writes. */
    public static final int CURRENT = 7;

    /** Brings a player from version {@code to - 1} to {@code to}; {@code what} is a short description for the log. */
    public record Step(int to, String what, Consumer<ServerPlayer> migrate) {
    }

    /** The skills each retired branch gave, so they can be forgotten (their data files are gone). */
    private static final Map<ResourceLocation, List<ResourceLocation>> RETIRED_BRANCH_SKILLS = Map.of(
            Mitofus.id("spearman"), List.of(Mitofus.id("rending_slash")),
            Mitofus.id("squire"), List.of(Mitofus.id("war_cry")),
            Mitofus.id("necromancer"), List.of());

    /** One step per version after the baseline, in order. */
    private static final List<Step> STEPS = List.of(
            // Fatigue, the helmet tier and the rested bonus were removed; their attachments are no longer registered, so the
            // old data is simply not read and nothing has to move.
            new Step(2, "fatigue, helmet tiers and the rested bonus removed", player -> {
            }),
            // Death became vanilla and the residence went: the death counter, the kept items and the residence are no longer
            // registered, so the old data is simply not read and nothing has to move.
            new Step(3, "Mitofus death rules and the residence removed", player -> {
            }),
            // The phone and the account terminal went: the phone flag is no longer registered, so the old data is simply not read
            // and nothing has to move.
            new Step(4, "phone and account terminal removed", player -> {
            }),
            // The two characters went (one inventory, one Ender chest): the character vault is no longer registered, so the old
            // data is simply not read, and the helmet state lost its body fields, which are ignored when read.
            new Step(5, "character vault and sleeping body removed", player -> {
            }),
            // Four main branches: the spearman, squire and necromancer went. Their slots are freed to choose again at no cost and the
            // skills only they taught are forgotten; the ids are still read, so nothing else has to move.
            new Step(6, "spearman, squire and necromancer branches retired", player ->
                    ClassService.retireUnknownBranches(player, RETIRED_BRANCH_SKILLS)),
            // Quests lost their deadlines, level loss and failing for good: the quest state no longer reads "deadlines",
            // "warned" and "failed", so a quest failed for good can be taken again at once, and the contest no longer reads
            // "lost_day", so a rematch can start at once. Nothing has to move.
            new Step(7, "quest deadlines and failing for good removed", player -> {
            }));


    static {
        validate(STEPS, CURRENT);
    }

    private SaveMigrations() {
    }

    public static void register(IEventBus gameBus) {
        // Highest priority: the other systems' login handlers must see the data already migrated.
        gameBus.addListener(EventPriority.HIGHEST, SaveMigrations::onLoggedIn);
    }

    private static void onLoggedIn(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            PreservedAttachments.recover(player);
            upgrade(player);
        }
    }

    /** Runs the steps the player is missing and stamps them with the current version; returns how many ran. */
    public static int upgrade(ServerPlayer player) {
        return upgrade(player, STEPS, CURRENT);
    }

    /** As {@link #upgrade(ServerPlayer)}, with the steps and version given (for the tests). */
    public static int upgrade(ServerPlayer player, List<Step> steps, int current) {
        if (PreservedAttachments.unresolved(player, "save_version")) {
            // The stamp was unreadable: it is not version 1, so no step runs and nothing is stamped over the original.
            LOGGER.warn("The save version of {} could not be read; no migration runs", player.getGameProfile().getName());
            return 0;
        }
        int saved = player.getData(ModAttachments.SAVE_VERSION.get());
        if (saved > current) {
            // Saved by a newer version of the mod: nothing here knows how to read it back, so it is left as it is.
            LOGGER.warn("The data of {} was saved by a newer version of the mod (save version {}, this one writes {})",
                    player.getGameProfile().getName(), saved, current);
            return 0;
        }
        List<Step> pending = pending(saved, steps);
        for (Step step : pending) {
            LOGGER.info("Updating the data of {} to save version {}: {}", player.getGameProfile().getName(), step.to(), step.what());
            step.migrate().accept(player);
            // Stamped after each step, so a step that throws is retried next time and the earlier ones are not repeated.
            player.setData(ModAttachments.SAVE_VERSION.get(), step.to());
        }
        if (saved < current && pending.isEmpty()) {
            player.setData(ModAttachments.SAVE_VERSION.get(), current);
        }
        return pending.size();
    }

    /** The steps a save of version {@code saved} still needs, in order. */
    public static List<Step> pending(int saved, List<Step> steps) {
        return steps.stream().filter(step -> step.to() > saved).toList();
    }

    /** Fails if the steps are not exactly one per version from the baseline to {@code current}, in order. */
    public static void validate(List<Step> steps, int current) {
        if (current < BASELINE) {
            throw new IllegalStateException("The current save version " + current + " is below the baseline " + BASELINE);
        }
        if (steps.size() != current - BASELINE) {
            throw new IllegalStateException("Save version " + current + " needs " + (current - BASELINE) + " steps, there are " + steps.size());
        }
        for (int i = 0; i < steps.size(); i++) {
            if (steps.get(i).to() != BASELINE + 1 + i) {
                throw new IllegalStateException("Step " + i + " should lead to save version " + (BASELINE + 1 + i) + ", not " + steps.get(i).to());
            }
        }
    }
}
