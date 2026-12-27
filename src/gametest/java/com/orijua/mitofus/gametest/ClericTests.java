package com.orijua.mitofus.gametest;

import com.orijua.mitofus.Mitofus;
import com.orijua.mitofus.core.config.SkillBalance;
import com.orijua.mitofus.core.registry.Definitions;
import com.orijua.mitofus.core.registry.ModAttachments;
import com.orijua.mitofus.core.registry.ModDatapackRegistries;
import com.orijua.mitofus.core.registry.ModEffects;
import com.orijua.mitofus.core.save.SaveMigrations;
import com.orijua.mitofus.feature.progression.ClassGrade;
import com.orijua.mitofus.feature.progression.ClassService;
import com.orijua.mitofus.feature.progression.ClassSlot;
import com.orijua.mitofus.feature.progression.PlayerClasses;
import com.orijua.mitofus.feature.progression.PlayerStats;
import com.orijua.mitofus.feature.skill.CounterWindow;
import com.orijua.mitofus.feature.skill.SkillService;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;
import net.neoforged.fml.util.ObfuscationReflectionHelper;
import net.neoforged.neoforge.common.CommonHooks;
import net.neoforged.neoforge.common.damagesource.DamageContainer;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.List;
import java.util.Optional;

/** The four main branches: the cleric's kit, its trios and what happens to a save that held a retired branch. */
@GameTestHolder(Mitofus.MODID)
@PrefixGameTestTemplate(false)
public final class ClericTests {
    private static final ResourceLocation CLERIC = Mitofus.id("cleric");
    private static final ResourceLocation SWORD = Mitofus.id("swordsman");
    private static final ResourceLocation HEALING_LIGHT = Mitofus.id("healing_light");
    private static final ResourceLocation SHIELD_BASH = Mitofus.id("shield_bash");
    private static final ResourceLocation WAR_CRY = Mitofus.id("war_cry");

    private ClericTests() {
    }

    private static ServerPlayer cleric(GameTestHelper helper) {
        return cleric(helper, TestSupport.armedPlayer(helper));
    }

    static ServerPlayer cleric(GameTestHelper helper, ServerPlayer player) {
        helper.assertTrue(ClassService.chooseClass(player, 0, CLERIC), "the cleric can be chosen");
        player.setData(ModAttachments.MANA, 1000f);
        return player;
    }

    static SkillService.Result cast(ServerPlayer player, int slot) {
        SkillService.Result[] result = new SkillService.Result[1];
        SkillBalance.withOverride(new SkillBalance(0), () -> result[0] = SkillService.use(player, slot));
        return result[0];
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void onlyTheFourMainBranchesShip(GameTestHelper helper) {
        var level = helper.getLevel();
        for (String id : List.of("swordsman", "archer", "cleric", "mage")) {
            helper.assertTrue(Definitions.get(level, ModDatapackRegistries.PLAYER_CLASS, Mitofus.id(id)).isPresent(), id + " ships");
        }
        for (String id : List.of("spearman", "squire", "necromancer")) {
            helper.assertTrue(Definitions.get(level, ModDatapackRegistries.PLAYER_CLASS, Mitofus.id(id)).isEmpty(), id + " is retired");
        }
        for (String trio : List.of("arcane_duelist", "paladin", "marchwarden", "augur")) {
            helper.assertTrue(Definitions.get(level, ModDatapackRegistries.COMBINATION, Mitofus.id(trio))
                    .filter(c -> c.branches().size() == 3).isPresent(), trio + " is a written trio");
        }
        helper.succeed();
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void theClericStartsWithItsHealAndItsBash(GameTestHelper helper) {
        ServerPlayer player = cleric(helper);
        helper.assertTrue(SkillService.get(player).knows(HEALING_LIGHT), "Healing Light is learned");
        helper.assertTrue(SkillService.get(player).knows(SHIELD_BASH), "Shield Bash is learned");
        helper.succeed();
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void healingLightHealsTheCaster(GameTestHelper helper) {
        ServerPlayer player = cleric(helper);
        SkillService.assign(player, 0, Optional.of(HEALING_LIGHT));
        player.setHealth(6f);
        helper.assertTrue(cast(player, 0) == SkillService.Result.SUCCESS, "it casts");
        helper.assertTrue(player.getHealth() > 6f, "health came back: " + player.getHealth());
        helper.assertTrue(player.hasEffect(MobEffects.REGENERATION), "and keeps coming back for a while");
        helper.succeed();
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void shieldBashAnswersABlockedBlowWithTheMace(GameTestHelper helper) {
        ServerPlayer player = cleric(helper);
        try {
            SkillService.assign(player, 0, Optional.of(SHIELD_BASH));
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.MACE));
            player.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(Items.SHIELD));
            Zombie attacker = helper.spawn(EntityType.ZOMBIE, new Vec3(0.5, 1, 2.0));
            attacker.setNoAi(true);
            helper.assertTrue(cast(player, 0) == SkillService.Result.CONDITION_UNMET, "no block, no bash");

            player.startUsingItem(InteractionHand.OFF_HAND);
            // A shield blocks only after 5 ticks raised; the server counts them down each tick, which a fake player does not do.
            int raised = player.getUseItem().getUseDuration(player) - 10;
            ObfuscationReflectionHelper.setPrivateValue(LivingEntity.class, player, raised, "useItemRemaining");
            DamageSource blow = player.damageSources().mobAttack(attacker);
            helper.assertTrue(CommonHooks.onDamageBlock(player, new DamageContainer(blow, 3f), player.isDamageSourceBlocked(blow)).getBlocked(),
                    "the shield stopped the blow");
            helper.assertTrue(CounterWindow.attacker(player).filter(attacker::equals).isPresent(), "the block opened the bash");
            player.stopUsingItem();

            helper.assertTrue(cast(player, 0) == SkillService.Result.SUCCESS, "the bash answers the block");
            helper.assertTrue(attacker.getHealth() < attacker.getMaxHealth(), "the attacker is struck");
            helper.assertTrue(attacker.hasEffect(ModEffects.SLOWED), "and slowed");
            helper.succeed();
        } finally {
            CounterWindow.close(player);
        }
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void aRetiredBranchFreesItsSlotToChooseAgain(GameTestHelper helper) {
        ServerPlayer player = TestSupport.fakePlayer(helper);
        player.setData(ModAttachments.PLAYER_STATS.get(), PlayerStats.DEFAULT.withProgress(25, 0, 0));
        ClassSlot sword = new ClassSlot(0, SWORD, 30, 5, ClassGrade.ADEPT);
        ClassSlot squire = new ClassSlot(1, Mitofus.id("squire"), 22, 0, ClassGrade.APPRENTICE);
        ClassSlot sleepingNecromancer = new ClassSlot(1, Mitofus.id("necromancer"), 9, 0, ClassGrade.APPRENTICE);
        player.setData(ModAttachments.PLAYER_CLASSES, new PlayerClasses(List.of(sword, squire), Optional.empty(),
                List.of(sleepingNecromancer), List.of(1), false));
        SkillService.learn(player, WAR_CRY);
        player.setData(ModAttachments.SAVE_VERSION.get(), 5);

        SaveMigrations.upgrade(player);

        PlayerClasses after = ClassService.classes(player);
        helper.assertTrue(after.slot(0).filter(sword::equals).isPresent(), "the swordsman is kept as it was");
        helper.assertTrue(after.slot(1).isEmpty(), "the squire's slot is free");
        helper.assertTrue(after.dormantBranches().isEmpty(), "the sleeping necromancer is gone");
        helper.assertFalse(after.freeChangeUsed(1), "the freed slot's change is free again");
        helper.assertFalse(SkillService.get(player).knows(WAR_CRY), "the squire's War Cry is forgotten");
        helper.assertValueEqual(player.getData(ModAttachments.SAVE_VERSION.get()), SaveMigrations.CURRENT, "stamped");
        helper.assertTrue(ClassService.chooseClass(player, 1, CLERIC), "a new branch can be chosen in the freed slot");
        helper.succeed();
    }
}
