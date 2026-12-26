package com.orijua.mitofus.gametest;

import com.orijua.mitofus.Mitofus;
import com.orijua.mitofus.core.config.SkillBalance;
import com.orijua.mitofus.core.registry.ModAttachments;
import com.orijua.mitofus.feature.effect.AreaBuffEffect;
import com.orijua.mitofus.feature.progression.ClassGrade;
import com.orijua.mitofus.feature.progression.ClassService;
import com.orijua.mitofus.feature.skill.SkillService;
import com.orijua.mitofus.feature.talent.TalentDefinition;
import com.orijua.mitofus.feature.talent.TalentRules;
import com.orijua.mitofus.feature.talent.TalentService;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

/** The two-path talent trees of the archer, cleric and mage, and the skills their nodes teach. */
@GameTestHolder(Mitofus.MODID)
@PrefixGameTestTemplate(false)
public final class BranchTreeTests {
    private static final List<String> CLASSES = List.of("archer", "cleric", "mage");

    private BranchTreeTests() {
    }

    private static List<Map.Entry<ResourceLocation, TalentDefinition>> nodes(GameTestHelper helper, String branchClass) {
        return TalentService.all(helper.getLevel()).entrySet().stream()
                .filter(entry -> entry.getValue().playerClass().equals(Mitofus.id(branchClass))).toList();
    }

    /** A player whose first slot holds {@code branchClass} at a high level and grade Adept, with plenty of mana. */
    private static ServerPlayer holder(GameTestHelper helper, String branchClass) {
        ServerPlayer player = TestSupport.armedPlayer(helper);
        helper.assertTrue(ClassService.chooseClass(player, 0, Mitofus.id(branchClass)), branchClass + " is chosen");
        ClassService.setClassLevel(player, 0, 100);
        var classes = ClassService.classes(player);
        player.setData(ModAttachments.PLAYER_CLASSES, classes.withSlot(classes.slot(0).orElseThrow().withGrade(ClassGrade.ADEPT)));
        player.setData(ModAttachments.MANA, 1000f);
        return player;
    }

    private static SkillService.Result cast(ServerPlayer player, ResourceLocation skill) {
        SkillService.learn(player, skill);
        SkillService.assign(player, 0, Optional.of(skill));
        SkillService.Result[] result = new SkillService.Result[1];
        SkillBalance.withOverride(new SkillBalance(0), () -> result[0] = SkillService.use(player, 0));
        return result[0];
    }

    private static Zombie still(GameTestHelper helper, double x, double z) {
        Zombie zombie = helper.spawn(EntityType.ZOMBIE, new Vec3(x, 1, z));
        zombie.setNoAi(true);
        return zombie;
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void eachNewTreeHasARootAndTwoPathsOfTen(GameTestHelper helper) {
        for (String branchClass : CLASSES) {
            var nodes = nodes(helper, branchClass);
            helper.assertTrue(nodes.size() == 21, branchClass + " has 21 nodes: " + nodes.size());
            Map<String, Long> perPath = nodes.stream().collect(Collectors.groupingBy(entry -> entry.getValue().branch(), Collectors.counting()));
            helper.assertTrue(perPath.get("root") == 1 && perPath.size() == 3 && perPath.values().stream().filter(n -> n == 10).count() == 2,
                    branchClass + " has one root and two paths of ten: " + perPath);
            helper.assertTrue(nodes.stream().noneMatch(entry -> entry.getValue().effects().stream()
                    .anyMatch(effect -> effect instanceof com.orijua.mitofus.feature.talent.StatTalentEffect)), branchClass + " has no primary-stat filler");
        }
        helper.succeed();
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void everyNodeCanBeBoughtAlongItsPath(GameTestHelper helper) {
        for (String branchClass : CLASSES) {
            ServerPlayer player = holder(helper, branchClass);
            Set<ResourceLocation> left = nodes(helper, branchClass).stream().filter(entry -> !entry.getValue().isRoot())
                    .map(Map.Entry::getKey).collect(Collectors.toSet());
            // Buy whatever is buyable until nothing is left: a node that can never be reached would stay.
            boolean progress = true;
            while (!left.isEmpty() && progress) {
                progress = left.removeIf(node -> TalentService.buy(player, 0, node) == TalentRules.Buy.OK);
            }
            helper.assertTrue(left.isEmpty(), branchClass + " nodes that could not be bought: " + left);
        }
        helper.succeed();
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void theArcherStartsWithAimedShotWhichShootsAnArrow(GameTestHelper helper) {
        ServerPlayer player = holder(helper, "archer");
        helper.assertTrue(SkillService.get(player).knows(Mitofus.id("aimed_shot")), "Aimed Shot is learned");
        helper.assertTrue(cast(player, Mitofus.id("aimed_shot")) == SkillService.Result.WRONG_ITEM, "no bow, no shot");
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.BOW));
        helper.assertTrue(cast(player, Mitofus.id("aimed_shot")) == SkillService.Result.SUCCESS, "with a bow it shoots");
        AABB around = new AABB(player.blockPosition()).inflate(8);
        helper.assertTrue(!helper.getLevel().getEntitiesOfClass(Arrow.class, around, arrow -> arrow.getOwner() == player).isEmpty(), "an arrow flies");
        helper.succeed();
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void leapBackThrowsTheCasterAwayFromWhereItLooks(GameTestHelper helper) {
        ServerPlayer player = holder(helper, "archer");
        player.setYRot(0); // looking towards +Z
        Zombie front = still(helper, 0.5, 2.5);
        helper.assertTrue(cast(player, Mitofus.id("leap_back")) == SkillService.Result.SUCCESS, "it casts");
        helper.assertTrue(player.getDeltaMovement().z < 0 && player.getDeltaMovement().y > 0, "thrown back and up: " + player.getDeltaMovement());
        helper.assertTrue(front.hasEffect(com.orijua.mitofus.core.registry.ModEffects.SLOWED), "the enemy in front is slowed");
        helper.succeed();
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void renewalReachesTheCasterAndANearbyPlayer(GameTestHelper helper) {
        ServerPlayer player = holder(helper, "cleric");
        ServerPlayer friend = TestSupport.fakePlayer(helper);
        friend.setPos(player.getX() + 2, player.getY(), player.getZ());
        ServerPlayer far = TestSupport.fakePlayer(helper);
        far.setPos(player.getX() + 20, player.getY(), player.getZ());
        helper.assertTrue(cast(player, Mitofus.id("renewal")) == SkillService.Result.SUCCESS, "it casts");
        helper.assertTrue(player.hasEffect(MobEffects.REGENERATION), "the caster regenerates");
        // Fake players are not in the level's player list, so the choice of receivers is checked on its own.
        AreaBuffEffect renewal = new AreaBuffEffect(6, List.of(new MobEffectInstance(MobEffects.REGENERATION, 160, 1)), 0, Optional.empty());
        helper.assertValueEqual(renewal.receivers(player, List.of(friend, far)), List.<net.minecraft.world.entity.LivingEntity>of(player, friend),
                "the caster and the nearby player, not the one far away");
        helper.succeed();
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void tideLanceHitsTheLineAheadOnly(GameTestHelper helper) {
        ServerPlayer player = holder(helper, "mage");
        player.setYRot(0);
        Zombie ahead = still(helper, 0.5, 2.5);
        Zombie aside = still(helper, 2.5, 0.5);
        player.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, ahead.getBoundingBox().getCenter()); // aiming, as a player would
        helper.assertTrue(cast(player, Mitofus.id("tide_lance")) == SkillService.Result.SUCCESS, "it casts");
        helper.assertTrue(ahead.getHealth() < ahead.getMaxHealth(), "the one ahead is hit");
        helper.assertTrue(aside.getHealth() == aside.getMaxHealth(), "the one aside is not");
        helper.succeed();
    }
}
