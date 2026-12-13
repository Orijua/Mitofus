package com.orijua.mitofus.feature.mob;

import com.orijua.mitofus.Mitofus;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;

import java.util.Optional;

/**
 * Marks a boss: its strength is designed by hand, so it never gets a random mob level and is never an elite.
 */
public interface BossMob {
    /** The boss's fixed elemental type (an element_type id), used when skills hit it; none means neutral. */
    default Optional<ResourceLocation> element() {
        return Optional.empty();
    }

    /** The fight phase it is in, from 1; its elemental aura grows with it. A boss with a single phase stays at 1. */
    default int phase() {
        return 1;
    }

    /** Bosses of other sources: {@code data/mitofus/tags/entity_type/bosses.json}, built on the common {@code c:bosses} tag. */
    TagKey<EntityType<?>> TAG = TagKey.create(Registries.ENTITY_TYPE, Mitofus.id("bosses"));

    /** A mod boss, or a boss of vanilla or another mod (the Wither, the Ender Dragon...). */
    static boolean is(Entity entity) {
        return entity instanceof BossMob || entity.getType().is(TAG);
    }
}
