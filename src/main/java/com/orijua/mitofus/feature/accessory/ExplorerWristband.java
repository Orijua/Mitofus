package com.orijua.mitofus.feature.accessory;

import com.orijua.mitofus.core.config.ExplorerWristbandBalance;
import com.orijua.mitofus.core.registry.ModItems;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import top.theillusivec4.curios.api.CuriosApi;

/**
 * The explorer's wristband: worn in the Curios bracelet slot, it helps the wearer escape when surrounded. When
 * an enemy hurts them with enough hostile mobs near, they get a short burst of Speed. Damage is never changed. Server side and
 * light: the mobs around are counted only when an enemy hurts a wearer who is not cooling down.
 */
public final class ExplorerWristband {
    /** Game tick from which the wearer can get the next burst, in their persistent data. */
    private static final String READY_AT_TAG = "mitofus_wristband_ready_at";

    private ExplorerWristband() {
    }

    public static void register(IEventBus gameBus) {
        gameBus.addListener(ExplorerWristband::onDamaged);
    }

    /** Whether the player wears the wristband in a Curios slot (in the inventory or hotbar it does nothing). */
    public static boolean wears(Player player) {
        return CuriosApi.getCuriosInventory(player)
                .map(inventory -> inventory.isEquipped(ModItems.EXPLORER_WRISTBAND.get()))
                .orElse(false);
    }

    /** The attacker is the mob behind the damage, so a hostile archer's arrow counts too. */
    private static void onDamaged(LivingDamageEvent.Post event) {
        if (event.getEntity() instanceof ServerPlayer player && event.getNewDamage() > 0 && !player.isDeadOrDying()
                && event.getSource().getEntity() instanceof Mob attacker && hostile(attacker) && wears(player)) {
            onHurtByEnemy(player);
        }
    }

    private static void onHurtByEnemy(ServerPlayer player) {
        ExplorerWristbandBalance balance = ExplorerWristbandBalance.current();
        long now = player.level().getGameTime();
        if (now < player.getPersistentData().getLong(READY_AT_TAG) || !surrounded(player, balance)) {
            return;
        }
        player.getPersistentData().putLong(READY_AT_TAG, now + balance.cooldownTicks());
        player.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, balance.speedTicks(), balance.speedAmplifier(), false, true, true));
    }

    /** Enough living hostile mobs within the radius of the player; the attacker counts if it is that near. */
    private static boolean surrounded(ServerPlayer player, ExplorerWristbandBalance balance) {
        double radius = balance.hostileRadius();
        return player.level().getEntitiesOfClass(Mob.class, player.getBoundingBox().inflate(radius),
                mob -> mob.isAlive() && hostile(mob) && mob.distanceTo(player) <= radius).size() >= balance.minHostiles();
    }

    /** A monster, or any mob that is after a player right now (a pack animal on the attack). */
    private static boolean hostile(Mob mob) {
        return mob instanceof Enemy || mob.getTarget() instanceof Player;
    }
}
