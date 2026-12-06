package com.orijua.mitofus.gametest;

import com.orijua.mitofus.Mitofus;
import com.orijua.mitofus.core.config.SkillBalance;
import com.orijua.mitofus.core.registry.ModAttachments;
import com.orijua.mitofus.feature.form.FormService;
import com.orijua.mitofus.feature.skill.PlayerSkills;
import com.orijua.mitofus.feature.skill.SkillMastery;
import com.orijua.mitofus.feature.skill.SkillService;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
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

/**
 * Ability XP pilot: a useful Flame Slash cast gives exactly one mastery use of Flame Slash, apart from Ember Blade's form XP.
 * Casts go through the real {@link SkillService#use} path.
 */
@GameTestHolder(Mitofus.MODID)
@PrefixGameTestTemplate(false)
public final class FlameSlashMasteryTests {
    private static final ResourceLocation EMBER_BLADE = Mitofus.id("ember_blade");
    private static final ResourceLocation FLAME_SLASH = Mitofus.id("flame_slash");

    private FlameSlashMasteryTests() {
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

    private static int uses(ServerPlayer player) {
        return player.getData(ModAttachments.SKILL_MASTERY).uses(FLAME_SLASH);
    }

    private static int formXp(ServerPlayer player) {
        return FormService.forms(player).xpOf(EMBER_BLADE);
    }

    /** Casts Flame Slash from its bar slot with its cooldown and the pause between skills cleared, so the cast always goes off. */
    private static void cast(GameTestHelper helper, ServerPlayer player) {
        PlayerSkills skills = SkillService.get(player);
        int slot = -1;
        for (int i = 0; i < skills.slots().size(); i++) {
            if (skills.slots().get(i).equals(Optional.of(FLAME_SLASH))) {
                slot = i;
            }
        }
        if (slot < 0) {
            throw new GameTestAssertException("Flame Slash is not on the bar");
        }
        player.setData(ModAttachments.PLAYER_SKILLS, skills.withCooldown(FLAME_SLASH, player.level().getGameTime()));
        int bar = slot;
        SkillService.Result[] result = new SkillService.Result[1];
        SkillBalance.withOverride(new SkillBalance(0), () -> result[0] = SkillService.use(player, bar));
        helper.assertTrue(result[0] == SkillService.Result.SUCCESS, "the cast goes off: " + result[0]);
    }

    /** A still zombie in front of the caster, inside Flame Slash's cone and range. */
    private static Zombie target(GameTestHelper helper, double x) {
        Zombie zombie = helper.spawn(EntityType.ZOMBIE, new Vec3(x, 1, 2.5));
        zombie.setNoAi(true);
        return zombie;
    }

    @GameTest(template = TestSupport.EMPTY, timeoutTicks = 200)
    public static void aCastIntoTheAirGivesNoMasteryAndAMultiHitCastGivesExactlyOne(GameTestHelper helper) {
        ServerPlayer player = duelist(helper);
        cast(helper, player);
        helper.assertTrue(uses(player) == 0, "a cast into the air is no use: " + uses(player));
        helper.assertTrue(formXp(player) == 0, "nor form XP");

        Zombie left = target(helper, 0.1);
        Zombie right = target(helper, 0.9);
        cast(helper, player);
        helper.assertTrue(left.getHealth() < left.getMaxHealth() && right.getHealth() < right.getMaxHealth(), "both enemies are hit");
        helper.assertTrue(uses(player) == 1, "two enemies in one cast are one use: " + uses(player));
        helper.assertTrue(formXp(player) == 2, "and form XP keeps its own single credit: " + formXp(player));
        helper.assertTrue(player.getData(ModAttachments.SKILL_MASTERY).uses().keySet().equals(java.util.Set.of(FLAME_SLASH)),
                "only Flame Slash grows");

        var burning = BuiltInRegistries.MOB_EFFECT.getHolder(Mitofus.id("burning")).orElseThrow();
        helper.assertTrue(left.hasEffect(burning) && right.hasEffect(burning), "both burn");
        float burnedFrom = left.getHealth();
        helper.runAfterDelay(45, () -> {
            helper.assertTrue(left.getHealth() < burnedFrom, "the burning ticked");
            helper.assertTrue(uses(player) == 1, "burning ticks add no use: " + uses(player));
            helper.assertTrue(formXp(player) == 2, "nor form XP");
            helper.succeed();
        });
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void aCastWhoseEveryHitIsRejectedGivesNoMastery(GameTestHelper helper) {
        ServerPlayer player = duelist(helper);
        Zombie shielded = target(helper, 0.5);
        shielded.setInvulnerable(true);
        cast(helper, player);
        helper.assertTrue(shielded.getHealth() == shielded.getMaxHealth(), "the hit is rejected");
        helper.assertTrue(uses(player) == 0, "a cast with no useful damage is no use: " + uses(player));
        helper.assertTrue(formXp(player) == 0, "nor form XP");
        helper.succeed();
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void masteryIsKeptWhenEmberBladeIsTakenOffAndThroughASaveLoad(GameTestHelper helper) {
        ServerPlayer player = duelist(helper);
        Zombie first = target(helper, 0.5);
        cast(helper, player);
        helper.assertTrue(uses(player) == 1, "one use");
        first.discard();

        FormService.forceUnequip(player);
        helper.assertFalse(SkillService.get(player).knows(FLAME_SLASH), "access is lost");
        helper.assertTrue(uses(player) == 1, "the mastery stays while the form is off");
        helper.assertTrue(FormService.forceEquip(player, EMBER_BLADE), "Ember Blade is worn again");
        helper.assertTrue(uses(player) == 1, "and is there when it comes back");

        // A save-load round trip through the attachment codec (not a real client reconnect).
        var saved = SkillMastery.CODEC.encodeStart(NbtOps.INSTANCE, player.getData(ModAttachments.SKILL_MASTERY)).getOrThrow();
        player.setData(ModAttachments.SKILL_MASTERY, SkillMastery.EMPTY);
        player.setData(ModAttachments.SKILL_MASTERY, SkillMastery.CODEC.parse(NbtOps.INSTANCE, saved).getOrThrow());
        helper.assertTrue(uses(player) == 1, "the use is loaded back under the same id");

        target(helper, 0.5);
        cast(helper, player);
        helper.assertTrue(uses(player) == 2, "and keeps growing from there: " + uses(player));
        helper.succeed();
    }
}
