package com.orijua.mitofus.gametest;

import com.orijua.mitofus.Mitofus;
import com.orijua.mitofus.core.registry.Definitions;
import com.orijua.mitofus.core.registry.ModDataComponents;
import com.orijua.mitofus.core.registry.ModDatapackRegistries;
import com.orijua.mitofus.core.registry.ModItems;
import com.orijua.mitofus.feature.combination.CombinationText;
import com.orijua.mitofus.feature.combination.GoldenOrbItem;
import com.orijua.mitofus.feature.combination.LegendService;
import com.orijua.mitofus.feature.effect.MirrorArrow;
import com.orijua.mitofus.feature.mob.MobLevelService;
import com.orijua.mitofus.feature.progression.ClassService;
import com.orijua.mitofus.feature.progression.ProgressionService;
import com.orijua.mitofus.feature.quest.QuestDefinition;
import com.orijua.mitofus.feature.quest.QuestFailures;
import com.orijua.mitofus.feature.quest.QuestService;
import com.orijua.mitofus.feature.skill.SkillService;
import com.orijua.mitofus.feature.trial.BrazierService;
import com.orijua.mitofus.feature.trial.DuelChampion;
import com.orijua.mitofus.feature.trial.DuelService;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CampfireBlock;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.damagesource.DamageContainer;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.List;

/** The Arcane Duelist legendary chain: its two class quests and their talents, the duel, the braziers and the Golden Orb, Mirror Arrow. */
@GameTestHolder(Mitofus.MODID)
@PrefixGameTestTemplate(false)
public final class LegendTests {
    private static final ResourceLocation DUELIST = Mitofus.id("arcane_duelist");
    private static final ResourceLocation LONG_SHOT = Mitofus.id("arcane_duelist_long_shot");
    private static final ResourceLocation DUEL = Mitofus.id("arcane_duelist_duel");
    private static final ResourceLocation LEGEND = Mitofus.id("arcane_duelist_legend");
    private static final ResourceLocation MIRROR_ARROW = Mitofus.id("mirror_arrow");

    private LegendTests() {
    }

    private static QuestDefinition quest(GameTestHelper helper, ResourceLocation id) {
        return Definitions.get(helper.getLevel(), ModDatapackRegistries.QUEST, id).orElseThrow();
    }

    /**
     * A hostile kill by an arrow {@code player} shot from {@code distance} blocks: one killing hit through the real death
     * path, as in play (the zombie's last damage source is only recorded after it dies).
     */
    private static void arrowKill(GameTestHelper helper, ServerPlayer player, double distance, boolean arrow) {
        Zombie zombie = helper.spawn(EntityType.ZOMBIE, 1, 1, 1);
        player.moveTo(zombie.getX(), zombie.getY(), zombie.getZ() - distance);
        var source = arrow ? player.damageSources().arrow(new Arrow(helper.getLevel(), player, new ItemStack(Items.ARROW), null), player)
                : player.damageSources().playerAttack(player);
        zombie.hurt(source, 1000f);
        helper.assertTrue(zombie.isDeadOrDying(), "the hit kills the zombie");
        zombie.discard();
    }

    private static int dexterity(ServerPlayer player) {
        return ProgressionService.effectiveStats(player).dexterity();
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void theClassQuestsAreForTheTrioAtLevelFiftyAndChainToTheLegend(GameTestHelper helper) {
        ServerPlayer duelist = TestSupport.arcaneDuelist(helper, false);
        helper.assertTrue(QuestService.canAccept(duelist, LONG_SHOT, quest(helper, LONG_SHOT)), "long shot open");
        helper.assertTrue(QuestService.canAccept(duelist, DUEL, quest(helper, DUEL)), "duel open, in either order");
        helper.assertFalse(QuestService.canAccept(duelist, LEGEND, quest(helper, LEGEND)), "the legend needs both");
        TestSupport.completed(duelist, "arcane_duelist_duel");
        helper.assertFalse(QuestService.canAccept(duelist, LEGEND, quest(helper, LEGEND)), "one is not enough");
        TestSupport.completed(duelist, "arcane_duelist_long_shot");
        helper.assertTrue(QuestService.canAccept(duelist, LEGEND, quest(helper, LEGEND)), "both open the legend");

        ServerPlayer low = TestSupport.arcaneDuelist(helper, false);
        TestSupport.characterLevel(low, 49);
        helper.assertFalse(QuestService.canAccept(low, LONG_SHOT, quest(helper, LONG_SHOT)), "not at level 49");
        ServerPlayer paladin = TestSupport.fakePlayer(helper);
        TestSupport.firstForm(paladin, "dawnblade");
        helper.assertFalse(QuestService.listedFor(paladin, DUEL, quest(helper, DUEL)), "another final class does not see it");
        helper.succeed();
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void theLongShotCountsOnlyArrowKillsFromFarAndGivesLongSight(GameTestHelper helper) {
        ServerPlayer player = TestSupport.arcaneDuelist(helper, false);
        var chief = TestSupport.chief(helper);
        helper.assertTrue(QuestService.accept(player, LONG_SHOT, chief) == QuestService.Result.SUCCESS, "accepted at the chief");
        arrowKill(helper, player, 5, true);
        arrowKill(helper, player, 30, false);
        helper.assertTrue(QuestService.progress(player, LONG_SHOT, quest(helper, LONG_SHOT), QuestService.get(player).active().get(LONG_SHOT)) == 0,
                "a near arrow or a far melee kill does not count");
        for (int i = 0; i < 10; i++) {
            arrowKill(helper, player, 25, true);
        }
        player.moveTo(helper.absoluteVec(new net.minecraft.world.phys.Vec3(0.5, 1, 0.5)));
        int before = dexterity(player);
        helper.assertTrue(QuestService.claim(player, LONG_SHOT, chief) == QuestService.Result.SUCCESS, "claimed with ten long shots");
        helper.assertTrue(LegendService.get(player).owns(DUELIST, "long_sight"), "Long Sight earned");
        helper.assertTrue(dexterity(player) == before + 5, "+5 dexterity while a duelist");
        ClassService.forceClass(player, 2, Mitofus.id("cleric"));
        helper.assertTrue(dexterity(player) == before, "asleep with another trio");
        ClassService.forceClass(player, 2, Mitofus.id("mage"));
        helper.assertTrue(dexterity(player) == before + 5, "back with the trio");
        helper.succeed();
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void theDuelEndsOnTheFourthHitAndCanBeWonAfterwards(GameTestHelper helper) {
        ServerPlayer player = TestSupport.arcaneDuelist(helper, false);
        var chief = TestSupport.chief(helper);
        QuestService.accept(player, DUEL, chief);
        List<DuelChampion> champions = DuelService.champions(helper.getLevel(), player);
        helper.assertTrue(champions.size() == 1, "a champion answers");
        DuelChampion champion = champions.get(0);
        helper.assertTrue(MobLevelService.get(champion).level() == 52, "two levels above the player");
        for (int hit = 1; hit <= 3; hit++) {
            NeoForge.EVENT_BUS.post(new LivingDamageEvent.Post(player, new DamageContainer(player.damageSources().mobAttack(champion), 2f)));
        }
        helper.assertTrue(QuestService.get(player).isActive(DUEL) && champion.isAlive(), "three hits are allowed");
        NeoForge.EVENT_BUS.post(new LivingDamageEvent.Post(player, new DamageContainer(player.damageSources().mobAttack(champion), 2f)));
        helper.assertFalse(QuestService.get(player).isActive(DUEL), "the fourth ends the duel and drops the quest");
        helper.assertTrue(champion.isRemoved(), "the champion leaves");
        helper.assertFalse(QuestService.get(player).isWaiting(DUEL, QuestFailures.now(player)), "at no cost: no wait");

        helper.assertTrue(QuestService.accept(player, DUEL, chief) == QuestService.Result.SUCCESS, "taken again at once");
        DuelChampion second = DuelService.champions(helper.getLevel(), player).get(0);
        helper.assertTrue(second.isInvulnerableTo(helper.getLevel().damageSources().generic()), "nobody else can hurt it");
        second.hurt(player.damageSources().playerAttack(player), 100_000f);
        helper.assertTrue(QuestService.progressDone(player, DUEL), "won");
        helper.assertTrue(QuestService.claim(player, DUEL, chief) == QuestService.Result.SUCCESS, "claimed");
        helper.assertTrue(LegendService.get(player).owns(DUELIST, "duelists_poise"), "Duelist's Poise earned");
        helper.succeed();
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void threeLitBraziersBringTheGuardianWhoseDefeatGivesTheGoldenOrb(GameTestHelper helper) {
        ServerPlayer player = TestSupport.arcaneDuelist(helper, false);
        TestSupport.completed(player, "arcane_duelist_long_shot", "arcane_duelist_duel");
        var chief = TestSupport.chief(helper);
        QuestService.accept(player, LEGEND, chief);
        BlockPos[] braziers = {helper.absolutePos(new BlockPos(0, 1, 0)), helper.absolutePos(new BlockPos(2, 1, 0)), helper.absolutePos(new BlockPos(0, 1, 2))};
        for (BlockPos at : braziers) {
            helper.getLevel().setBlockAndUpdate(at, Blocks.CAMPFIRE.defaultBlockState().setValue(CampfireBlock.LIT, false));
        }
        helper.assertTrue(BrazierService.light(player, braziers[0]) == null, "one is not enough");
        helper.assertTrue(BrazierService.light(player, braziers[1]) == null, "two are not enough");
        Mob guardian = BrazierService.light(player, braziers[2]);
        helper.assertTrue(guardian != null && BrazierService.isGuardian(guardian), "the third brings the Golden Guardian");
        helper.assertTrue(MobLevelService.get(guardian).level() == 53, "three levels above the player");
        guardian.hurt(player.damageSources().playerAttack(player), 1_000_000f);
        helper.assertTrue(QuestService.progressDone(player, LEGEND), "its defeat completes the trial");
        for (BlockPos at : braziers) {
            helper.assertFalse(helper.getLevel().getBlockState(at).getValue(CampfireBlock.LIT), "the braziers go out again");
        }
        helper.assertTrue(QuestService.claim(player, LEGEND, chief) == QuestService.Result.SUCCESS, "claimed");
        ItemStack orb = player.getInventory().items.stream().filter(stack -> stack.is(ModItems.GOLDEN_ORB.get())).findFirst().orElse(ItemStack.EMPTY);
        helper.assertTrue(DUELIST.equals(orb.get(ModDataComponents.LEGEND)), "the Golden Orb of the Arcane Duelist");
        helper.succeed();
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void readingTheOrbMakesALegendaryWhoseSkillSleepsWithoutTheTrio(GameTestHelper helper) {
        ServerPlayer player = TestSupport.arcaneDuelist(helper, false);
        ClassService.forceClass(player, 2, Mitofus.id("cleric"));
        player.setItemInHand(InteractionHand.MAIN_HAND, GoldenOrbItem.forCombination(DUELIST));
        player.getMainHandItem().use(helper.getLevel(), player, InteractionHand.MAIN_HAND);
        helper.assertFalse(LegendService.get(player).isLegendary(DUELIST), "refused without the trio");
        helper.assertTrue(player.getMainHandItem().is(ModItems.GOLDEN_ORB.get()), "and kept");

        ClassService.forceClass(player, 2, Mitofus.id("mage"));
        player.getMainHandItem().use(helper.getLevel(), player, InteractionHand.MAIN_HAND);
        helper.assertTrue(LegendService.get(player).isLegendary(DUELIST), "legendary");
        helper.assertTrue(player.getMainHandItem().isEmpty(), "the orb is spent");
        helper.assertTrue(SkillService.get(player).knows(MIRROR_ARROW), "Mirror Arrow learned");
        helper.assertTrue(LegendService.legendaryName(player).isPresent(), "the class shows its legendary name");
        helper.assertTrue(CombinationText.name(player).getString().contains("legendary") || CombinationText.name(player).getString().contains("Legendary"),
                "the Profile name is the legendary one");

        ClassService.forceClass(player, 2, Mitofus.id("cleric"));
        helper.assertFalse(SkillService.get(player).knows(MIRROR_ARROW), "asleep with another trio");
        helper.assertTrue(LegendService.get(player).isLegendary(DUELIST), "but never lost");
        ClassService.forceClass(player, 2, Mitofus.id("mage"));
        helper.assertTrue(SkillService.get(player).knows(MIRROR_ARROW), "back with the trio");
        helper.succeed();
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void leavingTheTrioRestartsAChainQuestAndKeepsItInTheJournal(GameTestHelper helper) {
        ServerPlayer player = TestSupport.arcaneDuelist(helper, false);
        var chief = TestSupport.chief(helper);
        QuestService.accept(player, LONG_SHOT, chief);
        arrowKill(helper, player, 30, true);
        helper.assertTrue(QuestService.progress(player, LONG_SHOT, quest(helper, LONG_SHOT), QuestService.get(player).active().get(LONG_SHOT)) == 1, "one");
        ClassService.forceClass(player, 2, Mitofus.id("cleric"));
        ClassService.forceClass(player, 2, Mitofus.id("mage"));
        helper.assertTrue(QuestService.get(player).isActive(LONG_SHOT), "still in the journal");
        helper.assertTrue(QuestService.progress(player, LONG_SHOT, quest(helper, LONG_SHOT), QuestService.get(player).active().get(LONG_SHOT)) == 0,
                "progress back to zero");
        helper.succeed();
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void theMirrorArrowsDoubleRepeatsTheNextMeleeHitOnceOnTheMarkedCreature(GameTestHelper helper) {
        MirrorArrow.clear();
        ServerPlayer player = TestSupport.fakePlayer(helper);
        Zombie marked = helper.spawn(EntityType.ZOMBIE, 1, 1, 1);
        Zombie other = helper.spawn(EntityType.ZOMBIE, 0, 1, 2);
        marked.setNoAi(true);
        other.setNoAi(true);
        Arrow arrow = new Arrow(helper.getLevel(), player, new ItemStack(Items.ARROW), null);
        MirrorArrow.tag(arrow, 6, 1.0);
        NeoForge.EVENT_BUS.post(new LivingDamageEvent.Post(marked, new DamageContainer(player.damageSources().arrow(arrow, player), 1f)));
        helper.assertTrue(MirrorArrow.mark(player).isPresent(), "the arrow marks what it hits");
        float before = marked.getHealth();
        NeoForge.EVENT_BUS.post(new LivingDamageEvent.Post(other, new DamageContainer(player.damageSources().playerAttack(player), 4f)));
        helper.assertTrue(marked.getHealth() < before, "the double repeats the melee hit on the marked one");
        helper.assertTrue(MirrorArrow.mark(player).isEmpty(), "once");
        float after = marked.getHealth();
        NeoForge.EVENT_BUS.post(new LivingDamageEvent.Post(other, new DamageContainer(player.damageSources().playerAttack(player), 4f)));
        helper.assertTrue(marked.getHealth() == after, "the next melee hit is not repeated");
        helper.succeed();
    }
}
