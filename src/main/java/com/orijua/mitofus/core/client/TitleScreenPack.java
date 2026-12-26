package com.orijua.mitofus.core.client;

import com.orijua.mitofus.Mitofus;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.repository.Pack;
import net.minecraft.server.packs.repository.PackSource;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.neoforge.client.event.ScreenEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.AddPackFindersEvent;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.function.Consumer;

/**
 * The title screen's background, as a resource pack inside the mod ({@code resourcepacks/title_screen}): the player can
 * take it off in the resource packs screen, and any pack above it wins. NeoForge leaves such packs off, so the first
 * start selects it, once; a file in the config folder remembers that, so a pack the player took off stays off.
 */
public final class TitleScreenPack {
    static final ResourceLocation LOCATION = Mitofus.id("resourcepacks/title_screen");
    /** The id NeoForge gives to a pack inside a mod. */
    static final String ID = "mod/" + LOCATION;
    private static final String MOD_RESOURCES = "mod_resources";

    private TitleScreenPack() {
    }

    public static void register(IEventBus modEventBus) {
        modEventBus.addListener(TitleScreenPack::addPack);
    }

    /** Runs after the options are read and before the game selects its packs, so the first start needs no reload. */
    private static void addPack(AddPackFindersEvent event) {
        if (event.getPackType() != PackType.CLIENT_RESOURCES) {
            return;
        }
        event.addPackFinders(LOCATION, PackType.CLIENT_RESOURCES, Component.translatable("pack.mitofus.title_screen"),
                PackSource.BUILT_IN, false, Pack.Position.BOTTOM);
        Minecraft minecraft = Minecraft.getInstance();
        Path marker = FMLPaths.CONFIGDIR.get().resolve("mitofus-title-screen-added.txt");
        if (minecraft == null || minecraft.options == null || Files.exists(marker)) {
            return;
        }
        select(minecraft.options.resourcePacks);
        // The options cannot be saved while the mods load: the first screen saves them.
        NeoForge.EVENT_BUS.addListener(new Consumer<ScreenEvent.Opening>() {
            @Override
            public void accept(ScreenEvent.Opening opening) {
                NeoForge.EVENT_BUS.unregister(this);
                minecraft.options.save();
                try {
                    Files.writeString(marker, "Mitofus has turned its title screen on once. Delete this file to turn it on again.\n");
                } catch (IOException e) {
                    Mitofus.LOGGER.warn("Could not write {}; the title screen pack will be selected again on the next start", marker, e);
                }
            }
        });
    }

    /** Selects the pack under every pack the player chose (the last of the list wins), but over the mods' own resources. */
    static void select(List<String> selected) {
        if (!selected.contains(ID)) {
            selected.add(selected.indexOf(MOD_RESOURCES) + 1, ID);
        }
    }
}
