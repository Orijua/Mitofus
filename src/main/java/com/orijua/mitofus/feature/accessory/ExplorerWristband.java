package com.orijua.mitofus.feature.accessory;

import com.orijua.mitofus.core.config.ExplorerWristbandBalance;
import com.orijua.mitofus.core.registry.ModItems;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import top.theillusivec4.curios.api.CuriosApi;

import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

/**
 * The explorer's wristband (Mitofus-docs#559): worn in the Curios bracelet slot, the first hit on an enemy just drawn away from
 * its group gives the wearer a short burst of Speed. Damage is never changed. Server side and light: twice a second each wearer
 * notes which hostile mobs around them stand in a group, and a wearer's hit checks only its victim. The notes live in memory
 * only (a weak map), so nothing is saved with the world; the cooldown is in the wearer's persistent data.
 */
public final class ExplorerWristband {
    /** How often (ticks) a wearer looks at the hostile mobs around them. */
    static final int SAMPLE_INTERVAL_TICKS = 10;
    /** How far (blocks) around a wearer the hostile mobs are watched; well beyond melee and short bow range. */
    static final double WATCH_RADIUS = 32.0;
    /** Game tick from which the wearer can get the next burst, in their persistent data. */
    private static final String READY_AT_TAG = "mitofus_wristband_ready_at";

    /** What is known about one hostile mob: when it was last seen with an ally near it, and whether it gave a burst since then. */
    private static final class Track {
        long lastGrouped = SeparationRules.NEVER;
        boolean spent;
    }

    private static final Map<LivingEntity, Track> TRACKS = new WeakHashMap<>();

    private ExplorerWristband() {
    }

    public static void register(IEventBus gameBus) {
        gameBus.addListener(ExplorerWristband::onPlayerTick);
        gameBus.addListener(ExplorerWristband::onDamaged);
    }

    /** Whether the player wears the wristband in a Curios slot (in the inventory or hotbar it does nothing). */
    public static boolean wears(Player player) {
        return CuriosApi.getCuriosInventory(player)
                .map(inventory -> inventory.isEquipped(ModItems.EXPLORER_WRISTBAND.get()))
                .orElse(false);
    }

    private static void onPlayerTick(PlayerTickEvent.Post event) {
        if (event.getEntity() instanceof ServerPlayer player && player.tickCount % SAMPLE_INTERVAL_TICKS == 0 && wears(player)) {
            observeAround(player);
        }
    }

    /** Notes which hostile mobs within {@link #WATCH_RADIUS} of the player stand in a group now. */
    public static void observeAround(Player player) {
        ExplorerWristbandBalance balance = ExplorerWristbandBalance.current();
        long now = player.level().getGameTime();
        List<Mob> near = player.level().getEntitiesOfClass(Mob.class, player.getBoundingBox().inflate(WATCH_RADIUS),
                mob -> mob.isAlive() && hostile(mob));
        for (Mob mob : near) {
            if (hasAlly(mob, balance)) {
                grouped(mob, now);
            }
        }
    }

    private static void onDamaged(LivingDamageEvent.Post event) {
        if (event.getSource().getEntity() instanceof ServerPlayer player && event.getNewDamage() > 0) {
            onHit(player, event.getEntity());
        }
    }

    /** A wearer's damaging hit on {@code victim}: gives the burst if it is the first hit since the victim left its group. */
    static void onHit(ServerPlayer player, LivingEntity victim) {
        if (victim.isDeadOrDying() || !(victim instanceof Mob mob) || !hostile(mob) || !wears(player)) {
            return; // a kill gives nothing
        }
        ExplorerWristbandBalance balance = ExplorerWristbandBalance.current();
        long now = player.level().getGameTime();
        if (hasAlly(mob, balance)) {
            grouped(mob, now);
            return;
        }
        Track track = TRACKS.get(mob);
        if (track == null || !SeparationRules.separated(now, track.lastGrouped, track.spent, balance.separationWindowTicks())
                || SeparationRules.coolingDown(now, player.getPersistentData().getLong(READY_AT_TAG))) {
            return;
        }
        track.spent = true;
        player.getPersistentData().putLong(READY_AT_TAG, now + balance.cooldownTicks());
        player.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, balance.speedTicks(), balance.speedAmplifier(), false, true, true));
    }

    /** The mob stands in a group now: a later separation can count again, even after it gave a burst. */
    private static void grouped(Mob mob, long now) {
        Track track = TRACKS.computeIfAbsent(mob, key -> new Track());
        track.lastGrouped = now;
        track.spent = false;
    }

    /** Another living hostile mob within the ally radius. */
    private static boolean hasAlly(Mob mob, ExplorerWristbandBalance balance) {
        return !mob.level().getEntitiesOfClass(Mob.class, mob.getBoundingBox().inflate(balance.allyRadius()),
                other -> other != mob && other.isAlive() && hostile(other) && other.distanceTo(mob) <= balance.allyRadius()).isEmpty();
    }

    /** A monster, or any mob that is after a player right now (a pack animal on the attack). */
    static boolean hostile(Mob mob) {
        return mob instanceof Enemy || mob.getTarget() instanceof Player;
    }

    /** For game tests: forgets every note and the wearer's cooldown. */
    public static void reset(Player player) {
        TRACKS.clear();
        player.getPersistentData().remove(READY_AT_TAG);
    }
}
