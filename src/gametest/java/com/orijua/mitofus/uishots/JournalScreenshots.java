package com.orijua.mitofus.uishots;

import com.orijua.mitofus.Mitofus;
import com.orijua.mitofus.core.client.MitofusTab;
import com.orijua.mitofus.core.client.MitofusTabs;
import com.orijua.mitofus.feature.economy.client.ShopTab;
import com.orijua.mitofus.feature.economy.client.TradeTab;
import com.orijua.mitofus.feature.form.client.FormsTab;
import com.orijua.mitofus.feature.npc.client.WorkshopTab;
import com.orijua.mitofus.feature.progression.client.ProfileTab;
import com.orijua.mitofus.feature.progression.client.StatusTab;
import com.orijua.mitofus.feature.quest.client.QuestsTab;
import com.orijua.mitofus.feature.skill.client.SkillsTab;
import com.orijua.mitofus.feature.talent.client.TalentsTab;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.Difficulty;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;

/**
 * Development tool, never shipped (game test source set): with the environment variable {@code MITOFUS_JOURNAL_SHOTS=true} on runClient, it
 * creates a flat creative world, opens every journal view in English and Spanish at the sizes that matter and saves a
 * screenshot of each in {@code run/screenshots/}, then quits. Run it under a virtual display, for example
 * {@code MITOFUS_JOURNAL_SHOTS=true xvfb-run -s "-screen 0 1280x720x24" ./gradlew runClient}.
 */
@EventBusSubscriber(modid = Mitofus.MODID, value = Dist.CLIENT)
public final class JournalScreenshots {
    private static final boolean ENABLED = "true".equals(System.getenv("MITOFUS_JOURNAL_SHOTS"));
    private static final List<Class<? extends MitofusTab>> VIEWS = List.of(StatusTab.class, ProfileTab.class,
            SkillsTab.class, TalentsTab.class, FormsTab.class, QuestsTab.class, TradeTab.class, ShopTab.class, WorkshopTab.class);
    /**
     * Window size in pixels and GUI scale: roomy, the default window, the smallest the game allows at scale 2
     * (320 x 240) and the smallest supported 250 x 162 at scale 1. The game lowers a scale that would leave less than
     * 320 x 240, so the file names give the size actually used.
     */
    private static final int[][] SIZES = {{1280, 720, 2}, {854, 480, 2}, {640, 480, 2}, {250, 162, 1}};
    private static final String[] LANGUAGES = {"en_us", "es_es"};
    private static final String[] SETUP = {
            "gamerule doDaylightCycle false", "time set noon", "mitofus set level 10",
            "item replace entity @s armor.head with minecraft:iron_helmet",
            "item replace entity @s armor.chest with minecraft:iron_chestplate",
            "item replace entity @s weapon.mainhand with minecraft:iron_sword",
            "item replace entity @s weapon.offhand with minecraft:shield",
            "give @s mitofus:gold_coin 3"};

    private static final Deque<Runnable> steps = new ArrayDeque<>();
    private static boolean started;
    private static boolean planned;
    private static int titleTicks;
    private static int wait;

    private JournalScreenshots() {
    }

    @SubscribeEvent
    static void onTick(ClientTickEvent.Post event) {
        if (!ENABLED) {
            return;
        }
        Minecraft minecraft = Minecraft.getInstance();
        if (!started) {
            // The title screen, or the accessibility welcome shown on a first start.
            if (minecraft.screen != null && minecraft.getOverlay() == null && ++titleTicks > 40) {
                started = true;
                createWorld(minecraft);
            }
            return;
        }
        // Wait while a language reload (or any loading overlay) runs, so the next size is not set under it.
        if (minecraft.player == null || minecraft.level == null || minecraft.getOverlay() != null) {
            return;
        }
        if (!planned) {
            planned = true;
            plan(minecraft);
            wait = 100;
        }
        if (wait > 0) {
            wait--;
            return;
        }
        Runnable next = steps.poll();
        if (next != null) {
            next.run();
            wait = 15;
        }
    }

    private static void applySize(Minecraft minecraft, int[] size) {
        minecraft.options.guiScale().set(size[2]);
        GLFW.glfwSetWindowSize(minecraft.getWindow().getWindow(), size[0], size[1]);
        minecraft.resizeDisplay();
    }

    private static void createWorld(Minecraft minecraft) {
        LevelSettings settings = new LevelSettings("journal-shots-" + System.currentTimeMillis(), GameType.CREATIVE, false,
                Difficulty.PEACEFUL, true, new GameRules(), WorldDataConfiguration.DEFAULT);
        minecraft.createWorldOpenFlows().createFreshLevel(settings.levelName(), settings, new WorldOptions(1L, false, false),
                registries -> registries.registryOrThrow(Registries.WORLD_PRESET).getHolderOrThrow(WorldPresets.FLAT).value()
                        .createWorldDimensions(), new TitleScreen());
    }

    private static void plan(Minecraft minecraft) {
        for (String command : SETUP) {
            steps.add(() -> minecraft.player.connection.sendCommand(command));
        }
        for (String language : LANGUAGES) {
            steps.add(() -> {
                minecraft.getLanguageManager().setSelected(language);
                minecraft.options.languageCode = language;
                minecraft.reloadResourcePacks();
            });
            steps.add(() -> { });
            steps.add(() -> { });
            for (int[] size : SIZES) {
                steps.add(() -> {
                    minecraft.setScreen(null);
                    applySize(minecraft, size);
                });
                for (int i = 0; i < VIEWS.size(); i++) {
                    Class<? extends MitofusTab> view = VIEWS.get(i);
                    int index = i;
                    // The size again before each view: a language reload can reset the GUI scale under the tool.
                    steps.add(() -> {
                        applySize(minecraft, size);
                        minecraft.setScreen(MitofusTabs.createScreen().showing(view));
                    });
                    steps.add(() -> {
                        String name = String.format("journal_%s_%dx%d_%02d_%s.png", language, minecraft.getWindow().getGuiScaledWidth(),
                                minecraft.getWindow().getGuiScaledHeight(), index, view.getSimpleName());
                        Screenshot.grab(minecraft.gameDirectory, name, minecraft.getMainRenderTarget(),
                                message -> Mitofus.LOGGER.info("Journal shot: {}", message.getString()));
                    });
                }
            }
        }
        steps.add(() -> {
            Mitofus.LOGGER.info("Journal shots done");
            minecraft.stop();
        });
    }
}
