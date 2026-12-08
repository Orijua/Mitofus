package com.orijua.mitofus.feature.form.client;

import com.orijua.mitofus.core.registry.Definitions;
import com.orijua.mitofus.core.registry.ModAttachments;
import com.orijua.mitofus.core.registry.ModDatapackRegistries;
import com.orijua.mitofus.feature.form.ElementTypeDefinition;
import com.orijua.mitofus.feature.form.FormLook;
import com.orijua.mitofus.feature.vfx.VfxCue;
import com.orijua.mitofus.feature.vfx.VfxRules;
import com.orijua.mitofus.feature.vfx.client.VfxCues;
import com.orijua.mitofus.feature.vfx.client.VfxPlayer;
import com.orijua.mitofus.feature.vfx.client.VfxSettings;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.ClientTickEvent;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Draws the form auras: the element particles around every visible player wearing a form, from the {@link FormLook} the
 * server syncs. Your own aura in first person plays only the cue's {@code first_person} layers (the feet).
 */
public final class FormAuras {
    /** How far apart the points of the aura's rings are drawn around the player. */
    private static final float REACH = 0.6f;

    private FormAuras() {
    }

    /** The aura cue a player shows now, if any. */
    public static Optional<VfxCue> cue(Player player) {
        FormLook look = player.getData(ModAttachments.FORM_LOOK);
        if (look.element().isEmpty() || look.step() <= 0) {
            return Optional.empty();
        }
        return Definitions.get(player.level(), ModDatapackRegistries.ELEMENT_TYPE, look.element().get())
                .map(ElementTypeDefinition::vfx)
                .flatMap(vfx -> vfx.auraCue(look.step()))
                .flatMap(VfxCues.INSTANCE::get)
                .filter(cue -> cue.aura().isPresent());
    }

    /** Whether the aura of this player may show now: the setting is on, the player is neither hidden nor a spectator, and not transforming. */
    public static boolean shown(Player player) {
        // While the player transforms, the aura waits for the burst.
        return VfxSettings.formAura() && !player.isInvisible() && !player.isSpectator()
                && !com.orijua.mitofus.feature.vfx.client.VfxTimelines.holdsAura(player);
    }

    public static void tick(ClientTickEvent.Post event) {
        Minecraft minecraft = Minecraft.getInstance();
        ClientLevel level = minecraft.level;
        if (level == null || minecraft.isPaused() || !VfxSettings.formAura()) {
            return;
        }
        long time = level.getGameTime();
        Vec3 camera = minecraft.gameRenderer.getMainCamera().getPosition();
        for (Player player : level.players()) {
            if (!shown(player) || player.distanceToSqr(camera) > VfxRules.AURA_RANGE * VfxRules.AURA_RANGE) {
                continue;
            }
            cue(player).ifPresent(cue -> play(minecraft, player, cue, cue.aura().get(), time));
        }
    }

    private static void play(Minecraft minecraft, Player player, VfxCue cue, VfxCue.Aura aura, long time) {
        boolean firstPerson = player == minecraft.player && minecraft.options.getCameraType().isFirstPerson();
        if (VfxRules.auraDue(time, player.getId(), aura.interval())) {
            VfxPlayer.playAround(player, firstPerson ? feet(cue, aura) : cue.layers(), REACH);
        }
        if (aura.pulse().isPresent() && VfxRules.auraDue(time, player.getId(), aura.pulseEvery())) {
            // The pulse is a ring at the feet, so it plays in first person too.
            VfxCues.INSTANCE.get(aura.pulse().get()).ifPresent(pulse -> VfxPlayer.playAround(player, pulse.layers(), REACH));
        }
    }

    private static List<VfxCue.Layer> feet(VfxCue cue, VfxCue.Aura aura) {
        List<VfxCue.Layer> layers = new ArrayList<>(aura.firstPerson().size());
        for (int index : aura.firstPerson()) {
            layers.add(cue.layers().get(index));
        }
        return layers;
    }
}
