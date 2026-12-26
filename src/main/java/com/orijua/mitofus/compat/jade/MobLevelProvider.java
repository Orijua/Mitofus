package com.orijua.mitofus.compat.jade;

import com.orijua.mitofus.Mitofus;
import com.orijua.mitofus.core.registry.ModAttachments;
import com.orijua.mitofus.feature.bestiary.Bestiary;
import com.orijua.mitofus.feature.bestiary.TargetInfo;
import com.orijua.mitofus.feature.mob.MobLevel;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import snownee.jade.api.EntityAccessor;
import snownee.jade.api.IEntityComponentProvider;
import snownee.jade.api.ITooltip;
import snownee.jade.api.config.IPluginConfig;

/**
 * A character's level ("Level 35", as its name tag says) or, for a creature, how dangerous it is for this player and whether it is
 * an elite: the same the display over it shows (TargetDisplay), never its level.
 */
enum MobLevelProvider implements IEntityComponentProvider {
    INSTANCE;

    private static final ResourceLocation UID = Mitofus.id("mob_level");

    @Override
    public void appendTooltip(ITooltip tooltip, EntityAccessor accessor, IPluginConfig config) {
        // The level is synced to every client: the name tags read it too.
        MobLevel level = accessor.getEntity().getData(ModAttachments.MOB_LEVEL);
        if (!level.isLeveled()) {
            return;
        }
        if (!Bestiary.isCreature(accessor.getEntity())) {
            tooltip.add(Component.translatable("jade.mitofus.level", level.level()));
            return;
        }
        TargetInfo.of(accessor.getPlayer(), accessor.getEntity()).ifPresent(info -> {
            Component threat = Component.translatable("jade.mitofus.threat", info.threat().label());
            tooltip.add(info.elite() ? Component.translatable("jade.mitofus.elite", threat).withStyle(ChatFormatting.GOLD) : threat);
        });
    }

    @Override
    public ResourceLocation getUid() {
        return UID;
    }
}
