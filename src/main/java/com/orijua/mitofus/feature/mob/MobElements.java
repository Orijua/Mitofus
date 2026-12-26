package com.orijua.mitofus.feature.mob;

import com.orijua.mitofus.core.config.AltamiraBalance;
import com.orijua.mitofus.core.config.MobElementBalance;
import com.orijua.mitofus.core.registry.Definitions;
import com.orijua.mitofus.core.registry.ModAttachments;
import com.orijua.mitofus.core.registry.ModDatapackRegistries;
import com.orijua.mitofus.feature.form.ElementRules;
import com.orijua.mitofus.feature.form.FormService;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.biome.Biome;

import java.util.Optional;

/**
 * The element of a creature when a skill hits it (#403): a player's worn form, a boss's fixed element, a training
 * dummy's profile, or the element a hostile mob took where it spawned ({@link MobLevel#element()}). Everything else is neutral.
 */
public final class MobElements {
    private MobElements() {
    }

    /** The defending element of {@code target}, if any. */
    public static Optional<ResourceLocation> of(LivingEntity target) {
        if (target instanceof Player player) {
            return FormService.defenseElement(player);
        }
        if (target instanceof BossMob boss) {
            return boss.element();
        }
        if (target instanceof com.orijua.mitofus.feature.training.TrainingDummy dummy) {
            return dummy.profile().element();
        }
        return target instanceof Mob mob ? mob.getData(ModAttachments.MOB_LEVEL).element() : Optional.empty();
    }

    /** The damage multiplier of a hit of {@code element} on {@code target}: 1 when either has no element. See {@link ElementRules}. */
    public static double matchup(ServerLevel level, Optional<ResourceLocation> element, LivingEntity target) {
        if (element.isEmpty()) {
            return 1.0;
        }
        Optional<ResourceLocation> defender = of(target);
        return ElementRules.multiplier(element, Definitions.get(level, ModDatapackRegistries.ELEMENT_TYPE, element.get()),
                defender, defender.flatMap(id -> Definitions.get(level, ModDatapackRegistries.ELEMENT_TYPE, id)));
    }

    /**
     * The element a mob takes now, where it stands: a boss's own, the Keeper of Altamira's fixed one, else the
     * {@code mob_type} table's for its type and biome.
     */
    public static Optional<ResourceLocation> forSpawn(Mob mob) {
        if (mob instanceof BossMob boss) {
            return boss.element();
        }
        if (AltamiraKeeper.is(mob)) {
            return Optional.of(AltamiraBalance.current().keeperElement());
        }
        Holder<Biome> biome = mob.level().getBiome(mob.blockPosition());
        return MobElementBalance.current().element(BuiltInRegistries.ENTITY_TYPE.getKey(mob.getType()),
                biome.unwrapKey().map(ResourceKey::location),
                tag -> biome.is(TagKey.create(Registries.BIOME, tag)));
    }
}
