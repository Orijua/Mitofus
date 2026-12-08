package com.orijua.mitofus.feature.mob;

import com.orijua.mitofus.Mitofus;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;

/**
 * Marks a boss: its strength is designed by hand, so it never gets a random mob level and is never an elite.
 */
public interface BossMob {
    /** Bosses of other sources: {@code data/mitofus/tags/entity_type/bosses.json}, built on the common {@code c:bosses} tag. */
    TagKey<EntityType<?>> TAG = TagKey.create(Registries.ENTITY_TYPE, Mitofus.id("bosses"));

    /** A mod boss, or a boss of vanilla or another mod (the Wither, the Ender Dragon...). */
    static boolean is(Entity entity) {
        return entity instanceof BossMob || entity.getType().is(TAG);
    }
}
