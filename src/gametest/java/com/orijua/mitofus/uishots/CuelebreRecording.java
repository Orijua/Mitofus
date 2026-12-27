package com.orijua.mitofus.uishots;

import com.mojang.blaze3d.platform.NativeImage;
import com.orijua.mitofus.Mitofus;
import com.orijua.mitofus.feature.mob.Cuelebre;
import net.minecraft.client.CameraType;
import net.minecraft.client.KeyMapping;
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

    /** The takes in the real cave need the structures of Mitofus. */
    static final boolean IN_THE_CAVE = ENABLED && (ONLY.isEmpty() || ONLY.contains("cave"));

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
            new Take("yawn", CameraType.FIRST_PERSON, 480, 600, 6, 6, (minecraft, boss, tick) -> look(minecraft, boss.getEyePosition())),
            new Take("hiss", CameraType.FIRST_PERSON, 0, 170, 6.8, 0, (minecraft, boss, tick) -> inPhase(minecraft, boss, tick, 0.6)),
            new Take("rubble", CameraType.FIRST_PERSON, 0, 290, 3.4, 0, CuelebreRecording::rubble),
            new Take("wings", CameraType.FIRST_PERSON, 0, 170, 6.3, 0, (minecraft, boss, tick) -> inPhase(minecraft, boss, tick, 0.3)),
            new Take("coils", CameraType.FIRST_PERSON, 0, 110, 5.2, 0, CuelebreRecording::strikeTheCoils),
            new Take("theft_in_phase_three", CameraType.FIRST_PERSON, 0, 260, 4.6, 0, CuelebreRecording::robWithoutRest),
            new Take("shot_answered", CameraType.FIRST_PERSON, 0, 150, 6.6, 6.6, CuelebreRecording::shootAndWait),
            new Take("shield_down", CameraType.FIRST_PERSON, 0, 170, 4.4, 4.4, CuelebreRecording::blockTheLunge),
            new Take("cave_hint", CameraType.FIRST_PERSON, 0, 380, 0, 14, CuelebreRecording::listen),
            new Take("cave_bounce", CameraType.FIRST_PERSON, 0, 110, 0.5, 16.5, CuelebreRecording::shootFromTooFar),
            new Take("cave_wakes", CameraType.FIRST_PERSON, 0, 200, 0, 22, CuelebreRecording::intoTheCave),
            new Take("cave_xana", CameraType.FIRST_PERSON, 0, 40, 0.5, -11, (minecraft, boss, tick) -> look(minecraft, boss.inLair(0.5, 1.0, -15.5))),
            new Take("cave_outside", CameraType.FIRST_PERSON, 0, 5, 14, 40, (minecraft, boss, tick) -> look(minecraft, boss.heap().add(0, 5, 0))),
            new Take("cave_ending", CameraType.FIRST_PERSON, 0, 340, 0, 7.2, CuelebreRecording::ending),
            new Take("cave_ending_from_the_east", CameraType.FIRST_PERSON, 0, 220, 7.2, 0, CuelebreRecording::ending),
            new Take("cave_reward", CameraType.FIRST_PERSON, 110, 260, 0, 5.2, CuelebreRecording::reward),
            new Take("cave_ending_from_the_west", CameraType.FIRST_PERSON, 0, 220, -7.2, 0, CuelebreRecording::ending));

    private static Cuelebre last;
    private static int setup;
    private static int take = -1;
    private static int tick;

    private CuelebreRecording() {
    }

    static void tick(Minecraft minecraft) {
        if (take >= TAKES.size()) {
            return; // the client is closing
        }
        if (setup < 100) {
            prepare(minecraft, setup++);
            return;
        }
        Cuelebre boss = null;
        for (var entity : minecraft.level.entitiesForRendering()) {
            boss = entity instanceof Cuelebre found ? found : boss;
        }
        if (boss == null && tick > 0) {
            boss = last; // gone at the end of its ending
        }
        last = boss;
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
        boolean cave = now.name().startsWith("cave");
        if (cave && tick >= -54 && tick < 0 && minecraft.screen != null) {
            return; // still loading the world
        }
        if (cave && tick == -60) {
            command(minecraft, "effect give @s minecraft:instant_health 1 10");
        } else if (cave && tick == -58) {
            command(minecraft, "execute in mitofus:mitofus run tp @s ~ ~ ~");
        } else if (cave && tick == -55) {
            command(minecraft, "mitofus goto cuelebre_cave");
            command(minecraft, "gamemode creative");
            // So that a second ending can follow the first: its day of rest is over.
            command(minecraft, "execute as @e[type=minecraft:marker,tag=mitofus.cuelebre_cave_stone] run data remove entity @s NeoForgeData.mitofus_rest_until");
            minecraft.options.setCameraType(now.camera());
        } else if (cave && tick == -30 && boss != null) {
            Vec3 from = boss.inLair(now.x(), 0, now.z());
            command(minecraft, "tp @s " + from.x + " " + (now.name().equals("cave_outside") ? "~" : from.y) + " " + from.z);
            command(minecraft, "gamemode survival");
        } else if (cave && tick == -31 && boss == null) {
            Mitofus.LOGGER.warn("Cuelebre recording: no boss in the cave yet");
            tick = -50;
        } else if (cave && tick < -20) {
            minecraft.options.setCameraType(now.camera());
        } else if (tick == -60) {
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

    /** Leaves it at {@code health} of its health at once, and faces it. */
    private static void inPhase(Minecraft minecraft, Cuelebre boss, int tick, double health) {
        if (tick == 5) {
            wound(minecraft, boss, health);
        }
        look(minecraft, boss.heap().add(0, 1.6, 0));
    }

    private static void wound(Minecraft minecraft, Cuelebre boss, double health) {
        var server = minecraft.getSingleplayerServer();
        server.execute(() -> {
            if (server.getLevel(minecraft.level.dimension()).getEntity(boss.getId()) instanceof Cuelebre real) {
                var player = server.getPlayerList().getPlayers().getFirst();
                real.wakeUp();
                real.setHealth((float) Math.max(1.0, real.getMaxHealth() * health));
                real.invulnerableTime = 0;
                real.hurt(real.damageSources().playerAttack(player), health == 0 ? 1000.0f : 0.1f);
            }
        });
    }

    /** Through the east gap in the second phase, and then in front of the rubble that closes it. */
    private static void rubble(Minecraft minecraft, Cuelebre boss, int tick) {
        if (tick == 5) {
            wound(minecraft, boss, 0.6);
        }
        throughTheGap(minecraft, boss, tick);
        if (tick > 200) {
            look(minecraft, boss.heap().add(8, 1.2, 0));
            minecraft.options.keyUp.setDown(tick > 215 && tick < 260);
        }
    }

    private static void intoTheCave(Minecraft minecraft, Cuelebre boss, int tick) {
        look(minecraft, boss.heap().add(0, 1.8, 0));
        minecraft.options.keyUp.setDown(minecraft.player.position().subtract(boss.heap()).horizontalDistance() > 8.5);
    }

    /** Near enough to wake it, and then still while the xana speaks from her pool. */
    private static void listen(Minecraft minecraft, Cuelebre boss, int tick) {
        look(minecraft, boss.inLair(0.5, 1.4, -15.5));
        minecraft.options.keyUp.setDown(minecraft.player.position().subtract(boss.heap()).horizontalDistance() > 9.5);
    }

    /** One arrow, drawn whole with the real keys, at {@code from}. */
    private static void drawBow(Minecraft minecraft, Cuelebre boss, int tick, int from, int ticks) {
        if (tick == 1) {
            command(minecraft, "item replace entity @s weapon.mainhand with minecraft:bow");
            command(minecraft, "item replace entity @s hotbar.8 with minecraft:arrow 16");
        } else if (tick == from) {
            KeyMapping.click(minecraft.options.keyUse.getKey());
        } else if (tick == ticks - 1) {
            command(minecraft, "item replace entity @s weapon.mainhand with minecraft:iron_sword");
        }
        minecraft.options.keyUse.setDown(tick >= from && tick < from + 24);
        minecraft.getToasts().clear();
        look(minecraft, boss.getBoundingBox().getCenter().add(0, 0.25, 0));
    }

    private static void shootAndWait(Minecraft minecraft, Cuelebre boss, int tick) {
        drawBow(minecraft, boss, tick, 15, 150);
    }

    /** From the mouth of the cave, awake. */
    private static void shootFromTooFar(Minecraft minecraft, Cuelebre boss, int tick) {
        if (tick == 1) {
            wound(minecraft, boss, 0.9);
        }
        drawBow(minecraft, boss, tick, 25, 110);
    }

    /** Robs the heap, backs away and holds a shield up for the lunge and after it. */
    private static void blockTheLunge(Minecraft minecraft, Cuelebre boss, int tick) {
        if (tick == 1) {
            command(minecraft, "item replace entity @s weapon.offhand with minecraft:shield");
        } else if (tick == 15) {
            rob(minecraft, boss);
        } else if (tick == 30) {
            KeyMapping.click(minecraft.options.keyUse.getKey());
        } else if (tick == 169) {
            command(minecraft, "item replace entity @s weapon.offhand with minecraft:air");
        }
        minecraft.options.keyUse.setDown(tick >= 30 && tick < 150);
        minecraft.options.keyDown.setDown(tick > 18 && tick < 40);
        look(minecraft, boss.getEyePosition());
    }

    /** Beaten awake: the whole ending from one place, and the notices once it is over. */
    private static void ending(Minecraft minecraft, Cuelebre boss, int tick) {
        if (tick == 1) {
            wound(minecraft, boss, 0.9);
        } else if (tick == 30) {
            wound(minecraft, boss, 0);
        }
        look(minecraft, boss.heap().add(0, 1.7, 0));
    }

    /** Robs the heap and backs away with no gap behind. */
    private static void caught(Minecraft minecraft, Cuelebre boss, int tick) {
        if (tick == 15) {
            rob(minecraft, boss);
        }
        look(minecraft, tick < 15 ? boss.heap().add(0, 1.2, 0) : boss.getEyePosition());
        minecraft.options.keyDown.setDown(tick > 18 && tick < 60);
    }

    /** Real clicks at whatever the crosshair finds: the coils in front of the heap. */
    private static void strikeTheCoils(Minecraft minecraft, Cuelebre boss, int tick) {
        look(minecraft, boss.heap().add(3.2, 0.6, 0));
        if (tick >= 15 && tick % 16 == 0) {
            KeyMapping.click(minecraft.options.keyAttack.getKey());
            Mitofus.LOGGER.info("Cuelebre recording: strikes {} with {} health left", minecraft.crosshairPickEntity, boss.getHealth());
        }
    }

    /** Real clicks on the gold ten times a second, in the third phase. */
    private static void robWithoutRest(Minecraft minecraft, Cuelebre boss, int tick) {
        if (tick == 5) {
            wound(minecraft, boss, 0.3);
        }
        look(minecraft, boss.heap().add(0, 1.3, 0));
        if (tick >= 20 && tick % 2 == 0) {
            KeyMapping.click(minecraft.options.keyUse.getKey());
        }
        // Back to the gold after each push.
        minecraft.options.keyUp.setDown(boss.state() != Cuelebre.State.BEAT && minecraft.player.position().subtract(boss.heap()).horizontalDistance() > 4.4);
    }

    /** The reward on the heap, and picking it up. */
    private static void reward(Minecraft minecraft, Cuelebre boss, int tick) {
        ending(minecraft, boss, tick);
        look(minecraft, boss.heap().add(0, 2.0, 0));
        minecraft.options.keyUp.setDown(tick > 190);
        minecraft.options.keyJump.setDown(tick > 190);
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
        minecraft.options.keyJump.setDown(false);
        minecraft.options.keySprint.setDown(false);
        minecraft.options.keyUse.setDown(false);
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
