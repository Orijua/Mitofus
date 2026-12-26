package com.orijua.mitofus.gametest;

import com.orijua.mitofus.Mitofus;
import com.orijua.mitofus.core.registry.Definitions;
import com.orijua.mitofus.core.registry.ModAttachments;
import com.orijua.mitofus.core.registry.ModDatapackRegistries;
import com.orijua.mitofus.feature.form.FormService;
import com.orijua.mitofus.feature.progression.ClassService;
import com.orijua.mitofus.feature.quest.QuestDefinition;
import com.orijua.mitofus.feature.quest.QuestService;
import com.orijua.mitofus.feature.skill.SkillService;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.List;
import java.util.Set;

/** Every final class unlocks its first base form through its own quest (Paladin, Marchwarden and Augur next to the Arcane Duelist). */
@GameTestHolder(Mitofus.MODID)
@PrefixGameTestTemplate(false)
public final class BaseFormTests {
    private static final ResourceLocation SWORD = Mitofus.id("swordsman");
    private static final ResourceLocation ARCHER = Mitofus.id("archer");
    private static final ResourceLocation CLERIC = Mitofus.id("cleric");
    private static final ResourceLocation MAGE = Mitofus.id("mage");

    /** A final class, its unlock quest and the first form it gives. */
    private record Trio(List<ResourceLocation> branches, ResourceLocation quest, ResourceLocation form) {
    }

    private static final List<Trio> TRIOS = List.of(
            new Trio(List.of(SWORD, ARCHER, MAGE), Mitofus.id("arcane_duelist_fire_unlock"), Mitofus.id("ember_blade")),
            new Trio(List.of(CLERIC, MAGE, SWORD), Mitofus.id("paladin_light_unlock"), Mitofus.id("dawnblade")),
            new Trio(List.of(ARCHER, CLERIC, SWORD), Mitofus.id("marchwarden_earth_unlock"), Mitofus.id("stonewarden")),
            new Trio(List.of(ARCHER, CLERIC, MAGE), Mitofus.id("augur_water_unlock"), Mitofus.id("tidebreaker")));

    private BaseFormTests() {
    }

    private static ServerPlayer holding(GameTestHelper helper, List<ResourceLocation> branches, int level) {
        ServerPlayer player = TestSupport.fakePlayer(helper);
        TestSupport.characterLevel(player, level);
        for (int slot = 0; slot < branches.size(); slot++) {
            ClassService.forceClass(player, slot, branches.get(slot));
        }
        return player;
    }

    private static QuestDefinition quest(GameTestHelper helper, ResourceLocation id) {
        return Definitions.get(helper.getLevel(), ModDatapackRegistries.QUEST, id).orElseThrow();
    }

    private static boolean owns(ServerPlayer player, ResourceLocation form) {
        return FormService.owned(player).stream().anyMatch(o -> o.id().equals(form));
    }

    private static void killHostile(GameTestHelper helper, ServerPlayer player, int times) {
        for (int i = 0; i < times; i++) {
            Zombie zombie = EntityType.ZOMBIE.create(helper.getLevel());
            NeoForge.EVENT_BUS.post(new LivingDeathEvent(zombie, player.damageSources().playerAttack(player)));
        }
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void eachFinalClassUnlocksItsOwnFirstFormThroughItsQuest(GameTestHelper helper) {
        for (Trio trio : TRIOS) {
            ServerPlayer player = holding(helper, trio.branches(), 50);
            helper.assertValueEqual(FormService.finalClassEligible(player), Set.of(trio.form()), trio.quest() + ": the tab lists only its own form");
            helper.assertFalse(owns(player, trio.form()), trio.form() + " is locked before the quest");
            helper.assertTrue(FormService.equip(player, trio.form()) == FormService.Result.LOCKED, trio.form() + ": the server refuses it");
            helper.assertTrue(QuestService.accept(player, trio.quest()) == QuestService.Result.SUCCESS, trio.quest() + " accepted");
            killHostile(helper, player, 20);
            helper.assertTrue(QuestService.claim(player, trio.quest()) == QuestService.Result.SUCCESS, trio.quest() + " claimed after 20 kills");
            helper.assertTrue(owns(player, trio.form()), trio.form() + " is theirs");
            helper.assertTrue(FormService.equip(player, trio.form()) == FormService.Result.OK, trio.form() + " can be worn");
        }
        helper.succeed();
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void theQuestNeedsItsFullTrioAtLevelFiftyInAnySlotOrder(GameTestHelper helper) {
        for (Trio trio : TRIOS) {
            QuestDefinition quest = quest(helper, trio.quest());
            helper.assertFalse(QuestService.canAccept(holding(helper, trio.branches(), 49), trio.quest(), quest), trio.quest() + " refused at 49");
            helper.assertFalse(QuestService.canAccept(holding(helper, trio.branches().subList(0, 2), 50), trio.quest(), quest),
                    trio.quest() + " refused with two branches");
            List<ResourceLocation> reversed = List.of(trio.branches().get(2), trio.branches().get(0), trio.branches().get(1));
            helper.assertTrue(QuestService.canAccept(holding(helper, reversed, 50), trio.quest(), quest), trio.quest() + " in another slot order");
        }
        helper.succeed();
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void anUnlockOpensTheFormOnlyForItsFinalClassAndKeepsItsXp(GameTestHelper helper) {
        Trio paladin = TRIOS.get(1);
        Trio augur = TRIOS.get(3);
        ServerPlayer player = holding(helper, paladin.branches(), 50);
        TestSupport.completed(player, "paladin_light_unlock");
        FormService.forceEquip(player, paladin.form());
        FormService.setLevel(player, paladin.form(), 9);
        int xp = FormService.forms(player).xpOf(paladin.form());
        for (int slot = 0; slot < 3; slot++) {
            ClassService.forceClass(player, slot, augur.branches().get(slot));
        }
        helper.assertFalse(owns(player, paladin.form()), "the Augur has no Dawnblade from the Paladin's unlock");
        helper.assertFalse(owns(player, augur.form()), "nor its own form before its quest");
        helper.assertTrue(FormService.equipped(player).isEmpty(), "the form comes off when the trio is left");
        helper.assertTrue(FormService.forms(player).xpOf(paladin.form()) == xp, "its XP is kept");
        ClassService.forceClass(player, 0, SWORD); // swordsman, cleric and mage again, in another order
        helper.assertTrue(owns(player, paladin.form()), "it returns with the Paladin");
        helper.succeed();
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void theOldSwordsmanGrantsNoLongerGiveTheseForms(GameTestHelper helper) {
        ServerPlayer player = TestSupport.fakePlayer(helper);
        TestSupport.characterLevel(player, 50);
        ClassService.chooseClass(player, 0, SWORD);
        ClassService.setClassLevel(player, 0, 300);
        TestSupport.completed(player, "grade_swordsman_adept");
        var forms = FormService.forms(player);
        for (Trio trio : TRIOS.subList(1, 4)) {
            forms = forms.withGranted(trio.form());
        }
        player.setData(ModAttachments.PLAYER_FORMS, forms);
        for (Trio trio : TRIOS) {
            helper.assertFalse(owns(player, trio.form()), trio.form() + ": no longer by swordsman level or grade quest");
        }
        helper.assertTrue(FormService.finalClassEligible(player).isEmpty(), "a lone swordsman is listed no final class form");
        helper.assertTrue(quest(helper, Mitofus.id("grade_swordsman_adept")).formReward().isEmpty(), "the Adept grade quest gives no form");
        helper.succeed();
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void formSkillsAcceptASwordOrAMace(GameTestHelper helper) {
        ServerPlayer player = TestSupport.armedPlayer(helper);
        SkillService.learn(player, Mitofus.id("radiant_cut"));
        player.setData(ModAttachments.MANA, 1000f);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.IRON_PICKAXE));
        helper.assertTrue(SkillService.use(player, 0) == SkillService.Result.WRONG_ITEM, "not with a pickaxe");
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.MACE));
        SkillService.Result withMace = SkillService.use(player, 0);
        helper.assertTrue(withMace == SkillService.Result.SUCCESS, "a cleric's mace works, got " + withMace);
        helper.succeed();
    }
}
