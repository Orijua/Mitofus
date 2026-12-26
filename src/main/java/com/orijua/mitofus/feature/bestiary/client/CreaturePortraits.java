package com.orijua.mitofus.feature.bestiary.client;

import com.orijua.mitofus.Mitofus;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

/** The models of species, standing still, drawn inside boxes of the interface. */
final class CreaturePortraits {
    /** One creature per species, made for the level it is drawn in and never added to it. */
    private final Map<ResourceLocation, Optional<LivingEntity>> models = new HashMap<>();
    private Level level;

    private Optional<LivingEntity> model(ResourceLocation id) {
        Level now = Minecraft.getInstance().level;
        if (level != now) {
            models.clear();
            level = now;
        }
        return models.computeIfAbsent(id, key -> {
            try {
                return BuiltInRegistries.ENTITY_TYPE.getOptional(key).map(type -> type.create(now))
                        .filter(LivingEntity.class::isInstance).map(LivingEntity.class::cast);
            } catch (RuntimeException e) {
                Mitofus.LOGGER.warn("No portrait for {}", key, e);
                return Optional.empty();
            }
        });
    }

    /** Fits the whole creature in the box, feet near its bottom edge. */
    void draw(GuiGraphics graphics, ResourceLocation id, int x, int y, int width, int height) {
        LivingEntity creature = model(id).orElse(null);
        if (creature == null) {
            return;
        }
        // A body seen at an angle is wider and taller on screen than its hitbox.
        float scale = Math.min(width / (creature.getBbWidth() * 1.5f + 0.3f), height / (creature.getBbHeight() + creature.getBbWidth() * 0.6f + 0.25f));
        creature.yBodyRot = creature.yBodyRotO = 0;
        creature.yHeadRot = creature.yHeadRotO = 0;
        creature.setYRot(0);
        creature.setXRot(0);
        Quaternionf pose = new Quaternionf().rotateZ((float) Math.PI).rotateX((float) Math.toRadians(-15)).rotateY((float) Math.toRadians(35));
        graphics.enableScissor(x, y, x + width, y + height);
        InventoryScreen.renderEntityInInventory(graphics, x + width / 2f, y + height - creature.getBbWidth() * 0.2f * scale - 2, scale,
                new Vector3f(), pose, null, creature);
        graphics.disableScissor();
    }
}
