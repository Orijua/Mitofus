package com.orijua.mitofus.feature.training;

import com.orijua.mitofus.core.config.TrainingBalance;
import com.orijua.mitofus.core.registry.Definitions;
import com.orijua.mitofus.core.registry.ModDatapackRegistries;
import com.orijua.mitofus.feature.form.ElementTypeDefinition;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.player.CriticalHitEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStartingEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import java.util.UUID;

/**
 * The measured rounds on training dummies: one per player and one player per dummy, in memory only. A round opens with the
 * first blow that deals damage, lasts the seconds of the data and tells its result to its player alone. It is dropped without a
 * result when the dummy goes or unloads, or when the player leaves, dies or changes dimension.
 */
public final class TrainingRounds {
    private record Active(TrainingDummy dummy, ServerPlayer player, TrainingRound round, Loadout loadout) {
    }

    /** Ticks between two refreshes of the live line when no blow lands; the seconds left tick with it. */
    private static final int LIVE_TICKS = 20;

    private static final Map<UUID, Active> ACTIVE = new HashMap<>();
    /** The last comparable result of each player on each profile, until they log out. */
    private static final Map<UUID, Map<String, TrainingRound.Result>> LAST = new HashMap<>();

    private TrainingRounds() {
    }

    public static void register(IEventBus gameBus) {
        Shots.register(gameBus);
        TrainingTargets.register(gameBus);
        gameBus.addListener(EventPriority.LOWEST, TrainingRounds::onCriticalHit);
        gameBus.addListener((PlayerEvent.PlayerLoggedOutEvent event) -> forget(event.getEntity().getUUID()));
        gameBus.addListener((ServerStartingEvent event) -> clear());
        gameBus.addListener((ServerStoppingEvent event) -> clear());
    }

    /** Last, so it sees what every other listener decided. */
    private static void onCriticalHit(CriticalHitEvent event) {
        if (event.getTarget() instanceof TrainingDummy dummy && !dummy.level().isClientSide) {
            dummy.meleeCritical(event.getEntity(), event.isCriticalHit());
        }
    }

    private static Optional<Active> on(TrainingDummy dummy) {
        return ACTIVE.values().stream().filter(active -> active.dummy() == dummy).findFirst();
    }

    /** Who is in a round on {@code dummy} now. */
    public static Optional<UUID> participant(TrainingDummy dummy) {
        return player(dummy).map(ServerPlayer::getUUID);
    }

    static Optional<ServerPlayer> player(TrainingDummy dummy) {
        return on(dummy).map(Active::player);
    }

    /** How many rounds are running on the server. */
    public static int active() {
        return ACTIVE.size();
    }

    /** {@code blow} dealt {@code damage}: counts it, opening a round if there is none and this blow may open one. */
    static void record(TrainingDummy dummy, TrainingDummy.Blow blow, double damage) {
        ServerPlayer player = blow.player;
        long now = dummy.level().getGameTime();
        Active active = ACTIVE.get(player.getUUID());
        if (active != null && active.dummy() != dummy) {
            return; // the player is measuring on another dummy
        }
        if (!fighting(player, dummy) || active != null && !fighting(active.player(), dummy)) {
            if (active != null) {
                dummy.ready();
            }
            return; // a shot that lands after its player died or left
        }
        if (active != null) {
            // Here and not only once a tick: a weapon may be swapped, used and swapped back between two ticks.
            if (!active.loadout().matches(player)) {
                active.round().notComparable();
            }
            if (active.round().over(now)) {
                finish(active);
                active = null;
            }
        }
        if (active == null) {
            if (blow.overTime) {
                return;
            }
            if (dummy.awaitsRetry(player.getUUID())) {
                TrainingDummy.tell(player, Component.translatable("message.mitofus.training.retry"));
                return;
            }
            TrainingBalance balance = TrainingBalance.current();
            if (ACTIVE.size() >= balance.maxActiveRounds()) {
                TrainingDummy.tell(player, Component.translatable("message.mitofus.training.busy"));
                return;
            }
            active = new Active(dummy, player, new TrainingRound(dummy.profile(), balance.roundSeconds(), now), Loadout.of(player));
            ACTIVE.put(player.getUUID(), active);
        }
        if (blow.overTime) {
            active.round().tick(damage);
            live(active, now);
            return;
        }
        Loadout loadout = active.loadout();
        if (!blow.shotFrom.isEmpty() && !loadout.holds(blow.shotFrom) || blow.launchedWith.filter(shot -> !shot.sameAs(loadout)).isPresent()) {
            active.round().notComparable();
        }
        active.round().hit(damage, blow.element, blow.critical);
        live(active, now);
    }

    /** The round so far, above the hotbar. */
    private static void live(Active active, long now) {
        TrainingRound.Result soFar = active.round().result();
        TrainingDummy.tell(active.player(), Component.translatable("message.mitofus.training.live", active.round().secondsLeft(now),
                number(active.round().dpsAt(now)), number(soFar.damage()), soFar.hits()));
    }

    /** Whether {@code player} is still there to train on {@code dummy}. */
    private static boolean fighting(ServerPlayer player, TrainingDummy dummy) {
        return !player.isRemoved() && player.isAlive() && player.level() == dummy.level();
    }

    /** Once a tick for each loaded dummy: ends or drops its round. */
    static void tick(TrainingDummy dummy) {
        Active active = on(dummy).orElse(null);
        if (active == null) {
            return;
        }
        ServerPlayer player = active.player();
        if (!fighting(player, dummy)) {
            dummy.ready();
            return;
        }
        if (!active.loadout().matches(player)) {
            active.round().notComparable();
        }
        long now = dummy.level().getGameTime();
        if (active.round().over(now)) {
            finish(active);
        } else if (active.round().age(now) % LIVE_TICKS == 0) {
            live(active, now);
        }
    }

    /** Drops the round on {@code dummy} with no result; nothing happens if there is none. */
    static void cancel(TrainingDummy dummy) {
        on(dummy).ifPresent(active -> ACTIVE.remove(active.player().getUUID()));
    }

    /** What {@code player} has measured so far in the round in progress, if any. */
    public static Optional<TrainingRound.Result> current(ServerPlayer player) {
        return Optional.ofNullable(ACTIVE.get(player.getUUID())).map(active -> active.round().result());
    }

    private static void finish(Active active) {
        ServerPlayer player = active.player();
        ACTIVE.remove(player.getUUID());
        active.dummy().finished(player.getUUID());
        TrainingRound.Result result = active.round().result();
        Map<String, TrainingRound.Result> last = LAST.computeIfAbsent(player.getUUID(), id -> new HashMap<>());
        report(player, result, Optional.ofNullable(last.get(result.profile().id())));
        if (result.comparable()) {
            last.put(result.profile().id(), result);
        }
    }

    /** The last comparable result of {@code player} on the profile {@code id}. */
    public static Optional<TrainingRound.Result> last(ServerPlayer player, String id) {
        return Optional.ofNullable(LAST.getOrDefault(player.getUUID(), Map.of()).get(id));
    }

    /** {@code player} left: their round and results go with them. */
    public static void forget(UUID player) {
        Active active = ACTIVE.get(player);
        if (active != null) {
            active.dummy().ready();
        }
        LAST.remove(player);
    }

    static void clear() {
        ACTIVE.clear();
        LAST.clear();
    }

    // ---- the result, in the player's own chat

    private static void report(ServerPlayer player, TrainingRound.Result result, Optional<TrainingRound.Result> previous) {
        player.sendSystemMessage(Component.translatable("message.mitofus.training.result", result.profile().name(), result.seconds())
                .withStyle(ChatFormatting.GOLD));
        TrainingDummy.tell(player, Component.translatable("message.mitofus.training.retry"));
        player.sendSystemMessage(Component.translatable("message.mitofus.training.totals", number(result.dps()), number(result.damage()),
                result.hits(), result.criticals(), number(result.strongest())));
        breakdown(player, result).ifPresent(player::sendSystemMessage);
        player.sendSystemMessage(comparison(result, previous).withStyle(ChatFormatting.GRAY));
    }

    static MutableComponent comparison(TrainingRound.Result result, Optional<TrainingRound.Result> previous) {
        if (!result.comparable()) {
            return Component.translatable("message.mitofus.training.not_comparable");
        }
        Optional<TrainingRound.Result> same = previous.filter(result::equivalentTo).filter(before -> before.damage() > 0);
        return same.map(before -> Component.translatable("message.mitofus.training.previous", number(before.dps()),
                        String.format(Locale.ROOT, "%+.0f%%", (result.damage() / before.damage() - 1) * 100)))
                .orElseGet(() -> Component.translatable("message.mitofus.training.first"));
    }

    /** Where the damage came from, when there is more than plain hits. */
    private static Optional<Component> breakdown(ServerPlayer player, TrainingRound.Result result) {
        if (result.byElement().isEmpty() && result.overTime() <= 0) {
            return Optional.empty();
        }
        MutableComponent line = Component.empty();
        new TreeMap<>(result.byElement()).forEach((element, damage) -> part(line, elementName(player, element), damage));
        if (result.plain() > 0) {
            part(line, Component.translatable("message.mitofus.training.plain"), result.plain());
        }
        if (result.overTime() > 0) {
            part(line, Component.translatable("message.mitofus.training.over_time"), result.overTime());
        }
        return Optional.of(line);
    }

    private static void part(MutableComponent line, Component name, double damage) {
        if (!line.getSiblings().isEmpty()) {
            line.append(" · ");
        }
        line.append(Component.translatable("message.mitofus.training.part", name, number(damage)));
    }

    private static Component elementName(ServerPlayer player, ResourceLocation element) {
        return Definitions.get(player.level(), ModDatapackRegistries.ELEMENT_TYPE, element).map(ElementTypeDefinition::name)
                .orElseGet(() -> Component.literal(element.toString()));
    }

    private static String number(double value) {
        return String.format(Locale.ROOT, "%.1f", value);
    }
}
