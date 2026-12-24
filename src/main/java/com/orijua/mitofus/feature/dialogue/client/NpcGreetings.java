package com.orijua.mitofus.feature.dialogue.client;

import com.orijua.mitofus.feature.dialogue.NpcGreeting;
import com.orijua.mitofus.feature.vfx.VfxPayload;
import com.orijua.mitofus.feature.vfx.client.VfxPlayer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.world.entity.Entity;

/**
 * Opens an NPC's window with its greeting (see {@link NpcGreeting}). The cue plays on this client only, with no packet, and only
 * here: a window that is resized, rebuilt or shown again after a confirmation never passes through this class. Client only.
 */
public final class NpcGreetings {
    private static final NpcGreeting SERVICE = new NpcGreeting();

    private NpcGreetings() {
    }

    /** The player clicked an NPC whose window opens when the server answers. */
    public static void clicked(Entity npc) {
        SERVICE.click(npc.getId());
    }

    /** Opens the window the server sent for {@code npc}, greeting only when it answers a click. */
    public static void openService(Screen screen, int npc) {
        Minecraft minecraft = Minecraft.getInstance();
        boolean greets = SERVICE.answersClick(npc);
        Entity entity = minecraft.level == null ? null : minecraft.level.getEntity(npc);
        if (greets && entity != null) {
            open(screen, entity);
        } else {
            minecraft.setScreen(screen);
        }
    }

    /** Opens a window the player asked for by clicking {@code npc}, and greets if nothing kept it from opening. */
    public static void open(Screen screen, Entity npc) {
        Minecraft minecraft = Minecraft.getInstance();
        minecraft.setScreen(screen);
        if (minecraft.screen != screen || minecraft.player == null) {
            return; // another mod cancelled or replaced the window
        }
        NpcGreeting.cue(minecraft.player, npc.getType()).ifPresent(cue -> VfxPlayer.play(new VfxPayload(cue, npc.getId(),
                npc.getX(), npc.getEyeY(), npc.getZ(), npc.getYRot(), 0, 0, 0, (byte) 0, (byte) 0, (byte) 0)));
    }
}
