package com.orijua.mitofus.feature.effect;

import com.orijua.mitofus.Mitofus;
import com.orijua.mitofus.feature.form.MatchupCues;
import com.orijua.mitofus.feature.mob.MobElements;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;

import java.util.Optional;

/**
 * The element a spell's projectile carries from its cast to its hit. It is kept on the projectile, so what the caster holds
 * later changes nothing. Its damage is multiplied once by the matchup against the target, as {@link AreaDamageEffect} does.
 */
public final class ProjectileElement {
    private static final String TAG = Mitofus.MODID + ".element=";

    private ProjectileElement() {
    }

    public static void register(IEventBus gameBus) {
        gameBus.addListener(ProjectileElement::onIncomingDamage);
        gameBus.addListener(ProjectileElement::onDamaged);
    }

    public static void set(Entity projectile, ResourceLocation element) {
        projectile.addTag(TAG + element);
    }

    /** The element {@code projectile} carries; empty for any other projectile or none. */
    public static Optional<ResourceLocation> of(Entity projectile) {
        return projectile == null ? Optional.empty() : projectile.getTags().stream().filter(tag -> tag.startsWith(TAG)).findFirst()
                .map(tag -> ResourceLocation.tryParse(tag.substring(TAG.length())));
    }

    private static void onIncomingDamage(LivingIncomingDamageEvent event) {
        Optional<ResourceLocation> element = of(event.getSource().getDirectEntity());
        if (element.isPresent() && event.getEntity().level() instanceof ServerLevel level) {
            event.setAmount((float) (event.getAmount() * MobElements.matchup(level, element, event.getEntity())));
        }
    }

    private static void onDamaged(LivingDamageEvent.Post event) {
        DamageSource source = event.getSource();
        Optional<ResourceLocation> element = of(source.getDirectEntity());
        if (element.isPresent() && source.getEntity() != null && event.getNewDamage() > 0
                && event.getEntity().level() instanceof ServerLevel level) {
            MatchupCues.hit(level, source.getEntity(), event.getEntity(), element, MobElements.matchup(level, element, event.getEntity()));
        }
    }
}
