package com.orijua.mitofus.uishots;

import com.mojang.blaze3d.platform.NativeImage;
import com.orijua.mitofus.Mitofus;
import com.orijua.mitofus.feature.mob.Cuelebre;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.tutorial.TutorialSteps;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

/**
 * Development tool, never shipped: with {@code MITOFUS_CUELEBRE_SHOTS=true}, {@link JournalScreenshots} creates its flat world and
 * this plays the Cuélebre's fight in it with the real client, keys and clicks. Every tick of each take is a picture in
 * {@code run/screenshots/cuelebre/<take>/}, 20 for a second of game (the game itself runs slower, so none is missed).
 * {@code MITOFUS_CUELEBRE_TAKES=caught,yawn} records only those.
 */
final class CuelebreRecording {
    static final boolean ENABLED = "true".equals(System.getenv("MITOFUS_CUELEBRE_SHOTS"));
    private static final String ONLY = System.getenv().getOrDefault("MITOFUS_CUELEBRE_TAKES", "");

    /** What the player does in each tick of a take that lasts {@code ticks}; the first {@code skipped} are not saved. */
    private record Take(String name, CameraType camera, int skipped, int ticks, double x, double z, Script script) {
    }

    private interface Script {
        void tick(Minecraft minecraft, Cuelebre boss, int tick);
    }

    private static final List<Take> TAKES = List.of(
            new Take("gap_first_person", CameraType.FIRST_PERSON, 0, 210, 3.4, 0, CuelebreRecording::throughTheGap),
            new Take("gap_seen_from_behind", CameraType.THIRD_PERSON_BACK, 0, 210, 3.4, 0, CuelebreRecording::throughTheGap),
            new Take("gap_seen_from_the_front", CameraType.THIRD_PERSON_FRONT, 0, 110, 3.4, 0, CuelebreRecording::throughTheGap),
            new Take("caught", CameraType.FIRST_PERSON, 0, 110, 2.9, 2.9, CuelebreRecording::caught),
            new Take("neck_from_the_side", CameraType.FIRST_PERSON, 0, 150, 3.4, 0, CuelebreRecording::besideTheNeck),
            new Take("bite", CameraType.FIRST_PERSON, 0, 150, 3.9, 0, (minecraft, boss, tick) -> look(minecraft, boss.heap().add(0, 2.0, 0))),
            new Take("sweep", CameraType.FIRST_PERSON, 80, 190, 5.2, 0, (minecraft, boss, tick) -> look(minecraft, boss.heap().add(0, 1.6, 0))),
            new Take("yawn", CameraType.FIRST_PERSON, 480, 600, 6, 6, (minecraft, boss, tick) -> look(minecraft, boss.getEyePosition())));

    private static int setup;
    private static int take = -1;
    private static int tick;

    private CuelebreRecording() {
    }

    static void tick(Minecraft minecraft) {
        if (setup < 100) {
            prepare(minecraft, setup++);
            return;
        }
        Cuelebre boss = null;
        for (var entity : minecraft.level.entitiesForRendering()) {
            boss = entity instanceof Cuelebre found ? found : boss;
        }
        if (take < 0 || tick >= TAKES.get(take).ticks()) {
            do {
                take++;
            } while (take < TAKES.size() && !ONLY.isEmpty() && !List.of(ONLY.split(",")).contains(TAKES.get(take).name()));
            tick = -60; // the boss of the new arena arrives and the player settles
            stop(minecraft);
            if (take >= TAKES.size()) {
                Mitofus.LOGGER.info("Cuelebre recording done");
                minecraft.stop();
                return;
            }
        }
        Take now = TAKES.get(take);
        if (tick == -60) {
            command(minecraft, "tp @s 0.5 -60 0.5");
            command(minecraft, "effect give @s minecraft:instant_health 1 10");
            command(minecraft, "effect give @s minecraft:saturation 1 10");
        } else if (tick == -50) {
            command(minecraft, "mitofus spawn cuelebre_arena");
            minecraft.options.setCameraType(now.camera());
        } else if (tick == -30 && boss != null) {
            Vec3 at = boss.heap().add(now.x(), 0, now.z());
            command(minecraft, "tp @s " + at.x + " " + at.y + " " + at.z);
        } else if (tick > -20 && boss != null) {
            if (tick < 0) {
                look(minecraft, boss.heap().add(0, 1.2, 0));
            } else {
                now.script().tick(minecraft, boss, tick);
                if (tick >= now.skipped()) {
                    save(minecraft, now.name(), tick - now.skipped());
                }
            }
        }
        tick++;
    }

    private static void prepare(Minecraft minecraft, int step) {
        List<String> commands = List.of("gamerule doMobSpawning false", "gamerule doDaylightCycle false", "gamerule sendCommandFeedback false",
                "gamerule naturalRegeneration true", "time set 3000", "mitofus set level 10", "item replace entity @s weapon.mainhand with minecraft:iron_sword",
                "gamemode survival", "tick rate 14");
        if (step == 0) {
            minecraft.options.tutorialStep = TutorialSteps.NONE;
            minecraft.getTutorial().setStep(TutorialSteps.NONE);
            minecraft.options.pauseOnLostFocus = false;
            minecraft.setScreen(null);
        } else if (step % 5 == 0 && step / 5 <= commands.size()) {
            command(minecraft, commands.get(step / 5 - 1));
        }
        minecraft.getToasts().clear();
        minecraft.gui.getChat().clearMessages(true);
    }

    /** Robs the heap, runs out through the east gap, turns round and strikes the stuck head. */
    private static void throughTheGap(Minecraft minecraft, Cuelebre boss, int tick) {
        Vec3 from = minecraft.player.position().subtract(boss.heap());
        if (tick == 15) {
            rob(minecraft, boss);
        }
        if (tick < 20) {
            return;
        }
        if (from.x < 10.3 && tick < 70) {
            look(minecraft, boss.heap().add(14, 1.6, 0));
            minecraft.options.keyUp.setDown(true);
            minecraft.options.keySprint.setDown(true);
            return;
        }
        stop(minecraft);
        look(minecraft, tick < 175 ? boss.heap().add(8, 0.9, 0) : boss.getEyePosition());
        if (boss.state() == Cuelebre.State.STUCK && tick % 13 == 0) {
            minecraft.gameMode.attack(minecraft.player, boss);
            minecraft.player.swing(InteractionHand.MAIN_HAND);
        }
    }

    /** The same run; once the head is stuck, the camera is put beside the neck. */
    private static void besideTheNeck(Minecraft minecraft, Cuelebre boss, int tick) {
        Vec3 beside = boss.heap().add(3.5, 0, 7);
        if (boss.state() != Cuelebre.State.STUCK) {
            throughTheGap(minecraft, boss, tick);
        } else if (minecraft.player.position().distanceTo(beside) > 1) {
            stop(minecraft);
            command(minecraft, "tp @s " + beside.x + " " + beside.y + " " + beside.z);
        } else {
            look(minecraft, boss.heap().add(4, 1.2, 0));
        }
    }

    /** Robs the heap and backs away with no gap behind. */
    private static void caught(Minecraft minecraft, Cuelebre boss, int tick) {
        if (tick == 15) {
            rob(minecraft, boss);
        }
        look(minecraft, tick < 15 ? boss.heap().add(0, 1.2, 0) : boss.getEyePosition());
        minecraft.options.keyDown.setDown(tick > 18 && tick < 60);
    }

    private static void rob(Minecraft minecraft, Cuelebre boss) {
        Vec3 way = minecraft.player.position().subtract(boss.heap()).multiply(1, 0, 1).normalize();
        Vec3 gold = boss.heap().add(way.scale(1.4)).add(0, 1, 0);
        minecraft.gameMode.useItemOn(minecraft.player, InteractionHand.MAIN_HAND,
                new BlockHitResult(gold, Direction.UP, BlockPos.containing(gold.add(0, -0.5, 0)), false));
        minecraft.player.swing(InteractionHand.MAIN_HAND);
    }

    private static void look(Minecraft minecraft, Vec3 at) {
        minecraft.player.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, at);
    }

    private static void stop(Minecraft minecraft) {
        minecraft.options.keyUp.setDown(false);
        minecraft.options.keyDown.setDown(false);
        minecraft.options.keySprint.setDown(false);
    }

    private static void command(Minecraft minecraft, String command) {
        minecraft.player.connection.sendCommand(command);
    }

    private static void save(Minecraft minecraft, String take, int frame) {
        Path file = minecraft.gameDirectory.toPath().resolve("screenshots/cuelebre").resolve(take).resolve(String.format("%04d.png", frame));
        try (NativeImage image = Screenshot.takeScreenshot(minecraft.getMainRenderTarget())) {
            Files.createDirectories(file.getParent());
            image.writeToFile(file);
        } catch (IOException e) {
            Mitofus.LOGGER.error("Cuelebre recording: could not save {}", file, e);
        }
    }
}
