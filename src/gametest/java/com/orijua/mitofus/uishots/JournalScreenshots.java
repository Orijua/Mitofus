package com.orijua.mitofus.uishots;

import com.orijua.mitofus.Mitofus;
import com.orijua.mitofus.core.client.MitofusTab;
import com.orijua.mitofus.core.client.MitofusTabs;
import com.orijua.mitofus.core.config.MobBalance;
import com.orijua.mitofus.core.registry.ModAttachments;
import com.orijua.mitofus.feature.bestiary.PlayerBestiary;
import com.orijua.mitofus.feature.bestiary.client.BestiaryTab;
import com.orijua.mitofus.feature.economy.client.ShopTab;
import com.orijua.mitofus.feature.economy.client.TradeTab;
import com.orijua.mitofus.feature.fishing.PlayerCatchLog;
import com.orijua.mitofus.feature.fishing.client.CatchLogTab;
import com.orijua.mitofus.feature.form.client.FormsTab;
import com.orijua.mitofus.feature.mob.MobLevel;
import com.orijua.mitofus.feature.mob.MobLevelService;
import com.orijua.mitofus.feature.npc.client.WorkshopTab;
import com.orijua.mitofus.feature.progression.ClassSlot;
import com.orijua.mitofus.feature.progression.PlayerClasses;
import com.orijua.mitofus.feature.progression.client.ProfileTab;
import com.orijua.mitofus.feature.progression.client.StatusTab;
import com.orijua.mitofus.feature.quest.client.QuestsTab;
import com.orijua.mitofus.feature.skill.client.SkillsTab;
import com.orijua.mitofus.feature.talent.client.TalentsTab;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.tutorial.TutorialSteps;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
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
import java.util.Optional;

/**
 * Development tool, never shipped (game test source set): with the environment variable {@code MITOFUS_JOURNAL_SHOTS=true} on runClient, it
 * creates a flat creative world, opens every journal view in English and Spanish at the sizes that matter and saves a
 * screenshot of each in {@code run/screenshots/}, then quits. Run it under a virtual display, for example
 * {@code MITOFUS_JOURNAL_SHOTS=true xvfb-run -s "-screen 0 1280x720x24" ./gradlew runClient}. With {@code MITOFUS_TARGET_SHOTS=true}
 * instead, it saves the display over targeted creatures (one per danger band, elite or not, identified or not) and quits. With
 * {@code MITOFUS_MERCHANT_SHOTS=true}, it places the general merchant, saves his window and really sells him three fish. With
 * {@code MITOFUS_QUALITY_SHOTS=true}, it marks and sells by quality in the Trade tab through the real window, logs each check as
 * PASS or FAIL and saves the panel at every size. With {@code MITOFUS_CUELEBRE_SHOTS=true}, {@link CuelebreRecording} plays and records the Cuélebre's fight.
 */
@EventBusSubscriber(modid = Mitofus.MODID, value = Dist.CLIENT)
public final class JournalScreenshots {
    private static final boolean TARGETS = "true".equals(System.getenv("MITOFUS_TARGET_SHOTS"));
    private static final boolean MERCHANT = "true".equals(System.getenv("MITOFUS_MERCHANT_SHOTS"));
    private static final boolean QUALITY = "true".equals(System.getenv("MITOFUS_QUALITY_SHOTS"));
    private static final boolean ENABLED = TARGETS || MERCHANT || QUALITY || CuelebreRecording.ENABLED || "true".equals(System.getenv("MITOFUS_JOURNAL_SHOTS"));
    private static final List<Class<? extends MitofusTab>> VIEWS = List.of(StatusTab.class, ProfileTab.class, BestiaryTab.class, CatchLogTab.class,
            SkillsTab.class, TalentsTab.class, FormsTab.class, QuestsTab.class, TradeTab.class, ShopTab.class, WorkshopTab.class);
    /**
     * Window size in pixels and GUI scale: roomy, the default window, the smallest the game allows at scale 2
     * (320 x 240) and the smallest supported 250 x 162 at scale 1. The game lowers a scale that would leave less than
     * 320 x 240, so the file names give the size actually used.
     */
    private static final int[][] SIZES = sizes(System.getenv("MITOFUS_JOURNAL_SIZES"),
            new int[][]{{1280, 720, 2}, {854, 480, 2}, {640, 480, 2}, {250, 162, 1}});
    private static final String[] LANGUAGES = {"en_us", "es_es"};
    private static final String[] SETUP = {
            "gamerule doMobSpawning false", "gamerule doDaylightCycle false", "time set noon", "mitofus set level 10",
            "item replace entity @s armor.head with minecraft:iron_helmet",
            "item replace entity @s armor.chest with minecraft:iron_chestplate",
            "item replace entity @s weapon.mainhand with minecraft:iron_sword",
            "item replace entity @s weapon.offhand with minecraft:shield",
            "mitofus set profession farmer 60", "mitofus set profession fisher 50", "mitofus set profession woodcutter 23", "mitofus set mastery farmer",
            "give @s mitofus:gold_coin 3"};

    private static final Deque<Runnable> steps = new ArrayDeque<>();
    private static boolean started;
    private static boolean planned;
    private static int titleTicks;
    private static int wait;

    private JournalScreenshots() {
    }

    /** Other sizes from {@code MITOFUS_JOURNAL_SIZES}, such as {@code 1280x1440x2,640x480x2} (a tall one shows a whole scrolling view). */
    private static int[][] sizes(String value, int[][] fallback) {
        if (value == null || value.isBlank()) {
            return fallback;
        }
        return java.util.Arrays.stream(value.split(","))
                .map(size -> java.util.Arrays.stream(size.trim().split("x")).mapToInt(Integer::parseInt).toArray())
                .toArray(int[][]::new);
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
        if (CuelebreRecording.ENABLED) {
            CuelebreRecording.tick(minecraft);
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

    /** Puts the game's idea of the pointer in the top-left corner; moving the real cursor does not reach it under a virtual display. */
    private static void parkPointer(Minecraft minecraft) {
        GLFW.glfwSetCursorPos(minecraft.getWindow().getWindow(), 0, 0);
        try {
            for (String name : new String[]{"xpos", "ypos"}) {
                java.lang.reflect.Field field = minecraft.mouseHandler.getClass().getDeclaredField(name);
                field.setAccessible(true);
                field.setDouble(minecraft.mouseHandler, 0);
            }
        } catch (ReflectiveOperationException e) {
            Mitofus.LOGGER.warn("Journal shots: could not park the pointer", e);
        }
    }

    private static void createWorld(Minecraft minecraft) {
        LevelSettings settings = new LevelSettings("journal-shots-" + System.currentTimeMillis(), GameType.CREATIVE, false,
                Difficulty.EASY, true, new GameRules(), WorldDataConfiguration.DEFAULT);
        minecraft.createWorldOpenFlows().createFreshLevel(settings.levelName(), settings, new WorldOptions(1L, CuelebreRecording.IN_THE_CAVE, false),
                registries -> registries.registryOrThrow(Registries.WORLD_PRESET).getHolderOrThrow(WorldPresets.FLAT).value()
                        .createWorldDimensions(), new TitleScreen());
    }

    private static void plan(Minecraft minecraft) {
        // No vanilla movement hint over the window.
        minecraft.options.tutorialStep = TutorialSteps.NONE;
        minecraft.getTutorial().setStep(TutorialSteps.NONE);
        minecraft.getToasts().clear();
        for (String command : SETUP) {
            steps.add(() -> minecraft.player.connection.sendCommand(command));
        }
        // Eight studied species, one of them with an element, so the Bestiary view has something to show.
        steps.add(() -> {
            PlayerBestiary bestiary = PlayerBestiary.EMPTY.with(ResourceLocation.withDefaultNamespace("zombie"), Optional.of(Mitofus.id("earth")));
            for (String species : List.of("cow", "pig", "sheep", "chicken", "wolf", "spider", "bat")) {
                bestiary = bestiary.with(ResourceLocation.withDefaultNamespace(species), Optional.empty());
            }
            PlayerBestiary studied = bestiary;
            minecraft.getSingleplayerServer().execute(() -> minecraft.getSingleplayerServer().getPlayerList()
                    .getPlayer(minecraft.player.getUUID()).setData(ModAttachments.BESTIARY, studied));
        });
        if (TARGETS) {
            planTargets(minecraft);
            return;
        }
        if (MERCHANT) {
            planMerchant(minecraft);
            return;
        }
        if (QUALITY) {
            planQuality(minecraft);
            return;
        }
        // A few catches, one of them of a mod that is gone, so the Catch log has something to show.
        steps.add(() -> {
            PlayerCatchLog log = PlayerCatchLog.EMPTY;
            for (String line : List.of("minecraft:cod overworld river", "minecraft:cod overworld windswept_gravelly_hills", "minecraft:cod the_nether nether_wastes",
                    "minecraft:salmon overworld frozen_river", "mitofus:spotted_trout overworld river", "mitofus:spotted_trout the_end old_river",
                    "gone_mod:silver_eel overworld river")) {
                String[] part = line.split(" ");
                log = log.caught(ResourceLocation.parse(part[0]), new PlayerCatchLog.Area(ResourceLocation.withDefaultNamespace(part[1]),
                        ResourceLocation.withDefaultNamespace(part[2])));
            }
            PlayerCatchLog caught = log;
            minecraft.getSingleplayerServer().execute(() -> minecraft.getSingleplayerServer().getPlayerList()
                    .getPlayer(minecraft.player.getUUID()).setData(ModAttachments.CATCH_LOG, caught));
        });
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
                        // The pointer in a corner, away from the window, so no hover tooltip covers the view.
                        parkPointer(minecraft);
                        minecraft.setScreen(MitofusTabs.createScreen().showing(view));
                    });
                    steps.add(() -> {
                        String name = String.format("journal_%s_%dx%d_%02d_%s.png", language, minecraft.getWindow().getGuiScaledWidth(),
                                minecraft.getWindow().getGuiScaledHeight(), index, view.getSimpleName());
                        Screenshot.grab(minecraft.gameDirectory, name, minecraft.getMainRenderTarget(),
                                message -> Mitofus.LOGGER.info("Journal shot: {}", message.getString()));
                    });
                    if (view == StatusTab.class || view == ProfileTab.class || view == BestiaryTab.class || view == CatchLogTab.class) {
                        // The same view scrolled to its end, for the views that scroll on a short window.
                        steps.add(() -> {
                            int x = minecraft.getWindow().getGuiScaledWidth() / 2;
                            int y = minecraft.getWindow().getGuiScaledHeight() / 2;
                            // The Bestiary's list moves its selection to the last species, which has every kind of line.
                            for (int press = 0; view == BestiaryTab.class && press < 10; press++) {
                                minecraft.screen.keyPressed(GLFW.GLFW_KEY_DOWN, 0, 0);
                            }
                            for (int notch = 0; notch < 40; notch++) {
                                minecraft.screen.mouseScrolled(x, y, 0, -1);
                            }
                        });
                        steps.add(() -> {
                            String name = String.format("journal_%s_%dx%d_%02d_%s_end.png", language, minecraft.getWindow().getGuiScaledWidth(),
                                    minecraft.getWindow().getGuiScaledHeight(), index, view.getSimpleName());
                            Screenshot.grab(minecraft.gameDirectory, name, minecraft.getMainRenderTarget(),
                                    message -> Mitofus.LOGGER.info("Journal shot: {}", message.getString()));
                        });
                    }
                }
            }
        }
        steps.add(() -> {
            Mitofus.LOGGER.info("Journal shots done");
            minecraft.stop();
        });
    }

    /** A swordsman of level 20 looking at one zombie after another, with a second zombie beside it that must show nothing. */
    private static void planTargets(Minecraft minecraft) {
        steps.add(() -> applySize(minecraft, new int[]{1280, 720, 2}));
        targetShot(minecraft, "no_class", new MobLevel(5, false, Optional.of(Mitofus.id("earth"))), 1f, false);
        targetShot(minecraft, "weak", new MobLevel(5, false, Optional.of(Mitofus.id("earth"))), 0.25f, true);
        targetShot(minecraft, "even_neutral", new MobLevel(20, false), 0.5f, true);
        targetShot(minecraft, "hard_unknown", new MobLevel(25, false, Optional.of(Mitofus.id("fire"))), 0.75f, true);
        targetShot(minecraft, "very_hard_elite", new MobLevel(40, true, Optional.of(Mitofus.id("earth"))), 0.6f, true);
        steps.add(() -> minecraft.player.setXRot(60));
        steps.add(() -> grab(minecraft, "target_none.png"));
        steps.add(() -> {
            Mitofus.LOGGER.info("Target shots done");
            minecraft.stop();
        });
    }

    private static void targetShot(Minecraft minecraft, String name, MobLevel level, float health, boolean withClass) {
        steps.add(() -> minecraft.getSingleplayerServer().execute(() -> {
            ServerPlayer player = minecraft.getSingleplayerServer().getPlayerList().getPlayer(minecraft.player.getUUID());
            ServerLevel world = player.serverLevel();
            world.getEntitiesOfClass(Zombie.class, player.getBoundingBox().inflate(32)).forEach(Zombie::discard);
            player.setData(ModAttachments.PLAYER_CLASSES, withClass ? PlayerClasses.DEFAULT.withSlot(
                    ClassSlot.fresh(0, Mitofus.id("swordsman")).withProgress(20, 0)) : PlayerClasses.DEFAULT);
            for (double x : new double[]{0, 1.8}) {
                Zombie zombie = EntityType.ZOMBIE.create(world);
                zombie.setNoAi(true);
                zombie.setSilent(true);
                zombie.moveTo(player.getX() + x, player.getY(), player.getZ() + 3.5, 180, 0);
                zombie.setYHeadRot(180);
                MobLevelService.assign(zombie, level, MobBalance.current());
                zombie.setHealth(zombie.getMaxHealth() * health);
                zombie.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.LEATHER_HELMET));
                world.addFreshEntity(zombie);
            }
        }));
        steps.add(() -> {
            minecraft.setScreen(null);
            minecraft.player.setYRot(0);
            minecraft.player.setXRot(5);
        });
        steps.add(() -> { });
        steps.add(() -> grab(minecraft, "target_" + name + ".png"));
    }

    /** The flat world plays Mitofus here, so the real command, window, orders and answers are used from end to end. */
    private static void planMerchant(Minecraft minecraft) {
        steps.add(() -> com.orijua.mitofus.feature.world.MitofusWorld.standIn(minecraft.getSingleplayerServer().overworld()));
        for (String command : List.of("clear @s", "mitofus reset trade", "tp @s ~ ~ ~ 0 0", "mitofus spawn merchant",
                // In the main bag, whose slots are not kept in step by themselves while the window is open.
                "item replace entity @s inventory.11 with mitofus:spotted_trout 14", "give @s minecraft:iron_sword[mitofus:item_rating=epic] 1",
                "give @s minecraft:iron_helmet[mitofus:item_rating=rare] 1")) {
            steps.add(() -> minecraft.player.connection.sendCommand(command));
        }
        steps.add(() -> applySize(minecraft, SIZES[0]));
        steps.add(() -> grab(minecraft, "merchant_world.png"));
        for (String language : LANGUAGES) {
            steps.add(() -> {
                minecraft.getLanguageManager().setSelected(language);
                minecraft.options.languageCode = language;
                minecraft.reloadResourcePacks();
            });
            steps.add(() -> { });
            for (int[] size : SIZES) {
                steps.add(() -> {
                    minecraft.setScreen(null);
                    applySize(minecraft, size);
                    parkPointer(minecraft);
                    minecraft.getSingleplayerServer().execute(() -> {
                        ServerPlayer player = minecraft.getSingleplayerServer().getPlayerList().getPlayer(minecraft.player.getUUID());
                        player.closeContainer();
                        player.serverLevel().getEntitiesOfClass(com.orijua.mitofus.feature.npc.GeneralMerchantNpc.class,
                                player.getBoundingBox().inflate(6)).forEach(merchant -> merchant.interact(player, net.minecraft.world.InteractionHand.MAIN_HAND));
                    });
                });
                steps.add(() -> grab(minecraft, "merchant_" + language + "_" + minecraft.getWindow().getGuiScaledWidth() + "_gear.png"));
                steps.add(() -> ((com.orijua.mitofus.feature.npc.client.GeneralMerchantScreen) minecraft.screen).show(1));
                steps.add(() -> grab(minecraft, "merchant_" + language + "_" + minecraft.getWindow().getGuiScaledWidth() + "_fish.png"));
            }
        }
        // Two more fish, sell, yes: the buttons a player would press.
        press(minecraft, "+");
        press(minecraft, "+");
        steps.add(() -> pressNow(minecraft, net.minecraft.client.resources.language.I18n.get("screen.mitofus.trade.sell_selected", "", "").substring(0, 3)));
        steps.add(() -> grab(minecraft, "merchant_confirm.png"));
        steps.add(() -> pressNow(minecraft, net.minecraft.network.chat.CommonComponents.GUI_YES.getString()));
        steps.add(() -> { });
        steps.add(() -> grab(minecraft, "merchant_sold.png"));
        steps.add(() -> {
            Mitofus.LOGGER.info("Merchant shots done: {} fish left, purse {}", minecraft.player.getInventory().countItem(
                    com.orijua.mitofus.core.registry.ModItems.SPOTTED_TROUT.get()), minecraft.player.getData(ModAttachments.PURSE));
            minecraft.stop();
        });
    }

    /**
     * Slots 0 to 4: a plain sword, one enhanced, one renamed, a rare one and one not appraised; slot 9, a plain helmet. Every step
     * goes through the real screens, the keyboard included, and the server's answer.
     */
    private static void planQuality(Minecraft minecraft) {
        steps.add(() -> minecraft.player.connection.sendCommand("mitofus reset trade"));
        stock(minecraft);
        steps.add(() -> {
            applySize(minecraft, SIZES[0]);
            parkPointer(minecraft);
            minecraft.player.getInventory().selected = 8;
            minecraft.setScreen(MitofusTabs.createScreen().showing(TradeTab.class));
        });
        press(minecraft, text("screen.mitofus.trade.quality"));
        press(minecraft, text("screen.mitofus.trade.quality.select"));
        check(minecraft, "common marks the two plain pieces", () -> sellButton(minecraft).startsWith("Sell (2)"));
        pressSell(minecraft);
        check(minecraft, "a Common list asks first", () -> confirming(minecraft));
        steps.add(() -> grab(minecraft, "quality_confirm_plain.png"));
        key(minecraft, GLFW.GLFW_KEY_ENTER);
        check(minecraft, "Enter on the question answers No", () -> !confirming(minecraft) && pieces(minecraft) == 6 && sellButton(minecraft).startsWith("Sell (2)"));
        pressSell(minecraft);
        key(minecraft, GLFW.GLFW_KEY_ESCAPE);
        check(minecraft, "Escape cancels", () -> !confirming(minecraft) && pieces(minecraft) == 6);
        // Enter on each control of the panel, as the keyboard focus would.
        for (String label : List.of("<", ">", text("screen.mitofus.trade.quality.select"))) {
            steps.add(() -> focusAndEnter(minecraft, label));
            check(minecraft, "Enter on " + label + " sells nothing", () -> !confirming(minecraft) && pieces(minecraft) == 6);
        }
        steps.add(() -> focusAndEnter(minecraft, text("screen.mitofus.trade.quality.include.enhanced")));
        check(minecraft, "a box clears the list and sells nothing", () -> sellButton(minecraft).startsWith("Sell (0)") && pieces(minecraft) == 6);
        press(minecraft, text("screen.mitofus.trade.quality.include.named"));
        press(minecraft, ">");
        press(minecraft, text("screen.mitofus.trade.quality.select"));
        check(minecraft, "named, enhanced and up to Rare", () -> sellButton(minecraft).startsWith("Sell (5)"));
        pressSell(minecraft);
        steps.add(() -> grab(minecraft, "quality_confirm_protected.png"));
        // A piece moves while the question is open.
        steps.add(() -> onServer(minecraft, player -> {
            player.getInventory().setItem(20, player.getInventory().removeItemNoUpdate(0));
        }));
        steps.add(() -> { });
        press(minecraft, net.minecraft.network.chat.CommonComponents.GUI_YES.getString());
        steps.add(() -> { });
        check(minecraft, "a moved piece stops the sale", () -> !confirming(minecraft) && pieces(minecraft) == 6 && sellButton(minecraft).startsWith("Sell (4)"));
        steps.add(() -> grab(minecraft, "quality_changed.png"));
        // The price falls while the question is open.
        pressSell(minecraft);
        check(minecraft, "it asks again", () -> confirming(minecraft));
        steps.add(() -> onServer(minecraft, player -> {
            var saturation = com.orijua.mitofus.feature.economy.TradeService.saturation(player);
            for (int i = 0; i < 6; i++) {
                saturation = saturation.recordSale(new com.orijua.mitofus.feature.economy.TradeKey(com.orijua.mitofus.feature.economy.TradeCategory.SWORD,
                        com.orijua.mitofus.feature.equipment.ItemRating.RARE), com.orijua.mitofus.feature.economy.TradeRules.day(player.level().getGameTime()),
                        com.orijua.mitofus.core.config.TradeBalance.current());
            }
            player.setData(ModAttachments.TRADE_SATURATION, saturation);
        }));
        steps.add(() -> { });
        press(minecraft, net.minecraft.network.chat.CommonComponents.GUI_YES.getString());
        steps.add(() -> { });
        check(minecraft, "a changed price stops the sale", () -> !confirming(minecraft) && pieces(minecraft) == 6);
        // Another view and back: a prepared list does not survive without its question.
        steps.add(() -> {
            for (int modifier : new int[]{GLFW.GLFW_KEY_RIGHT, GLFW.GLFW_KEY_LEFT}) {
                ((com.orijua.mitofus.core.client.MitofusScreen) minecraft.screen).children().stream()
                        .filter(net.minecraft.client.gui.components.Button.class::isInstance).map(net.minecraft.client.gui.components.Button.class::cast)
                        .filter(button -> button.getMessage().getString().equals(text(modifier == GLFW.GLFW_KEY_RIGHT ? "tab.mitofus.shop" : "tab.mitofus.trade")))
                        .findFirst().orElseThrow().onPress();
            }
        });
        check(minecraft, "leaving the view clears a prepared list", () -> sellButton(minecraft).startsWith("Sell (0)"));
        press(minecraft, text("screen.mitofus.trade.quality"));
        press(minecraft, text("screen.mitofus.trade.quality.select"));
        check(minecraft, "the maximum and the boxes are back at the start", () -> sellButton(minecraft).startsWith("Sell (2)"));
        steps.add(() -> onServer(minecraft, player -> player.getInventory().setItem(0, player.getInventory().removeItemNoUpdate(20))));
        steps.add(() -> { });
        press(minecraft, text("screen.mitofus.trade.quality.select"));
        steps.add(() -> minecraft.player.getInventory().selected = 0);
        check(minecraft, "a marked piece that comes to the hand leaves the list", () -> sellButton(minecraft).startsWith("Sell (1)"));
        steps.add(() -> minecraft.player.getInventory().selected = 8);
        press(minecraft, text("screen.mitofus.trade.quality.select"));
        check(minecraft, "and can be marked again once it is not held", () -> sellButton(minecraft).startsWith("Sell (2)"));
        pressSell(minecraft);
        press(minecraft, net.minecraft.network.chat.CommonComponents.GUI_YES.getString());
        steps.add(() -> { });
        steps.add(() -> { });
        check(minecraft, "Yes sells the two plain pieces and nothing else", () -> pieces(minecraft) == 4 && sellButton(minecraft).startsWith("Sell (0)"));
        // By hand, as always: All on ordinary Common pieces sells at once.
        stock(minecraft);
        steps.add(() -> onServer(minecraft, player -> {
            player.getInventory().clearContent();
            player.getInventory().setItem(0, rated(Items.IRON_SWORD, com.orijua.mitofus.feature.equipment.ItemRating.COMMON));
        }));
        press(minecraft, text("screen.mitofus.trade.select_all"));
        pressSell(minecraft);
        steps.add(() -> { });
        steps.add(() -> { });
        check(minecraft, "a Common list marked by hand still sells without asking", () -> !confirming(minecraft) && pieces(minecraft) == 0);
        stock(minecraft);
        for (String language : LANGUAGES) {
            steps.add(() -> {
                minecraft.getLanguageManager().setSelected(language);
                minecraft.options.languageCode = language;
                minecraft.reloadResourcePacks();
            });
            steps.add(() -> { });
            for (int[] size : SIZES) {
                steps.add(() -> {
                    minecraft.setScreen(null);
                    applySize(minecraft, size);
                    parkPointer(minecraft);
                    minecraft.setScreen(MitofusTabs.createScreen().showing(TradeTab.class));
                });
                shot(minecraft, language, "closed");
                steps.add(() -> pressNow(minecraft, text("screen.mitofus.trade.quality")));
                steps.add(() -> {
                    for (String key : List.of("include.named", "include.enhanced", "include.enchanted", "include.held")) {
                        pressNow(minecraft, text("screen.mitofus.trade.quality." + key));
                    }
                    for (int i = 0; i < 7; i++) {
                        pressNow(minecraft, ">");
                    }
                    minecraft.player.getInventory().selected = 1;
                    pressNow(minecraft, text("screen.mitofus.trade.quality.select"));
                });
                shot(minecraft, language, "open");
                steps.add(() -> pressNow(minecraft, net.minecraft.client.resources.language.I18n.get("screen.mitofus.trade.sell_selected", "", "").substring(0, 4)));
                shot(minecraft, language, "confirm");
            }
        }
        steps.add(() -> {
            Mitofus.LOGGER.info("Quality shots done");
            minecraft.stop();
        });
    }

    private static ItemStack rated(net.minecraft.world.item.Item item, com.orijua.mitofus.feature.equipment.ItemRating rating) {
        ItemStack stack = new ItemStack(item);
        stack.set(com.orijua.mitofus.core.registry.ModDataComponents.ITEM_RATING, rating);
        com.orijua.mitofus.feature.equipment.EquipmentService.refreshName(stack);
        return stack;
    }

    private static void stock(Minecraft minecraft) {
        steps.add(() -> onServer(minecraft, player -> {
            var common = com.orijua.mitofus.feature.equipment.ItemRating.COMMON;
            var inventory = player.getInventory();
            inventory.clearContent();
            inventory.setItem(0, rated(Items.IRON_SWORD, common));
            ItemStack enhanced = rated(Items.IRON_SWORD, common);
            enhanced.set(com.orijua.mitofus.core.registry.ModDataComponents.ENHANCEMENT, 3);
            com.orijua.mitofus.feature.equipment.EquipmentService.refreshName(enhanced);
            inventory.setItem(1, enhanced);
            ItemStack renamed = rated(Items.IRON_SWORD, common);
            renamed.set(net.minecraft.core.component.DataComponents.CUSTOM_NAME, net.minecraft.network.chat.Component.literal("Old friend"));
            inventory.setItem(2, renamed);
            inventory.setItem(3, rated(Items.IRON_SWORD, com.orijua.mitofus.feature.equipment.ItemRating.RARE));
            ItemStack hidden = rated(Items.IRON_SWORD, com.orijua.mitofus.feature.equipment.ItemRating.LEGENDARY);
            com.orijua.mitofus.feature.equipment.AppraisalService.markUnappraised(hidden, player.getRandom());
            inventory.setItem(4, hidden);
            inventory.setItem(9, rated(Items.IRON_HELMET, common));
        }));
        steps.add(() -> { });
    }

    private static void onServer(Minecraft minecraft, java.util.function.Consumer<ServerPlayer> action) {
        minecraft.getSingleplayerServer().execute(() -> action.accept(minecraft.getSingleplayerServer().getPlayerList().getPlayer(minecraft.player.getUUID())));
    }

    private static String text(String key) {
        return net.minecraft.client.resources.language.I18n.get(key);
    }

    private static int pieces(Minecraft minecraft) {
        return (int) minecraft.player.getInventory().items.stream().filter(stack -> !stack.isEmpty()).count();
    }

    private static boolean confirming(Minecraft minecraft) {
        return minecraft.screen instanceof com.orijua.mitofus.core.client.MitofusConfirmScreen;
    }

    private static String sellButton(Minecraft minecraft) {
        return minecraft.screen.children().stream().filter(net.minecraft.client.gui.components.Button.class::isInstance)
                .map(child -> ((net.minecraft.client.gui.components.Button) child).getMessage().getString())
                .filter(label -> label.startsWith("Sell (")).findFirst().orElse("no sell button");
    }

    private static void pressSell(Minecraft minecraft) {
        steps.add(() -> pressNow(minecraft, "Sell ("));
    }

    private static void key(Minecraft minecraft, int key) {
        steps.add(() -> minecraft.screen.keyPressed(key, 0, 0));
    }

    private static void focusAndEnter(Minecraft minecraft, String label) {
        var widget = widget(minecraft, label);
        minecraft.screen.setFocused(widget);
        minecraft.screen.keyPressed(GLFW.GLFW_KEY_ENTER, 0, 0);
    }

    private static net.minecraft.client.gui.components.AbstractButton widget(Minecraft minecraft, String label) {
        return minecraft.screen.children().stream().filter(net.minecraft.client.gui.components.AbstractButton.class::isInstance)
                .map(net.minecraft.client.gui.components.AbstractButton.class::cast)
                .filter(button -> button.getMessage().getString().startsWith(label)).findFirst().orElseThrow();
    }

    private static void check(Minecraft minecraft, String what, java.util.function.BooleanSupplier passed) {
        steps.add(() -> {
            if (passed.getAsBoolean()) {
                Mitofus.LOGGER.info("Quality check PASS: {}", what);
            } else {
                Mitofus.LOGGER.error("Quality check FAIL: {} ({} pieces, {})", what, pieces(minecraft), confirming(minecraft) ? "asking" : sellButton(minecraft));
            }
        });
    }

    private static void shot(Minecraft minecraft, String language, String name) {
        steps.add(() -> grab(minecraft, "quality_" + language + "_" + minecraft.getWindow().getGuiScaledWidth() + "_" + name + ".png"));
    }

    private static void press(Minecraft minecraft, String label) {
        steps.add(() -> pressNow(minecraft, label));
    }

    /** Clicks the button of the open screen whose text starts with {@code label}. */
    private static void pressNow(Minecraft minecraft, String label) {
        minecraft.screen.children().stream().filter(net.minecraft.client.gui.components.AbstractButton.class::isInstance)
                .map(net.minecraft.client.gui.components.AbstractButton.class::cast).filter(button -> button.getMessage().getString().startsWith(label))
                .findFirst().ifPresentOrElse(net.minecraft.client.gui.components.AbstractButton::onPress,
                        () -> Mitofus.LOGGER.error("Journal shots: no button {}", label));
    }

    private static void grab(Minecraft minecraft, String name) {
        Screenshot.grab(minecraft.gameDirectory, name, minecraft.getMainRenderTarget(),
                message -> Mitofus.LOGGER.info("Journal shot: {}", message.getString()));
    }
}
