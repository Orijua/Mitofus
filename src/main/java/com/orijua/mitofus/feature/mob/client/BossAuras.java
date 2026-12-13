package com.orijua.mitofus.feature.mob.client;

import com.orijua.mitofus.core.registry.Definitions;
import com.orijua.mitofus.core.registry.ModAttachments;
import com.orijua.mitofus.core.registry.ModDatapackRegistries;
import com.orijua.mitofus.feature.form.ElementTypeDefinition;
import com.orijua.mitofus.feature.mob.BossLook;
import com.orijua.mitofus.feature.vfx.VfxCue;
import com.orijua.mitofus.feature.vfx.VfxRules;
import com.orijua.mitofus.feature.vfx.client.VfxCues;
import com.orijua.mitofus.feature.vfx.client.VfxPlayer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.ClientTickEvent;

import java.util.List;
import java.util.Optional;

/**
 * Draws the elemental aura of every visible boss (and elite, #403) with an element, from the {@link BossLook} the server syncs: the cue its
 * element names for the boss's phase ({@code boss_aura} in the element type JSON). Only the cue's particles, scaled to the
 * boss's size; the body layer is for the player model only. It follows the intensity and the others' effects settings.
 */
public final class BossAuras {
    /** How far apart the points of the aura's rings are drawn around a body of a player's size. */
    private static final float REACH = 0.6f;
    private static final float PLAYER_HEIGHT = 1.8f;
    private static final float MAX_SCALE = 4f;

    private BossAuras() {
    }

    /** The aura cue a boss, or an elite with an element (#403, as a boss in phase 1), shows now, if any. */
    public static Optional<VfxCue> cue(Entity boss) {
        BossLook look = boss.getExistingData(ModAttachments.BOSS_LOOK).or(() -> eliteLook(boss)).orElse(BossLook.NONE);
        if (look.element().isEmpty() || look.phase() <= 0) {
            return Optional.empty();
        }
        return Definitions.get(boss.level(), ModDatapackRegistries.ELEMENT_TYPE, look.element().get())
                .map(ElementTypeDefinition::vfx)
                .flatMap(vfx -> vfx.bossAuraCue(look.phase()))
                .flatMap(VfxCues.INSTANCE::get);
    }

    /** An elite's look: its element at phase 1; nothing for a plain mob or one with no element. */
    private static Optional<BossLook> eliteLook(Entity entity) {
        return entity.getExistingData(ModAttachments.MOB_LEVEL)
                .filter(level -> level.elite() && level.element().isPresent())
                .map(level -> new BossLook(level.element(), 1));
    }

    public static void tick(ClientTickEvent.Post event) {
        Minecraft minecraft = Minecraft.getInstance();
        ClientLevel level = minecraft.level;
        if (level == null || minecraft.isPaused()) {
            return;
        }
        long time = level.getGameTime();
        Vec3 camera = minecraft.gameRenderer.getMainCamera().getPosition();
        for (Entity entity : level.entitiesForRendering()) {
            if (!(entity instanceof LivingEntity living) || entity instanceof Player || !living.isAlive() || living.isInvisible()
                    || !(entity.hasData(ModAttachments.BOSS_LOOK) || entity.hasData(ModAttachments.MOB_LEVEL))
                    || entity.distanceToSqr(camera) > VfxRules.AURA_RANGE * VfxRules.AURA_RANGE) {
                continue;
            }
            cue(entity).ifPresent(cue -> play(entity, cue, time));
        }
    }

    private static void play(Entity boss, VfxCue cue, long time) {
        float scale = Math.clamp(boss.getBbHeight() / PLAYER_HEIGHT, 1f, MAX_SCALE);
        int interval = cue.aura().map(VfxCue.Aura::interval).orElse(6);
        if (VfxRules.auraDue(time, boss.getId(), interval)) {
            VfxPlayer.playAround(boss, scaled(cue.layers(), scale), REACH * scale);
        }
        cue.aura().filter(aura -> aura.pulse().isPresent() && VfxRules.auraDue(time, boss.getId(), aura.pulseEvery()))
                .flatMap(aura -> VfxCues.INSTANCE.get(aura.pulse().get()))
                .ifPresent(pulse -> VfxPlayer.playAround(boss, scaled(pulse.layers(), scale), REACH * scale));
    }

    private static List<VfxCue.Layer> scaled(List<VfxCue.Layer> layers, float scale) {
        return layers.stream().map(layer -> layer.scaled(scale)).toList();
    }
}
