package com.orijua.mitofus.feature.effect;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.orijua.mitofus.Mitofus;
import com.orijua.mitofus.feature.form.FormService;
import com.orijua.mitofus.feature.vfx.Vfx;
import com.orijua.mitofus.feature.vfx.VfxEvents;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStartingEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Stone Skin (#305 pilot): for {@code duration_ticks}, the first direct enemy melee or projectile hit on the caster deals
 * {@code reduction} less damage, then the protection is spent. Only a form that lists the casting skill can arm it.
 * A fully blocked hit, periodic damage and environmental damage leave it armed. It runs after shields and armour, so it
 * never bypasses them, and does not stack with itself. Cues: {@code vfx.cast} on activation (default
 * {@code mitofus:stone_skin}), {@code vfx.hit} when a hit spends it (default {@code mitofus:stone_skin_break}) and
 * {@code expire} when it runs out unused (default {@code mitofus:stone_skin_fade}).
 */
public record StoneSkinEffect(int durationTicks, float reduction, Optional<Vfx> vfx, Optional<ResourceLocation> expire) implements Effect {
    static final ResourceLocation DEFAULT_CAST = Mitofus.id("stone_skin");
    static final ResourceLocation DEFAULT_HIT = Mitofus.id("stone_skin_break");
    static final ResourceLocation DEFAULT_EXPIRE = Mitofus.id("stone_skin_fade");

    /** An armed window: when it ends, how much it takes off, and the cues for being spent or running out. */
    record Window(long expiresAt, float reduction, ResourceLocation hitCue, ResourceLocation expireCue) {
    }

    /** Armed windows by player. Never saved: a window ends on logout, death, a form change or a server restart. */
    private static final Map<UUID, Window> ARMED = new ConcurrentHashMap<>();

    public static final MapCodec<StoneSkinEffect> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
            Codec.intRange(1, 72000).fieldOf("duration_ticks").forGetter(StoneSkinEffect::durationTicks),
            Codec.floatRange(0, 1).fieldOf("reduction").forGetter(StoneSkinEffect::reduction),
            Vfx.CODEC.optionalFieldOf("vfx").forGetter(StoneSkinEffect::vfx),
            ResourceLocation.CODEC.optionalFieldOf("expire").forGetter(StoneSkinEffect::expire)
    ).apply(instance, StoneSkinEffect::new));

    public static void register(IEventBus bus) {
        bus.addListener(EventPriority.LOWEST, StoneSkinEffect::onDamage);
        bus.addListener(StoneSkinEffect::onTick);
        bus.addListener((PlayerEvent.PlayerLoggedOutEvent event) -> clear(event.getEntity()));
        bus.addListener((LivingDeathEvent event) -> ARMED.remove(event.getEntity().getUUID()));
        bus.addListener((ServerStartingEvent event) -> ARMED.clear());
        bus.addListener((ServerStoppingEvent event) -> ARMED.clear());
    }

    @Override
    public EffectType type() {
        return EffectType.STONE_SKIN;
    }

    @Override
    public boolean apply(EffectContext context) {
        if (!(context.caster() instanceof ServerPlayer player) || FormService.equipped(player)
                .filter(form -> form.form().activeSkills().contains(context.source().id())).isEmpty()) {
            return false;
        }
        ResourceLocation hitCue = vfx.flatMap(Vfx::hit).orElse(DEFAULT_HIT);
        ARMED.put(player.getUUID(), new Window(player.level().getGameTime() + durationTicks, reduction,
                hitCue, expire.orElse(DEFAULT_EXPIRE)));
        VfxEvents.cast(player, vfx, DEFAULT_CAST, player.position(), player.getLookAngle(), SelfBuffEffect.BUFF_RING_RADIUS, 0,
                Optional.empty(), context.skillLevel());
        return true;
    }

    /** Whether {@code player} has an armed window right now. */
    public static boolean armed(ServerPlayer player) {
        Window window = ARMED.get(player.getUUID());
        return window != null && player.level().getGameTime() < window.expiresAt();
    }

    /** Ends {@code player}'s window, if any, with no cue (the form changed or the player left). */
    public static void clear(net.minecraft.world.entity.player.Player player) {
        ARMED.remove(player.getUUID());
    }

    private static void onDamage(LivingDamageEvent.Pre event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || !armed(player) || event.getNewDamage() <= 0
                || !directEnemyImpact(event.getSource(), player)) {
            return;
        }
        Window window = ARMED.remove(player.getUUID());
        // Shields, armour and resistance have already reduced this amount; absorption still runs after this hook.
        float before = event.getNewDamage();
        event.setNewDamage(before * (1 - window.reduction()));
        com.orijua.mitofus.feature.form.FormContributions.prevented(player, before - event.getNewDamage());
        cue(player, window.hitCue());
    }

    static boolean directEnemyImpact(DamageSource source, ServerPlayer player) {
        if (!(source.getEntity() instanceof LivingEntity attacker) || !EffectTargets.canAffect(attacker, player)) {
            return false;
        }
        if (source.getDirectEntity() instanceof Projectile && source.is(DamageTypeTags.IS_PROJECTILE)) {
            return true;
        }
        return source.getDirectEntity() == attacker && (source.is(DamageTypes.PLAYER_ATTACK)
                || source.is(DamageTypes.MOB_ATTACK) || source.is(DamageTypes.MOB_ATTACK_NO_AGGRO)
                || source.is(DamageTypes.STING));
    }

    private static void onTick(PlayerTickEvent.Post event) {
        if (event.getEntity() instanceof ServerPlayer player && ARMED.containsKey(player.getUUID()) && !armed(player)) {
            Window window = ARMED.remove(player.getUUID());
            if (window != null) {
                cue(player, window.expireCue());
            }
        }
    }

    private static void cue(ServerPlayer player, ResourceLocation cue) {
        VfxEvents.cast(player, Optional.of(Vfx.ofCast(cue)), cue, player.getBoundingBox().getCenter(), player.getLookAngle(), 0, 0,
                Optional.empty(), 0);
    }
}
