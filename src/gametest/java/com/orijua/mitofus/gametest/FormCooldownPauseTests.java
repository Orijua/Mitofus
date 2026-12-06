package com.orijua.mitofus.gametest;

import com.orijua.mitofus.Mitofus;
import com.orijua.mitofus.core.config.SkillBalance;
import com.orijua.mitofus.core.registry.ModAttachments;
import com.orijua.mitofus.feature.form.FormService;
import com.orijua.mitofus.feature.skill.PlayerSkills;
import com.orijua.mitofus.feature.skill.SkillService;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.NbtOps;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.Optional;

/** A form skill's cooldown freezes while the player has no access to it and resumes with the same time left. */
@GameTestHolder(Mitofus.MODID)
@PrefixGameTestTemplate(false)
public final class FormCooldownPauseTests {
    private static final ResourceLocation EMBER_BLADE = Mitofus.id("ember_blade");
    private static final ResourceLocation FLAME_SLASH = Mitofus.id("flame_slash");
    /** Five seconds. */
    private static final long LEFT = 100;

    private FormCooldownPauseTests() {
    }

    /** An Arcane Duelist wearing Ember Blade, with a sword, plenty of mana and Flame Slash on the bar. */
    private static ServerPlayer duelist(GameTestHelper helper) {
        ServerPlayer player = TestSupport.arcaneDuelist(helper, true);
        helper.assertTrue(FormService.equip(player, EMBER_BLADE) == FormService.Result.OK, "Ember Blade is worn");
        helper.assertTrue(SkillService.get(player).knows(FLAME_SLASH), "Flame Slash is learned");
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.IRON_SWORD));
        player.setData(ModAttachments.MANA, 1000f);
        return player;
    }

    private static long now(ServerPlayer player) {
        return player.level().getGameTime();
    }

    private static long remaining(ServerPlayer player) {
        return SkillService.get(player).cooldownRemaining(FLAME_SLASH, now(player));
    }

    private static int barSlot(GameTestHelper helper, ServerPlayer player) {
        PlayerSkills skills = SkillService.get(player);
        for (int i = 0; i < skills.slots().size(); i++) {
            if (skills.slots().get(i).equals(Optional.of(FLAME_SLASH))) {
                return i;
            }
        }
        throw new net.minecraft.gametest.framework.GameTestAssertException("Flame Slash is not on the bar");
    }

    /** Casts Flame Slash from its bar slot with no pause between skills, so only its own cooldown can refuse it. */
    private static SkillService.Result cast(GameTestHelper helper, ServerPlayer player) {
        int slot = barSlot(helper, player);
        SkillService.Result[] result = new SkillService.Result[1];
        SkillBalance.withOverride(new SkillBalance(0), () -> result[0] = SkillService.use(player, slot));
        return result[0];
    }

    private static void startCooldown(ServerPlayer player, long ticks) {
        player.setData(ModAttachments.PLAYER_SKILLS, SkillService.get(player).withCooldown(FLAME_SLASH, now(player) + ticks));
    }

    @GameTest(template = TestSupport.EMPTY, timeoutTicks = 400)
    public static void losingAccessFreezesTheCooldownAndRegainingItResumesTheSameTime(GameTestHelper helper) {
        ServerPlayer player = duelist(helper);
        Zombie target = helper.spawn(EntityType.ZOMBIE, new Vec3(0.5, 1, 2.5));
        target.setNoAi(true);
        startCooldown(player, LEFT);
        FormService.forceUnequip(player);
        helper.assertFalse(SkillService.get(player).knows(FLAME_SLASH), "access is lost");
        helper.assertTrue(SkillService.get(player).pausedCooldowns().get(FLAME_SLASH) == LEFT, "five seconds are kept aside");
        // Wait longer than the original five seconds.
        helper.runAfterDelay(LEFT + 40, () -> {
            helper.assertTrue(FormService.forceEquip(player, EMBER_BLADE), "access is back");
            helper.assertTrue(remaining(player) == LEFT, "still five seconds left: " + remaining(player));
            helper.assertTrue(SkillService.get(player).pausedCooldowns().isEmpty(), "nothing stays paused");
            helper.assertTrue(cast(helper, player) == SkillService.Result.ON_COOLDOWN, "an early cast is refused");
            helper.runAfterDelay(LEFT / 2, () -> {
                helper.assertTrue(remaining(player) > 0 && remaining(player) < LEFT, "the cooldown runs again: " + remaining(player));
                helper.assertTrue(cast(helper, player) == SkillService.Result.ON_COOLDOWN, "still refused halfway");
                helper.runAfterDelay(LEFT, () -> {
                    helper.assertTrue(remaining(player) == 0, "the time has elapsed");
                    helper.assertTrue(cast(helper, player) == SkillService.Result.SUCCESS, "the cast is allowed");
                    helper.succeed();
                });
            });
        });
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void anExpiredOrAbsentCooldownDoesNotBecomeActive(GameTestHelper helper) {
        ServerPlayer player = duelist(helper);
        FormService.forceUnequip(player);
        FormService.forceEquip(player, EMBER_BLADE);
        helper.assertTrue(remaining(player) == 0 && SkillService.get(player).pausedCooldowns().isEmpty(), "no cooldown appears from nothing");
        startCooldown(player, 10);
        helper.runAfterDelay(20, () -> {
            FormService.forceUnequip(player);
            helper.assertTrue(SkillService.get(player).pausedCooldowns().isEmpty(), "an expired cooldown is not paused");
            FormService.forceEquip(player, EMBER_BLADE);
            helper.assertTrue(remaining(player) == 0, "and does not come back");
            helper.succeed();
        });
    }

    @GameTest(template = TestSupport.EMPTY, timeoutTicks = 200)
    public static void aPausedCooldownSurvivesAReconnect(GameTestHelper helper) {
        ServerPlayer player = duelist(helper);
        startCooldown(player, LEFT);
        FormService.forceUnequip(player);
        // A reconnect saves and loads the attachment through its codec.
        var saved = PlayerSkills.CODEC.encodeStart(NbtOps.INSTANCE, SkillService.get(player)).getOrThrow();
        player.setData(ModAttachments.PLAYER_SKILLS, PlayerSkills.EMPTY);
        player.setData(ModAttachments.PLAYER_SKILLS, PlayerSkills.CODEC.parse(NbtOps.INSTANCE, saved).getOrThrow());
        helper.assertTrue(SkillService.get(player).pausedCooldowns().get(FLAME_SLASH) == LEFT, "the paused time is loaded back");
        helper.runAfterDelay(LEFT + 20, () -> {
            FormService.forceEquip(player, EMBER_BLADE);
            helper.assertTrue(remaining(player) == LEFT, "five seconds left after the reconnect: " + remaining(player));
            helper.succeed();
        });
    }

    @GameTest(template = TestSupport.EMPTY, timeoutTicks = 200)
    public static void takingAnAccessibleSkillOffTheBarKeepsItsCooldownRunning(GameTestHelper helper) {
        ServerPlayer player = duelist(helper);
        int slot = barSlot(helper, player);
        startCooldown(player, LEFT);
        long until = now(player) + LEFT;
        SkillService.assign(player, slot, Optional.empty());
        helper.assertTrue(SkillService.get(player).knows(FLAME_SLASH), "still accessible");
        helper.assertTrue(SkillService.get(player).pausedCooldowns().isEmpty(), "nothing is paused");
        helper.runAfterDelay(40, () -> {
            helper.assertTrue(remaining(player) == until - now(player) && remaining(player) < LEFT, "the cooldown kept running");
            SkillService.assign(player, slot, Optional.of(FLAME_SLASH));
            helper.assertTrue(SkillService.get(player).cooldownUntil().get(FLAME_SLASH) == until, "the same deadline back on the bar");
            helper.assertTrue(cast(helper, player) == SkillService.Result.ON_COOLDOWN, "still refused before it");
            helper.succeed();
        });
    }
}
