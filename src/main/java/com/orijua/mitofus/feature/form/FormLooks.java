package com.orijua.mitofus.feature.form;

import com.orijua.mitofus.core.registry.Definitions;
import com.orijua.mitofus.core.registry.ModAttachments;
import com.orijua.mitofus.core.registry.ModDatapackRegistries;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;

import java.util.Optional;

/**
 * Keeps {@link ModAttachments#FORM_LOOK} in step with the equipped form, so the players who see this one draw its aura.
 * It changes only when a form goes on or off or its level crosses an aura step: a few bytes per change, never per tick.
 */
public final class FormLooks {
    private FormLooks() {
    }

    public static void register(IEventBus gameBus) {
        // A new or respawned player entity starts with the default look, so it is sent again.
        gameBus.addListener((PlayerEvent.PlayerLoggedInEvent event) -> resend(event.getEntity()));
        gameBus.addListener((PlayerEvent.PlayerRespawnEvent event) -> resend(event.getEntity()));
        gameBus.addListener((PlayerEvent.PlayerChangedDimensionEvent event) -> resend(event.getEntity()));
    }

    /** What others should see of the player's form now. */
    public static FormLook of(ServerPlayer player) {
        return FormService.equipped(player).map(owned -> {
            ElementVfx vfx = Definitions.get(player.level(), ModDatapackRegistries.ELEMENT_TYPE, owned.form().type())
                    .map(ElementTypeDefinition::vfx)
                    .orElse(ElementVfx.NONE);
            return new FormLook(Optional.of(owned.form().type()), vfx.step(owned.level()));
        }).orElse(FormLook.NONE);
    }

    /** The equip cue of the form's element, if it has one: the transformation. */
    public static void playEquip(ServerPlayer player, net.minecraft.resources.ResourceLocation form) {
        elementOf(player, form).ifPresent(element -> vfx(player, element).equip()
                .ifPresent(cue -> com.orijua.mitofus.feature.vfx.VfxEvents.form(player, cue, Optional.of(element))));
    }

    /** The unequip cue of the form's element, if it has one: a short burst. */
    public static void playUnequip(ServerPlayer player, net.minecraft.resources.ResourceLocation form) {
        elementOf(player, form).ifPresent(element -> vfx(player, element).unequip()
                .ifPresent(cue -> com.orijua.mitofus.feature.vfx.VfxEvents.form(player, cue, Optional.of(element))));
    }

    private static Optional<net.minecraft.resources.ResourceLocation> elementOf(ServerPlayer player, net.minecraft.resources.ResourceLocation form) {
        return Definitions.get(player.level(), ModDatapackRegistries.FORM, form).map(FormDefinition::type);
    }

    private static ElementVfx vfx(ServerPlayer player, net.minecraft.resources.ResourceLocation element) {
        return Definitions.get(player.level(), ModDatapackRegistries.ELEMENT_TYPE, element).map(ElementTypeDefinition::vfx).orElse(ElementVfx.NONE);
    }

    /** Sends the look only if it changed. */
    public static void refresh(ServerPlayer player) {
        FormLook look = of(player);
        if (!look.equals(player.getData(ModAttachments.FORM_LOOK))) {
            player.setData(ModAttachments.FORM_LOOK, look);
        }
    }

    private static void resend(net.minecraft.world.entity.player.Player player) {
        if (player instanceof ServerPlayer server) {
            server.setData(ModAttachments.FORM_LOOK, of(server));
        }
    }
}
