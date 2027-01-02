package com.orijua.mitofus.gametest;

import com.orijua.mitofus.Mitofus;
import com.orijua.mitofus.core.registry.ModAttachments;
import com.orijua.mitofus.feature.equipment.ItemRating;
import com.orijua.mitofus.feature.progression.ClassService;
import com.orijua.mitofus.feature.skill.SkillService;
import com.orijua.mitofus.feature.skill.SkillSlotCue;
import com.orijua.mitofus.feature.skill.SkillSlotCue.Kind;
import com.orijua.mitofus.feature.talent.SkillVariants;
import com.orijua.mitofus.feature.talent.TalentEffects;
import com.orijua.mitofus.feature.talent.TalentService;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** The cue of a skill slot says the same as the cast: the drop shows exactly when the server refuses it for mana. */
@GameTestHolder(Mitofus.MODID)
@PrefixGameTestTemplate(false)
public final class SkillSlotCueTests {
    private static final ResourceLocation HEAVY = Mitofus.id("heavy_strike");

    private SkillSlotCueTests() {
    }

    private static Kind cue(ServerPlayer player, ResourceLocation skill) {
        return SkillSlotCue.of(player, skill, true, true).kind();
    }

    /** Just under {@code cost} the drop shows and the cast is refused; at {@code cost} it casts and the seconds show. */
    private static void matchesTheCast(GameTestHelper helper, ServerPlayer player, ResourceLocation skill, int slot, float cost) {
        player.setData(ModAttachments.MANA, Math.nextDown(cost));
        helper.assertTrue(cue(player, skill) == Kind.LOW_MANA, "the drop shows just under " + cost);
        SkillService.Result refused = SkillService.use(player, slot);
        helper.assertTrue(refused == SkillService.Result.NO_MANA, "and the cast is refused for mana, got " + refused);

        player.setData(ModAttachments.MANA, cost);
        helper.assertTrue(cue(player, skill) == Kind.NONE, "no drop with exactly " + cost);
        SkillService.Result cast = SkillService.use(player, slot);
        helper.assertTrue(cast == SkillService.Result.SUCCESS, "and it casts, got " + cast);
        helper.assertTrue(cue(player, skill) == Kind.SECONDS, "then the cooldown wins over the spent mana");
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void dropMatchesTheCastWithTalentsAndAVariant(GameTestHelper helper) {
        ServerPlayer player = TestSupport.armedPlayer(helper);
        ClassService.chooseClass(player, 0, Mitofus.id("swordsman"));
        ClassService.setClassLevel(player, 0, 20);
        for (String node : new String[]{"sharp_edge", "heavy_strike_1", "heavy_strike_2", "sweeping_strike", "blade_mastery_1", "efficient_blows"}) {
            TalentService.buy(player, 0, Mitofus.id(node));
        }
        helper.assertTrue(SkillVariants.active(player, HEAVY).isPresent(), "a variant is in use");
        SkillService.learn(player, HEAVY);
        SkillService.assign(player, 0, java.util.Optional.of(HEAVY));
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.IRON_SWORD));
        float plain = SkillService.definition(player, HEAVY).orElseThrow().manaCost();
        float cost = TalentEffects.tuning(player, HEAVY).mana(plain);
        helper.assertTrue(cost < plain, "a talent makes it cheaper: " + cost);
        matchesTheCast(helper, player, HEAVY, 0, cost);
        helper.succeed();
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void dropMatchesTheCastOfAWeaponSkill(GameTestHelper helper) {
        ServerPlayer player = TestSupport.fakePlayer(helper);
        TestSupport.heir(player);
        GuadaleteTests.hold(player, GuadaleteTests.forgedGuadalete(helper, player, ItemRating.LEGENDARY));
        GuadaleteTests.meetRequirements(player);
        ResourceLocation skill = SkillService.weaponSkill(player.getMainHandItem()).orElseThrow();
        float cost = TalentEffects.tuning(player, skill).mana(SkillService.definition(player, skill).orElseThrow().manaCost());
        matchesTheCast(helper, player, skill, SkillService.WEAPON_SLOT, cost);
        helper.succeed();
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void pausedAndUnknownSkillsShowNothing(GameTestHelper helper) {
        ServerPlayer player = TestSupport.fakePlayer(helper);
        long now = player.level().getGameTime();
        player.setData(ModAttachments.MANA, 0f);
        helper.assertTrue(cue(player, Mitofus.id("no_such_skill")) == Kind.NONE, "a skill that is not defined");
        SkillService.learn(player, HEAVY);
        helper.assertTrue(cue(player, HEAVY) == Kind.LOW_MANA, "a known skill without mana");
        player.setData(ModAttachments.PLAYER_SKILLS, SkillService.get(player).withCooldown(HEAVY, now + 100).pauseCooldown(HEAVY, now));
        helper.assertTrue(cue(player, HEAVY) == Kind.NONE, "a paused cooldown");
        player.setData(ModAttachments.PLAYER_SKILLS, SkillService.get(player).resumeCooldown(HEAVY, now));
        helper.assertTrue(cue(player, HEAVY) == Kind.SECONDS, "it counts again once resumed");
        helper.succeed();
    }
}
