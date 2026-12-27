package com.orijua.mitofus.feature.sancho;

import com.orijua.mitofus.core.config.LegendTitleBalance;
import com.orijua.mitofus.core.registry.ModAttachments;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.MobEffectEvent;

/**
 * What the title "One Who Became a Legend" does. Here: a harmful effect has a chance not to take hold, and a killing blow
 * leaves the player at 1 health instead, once every some minutes. Both numbers are data ({@link LegendTitleBalance}).
 */
public final class LegendTitle {
    private static final int TICKS_PER_SECOND = 20;
    private static final String READY_AT = "mitofus.legend_ready_at";

    private LegendTitle() {
    }

    public static void register(IEventBus gameBus) {
        gameBus.addListener(EventPriority.HIGH, LegendTitle::onDeath);
        gameBus.addListener(LegendTitle::onEffect);
    }

    /** For tests: the player's next save from death is available now, as if the cooldown had run out. */
    public static void readyNow(Player player) {
        player.getPersistentData().putLong(READY_AT, player.level().getGameTime());
    }

    public static boolean has(Player player) {
        return player.getData(ModAttachments.PLAYER_IDENTITY).hasTitle(SanchoStory.BECAME_LEGEND);
    }

    private static void onDeath(LivingDeathEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || !has(player) || event.getSource().is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
            return;
        }
        long now = player.level().getGameTime();
        if (now < player.getPersistentData().getLong(READY_AT)) {
            return;
        }
        event.setCanceled(true);
        player.setHealth(1.0f);
        player.getPersistentData().putLong(READY_AT, now + (long) LegendTitleBalance.current().saveCooldownSeconds() * TICKS_PER_SECOND);
        player.displayClientMessage(Component.translatable("message.mitofus.legend_saved"), true);
        player.level().playSound(null, player.blockPosition(), SoundEvents.TOTEM_USE, SoundSource.PLAYERS, 0.8f, 1.2f);
    }

    private static void onEffect(MobEffectEvent.Applicable event) {
        if (event.getEntity() instanceof Player player && !player.level().isClientSide && has(player)
                && event.getEffectInstance().getEffect().value().getCategory() == MobEffectCategory.HARMFUL
                && player.getRandom().nextDouble() < LegendTitleBalance.current().resistChance()) {
            event.setResult(MobEffectEvent.Applicable.Result.DO_NOT_APPLY);
        }
    }
}
