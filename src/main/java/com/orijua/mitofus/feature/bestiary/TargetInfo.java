package com.orijua.mitofus.feature.bestiary;

import com.orijua.mitofus.core.config.BestiaryBalance;
import com.orijua.mitofus.core.registry.ModAttachments;
import com.orijua.mitofus.feature.mob.MobLevel;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;

import java.util.Optional;

/**
 * What the display over a targeted creature shows to one viewer.
 *
 * @param health       the share of its health left, 0 to 1; the numbers are never shown
 * @param element      its element, when the viewer can identify it
 * @param unidentified it has an element the viewer cannot identify yet
 */
public record TargetInfo(float health, Threat threat, boolean elite, Optional<ResourceLocation> element, boolean unidentified) {
    /** What {@code viewer} sees of {@code target}; empty when it has no display of its own (animals, bosses, characters). */
    public static Optional<TargetInfo> of(Player viewer, Entity target) {
        if (!(target instanceof Mob mob) || !mob.isAlive() || mob.isInvisibleTo(viewer) || !Bestiary.isCreature(mob)) {
            return Optional.empty();
        }
        MobLevel level = mob.getData(ModAttachments.MOB_LEVEL);
        if (!level.isLeveled()) {
            return Optional.empty();
        }
        Optional<ResourceLocation> known = level.element().filter(element -> Bestiary.identifies(viewer, mob, element));
        return Optional.of(new TargetInfo(Math.clamp(mob.getHealth() / mob.getMaxHealth(), 0f, 1f),
                Threat.of(level.level(), Threat.highestClassLevel(viewer.getData(ModAttachments.PLAYER_CLASSES)), BestiaryBalance.current()),
                level.elite(), known, level.element().isPresent() && known.isEmpty()));
    }
}
