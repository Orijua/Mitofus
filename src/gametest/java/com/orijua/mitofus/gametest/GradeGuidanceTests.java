package com.orijua.mitofus.gametest;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import com.orijua.mitofus.Mitofus;
import com.orijua.mitofus.core.registry.Definitions;
import com.orijua.mitofus.core.registry.ModAttachments;
import com.orijua.mitofus.core.registry.ModDatapackRegistries;
import com.orijua.mitofus.feature.npc.VillageChiefNpc;
import com.orijua.mitofus.feature.progression.ClassGrade;
import com.orijua.mitofus.feature.progression.ClassService;
import com.orijua.mitofus.feature.progression.ClassSlot;
import com.orijua.mitofus.feature.progression.ClassSlotRules;
import com.orijua.mitofus.feature.quest.GradeGuidance;
import com.orijua.mitofus.feature.quest.GradeGuidance.Trial;
import com.orijua.mitofus.feature.quest.QuestDefinition;
import com.orijua.mitofus.feature.quest.QuestService;
import com.orijua.mitofus.feature.talent.TalentService;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.RegistryOps;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.List;
import java.util.Map;

/** The Profile's hover over a held class, against the real classes, talents and grade quests. */
@GameTestHolder(Mitofus.MODID)
@PrefixGameTestTemplate(false)
public final class GradeGuidanceTests {
    private static final ResourceLocation SWORDSMAN = Mitofus.id("swordsman");
    private static final ResourceLocation MAGE = Mitofus.id("mage");
    private static final ResourceLocation ADEPT = Mitofus.id("grade_swordsman_adept");

    private GradeGuidanceTests() {
    }

    /** The class in slot 0 at {@code level} and {@code grade}, owning every node that {@code owned} allows. */
    private static void swordsman(ServerPlayer player, int level, ClassGrade grade, ClassGrade owned) {
        ClassService.chooseClass(player, 0, SWORDSMAN);
        List<ResourceLocation> nodes = TalentService.all(player.level()).entrySet().stream()
                .filter(entry -> entry.getValue().playerClass().equals(SWORDSMAN) && entry.getValue().minGrade().ordinal() <= owned.ordinal())
                .map(Map.Entry::getKey).toList();
        ClassSlot placed = slot(player).withProgress(level, 0).withGrade(grade).withTalents(nodes);
        player.setData(ModAttachments.PLAYER_CLASSES, ClassService.classes(player).withSlot(placed));
    }

    private static ClassSlot slot(ServerPlayer player) {
        return ClassService.classes(player).slot(0).orElseThrow();
    }

    private static GradeGuidance guidance(ServerPlayer player) {
        return GradeGuidance.of(player, slot(player));
    }

    private static Component questName(ServerPlayer player, ResourceLocation id) {
        return Definitions.get(player.level(), ModDatapackRegistries.QUEST, id).orElseThrow().name();
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void theHoverFollowsAClassFromItsFirstLevelToItsNextGrade(GameTestHelper helper) {
        ServerPlayer player = TestSupport.fakePlayer(helper);
        VillageChiefNpc chief = TestSupport.chief(helper);
        ClassService.chooseClass(player, 0, SWORDSMAN);
        helper.assertTrue(guidance(player).trial() == Trial.NOT_YET && guidance(player).talentsLeft() > 0, "level 1, no talents");
        ClassService.setClassLevel(player, 0, 100);
        helper.assertTrue(guidance(player).trial() == Trial.NOT_YET, "level 100 without the talents is not enough");
        swordsman(player, 99, ClassGrade.APPRENTICE, ClassGrade.APPRENTICE);
        helper.assertTrue(guidance(player).trial() == Trial.NOT_YET && guidance(player).talentsLeft() == 0, "only the level, and no later node counts");

        swordsman(player, 100, ClassGrade.APPRENTICE, ClassGrade.APPRENTICE);
        GradeGuidance open = guidance(player);
        helper.assertTrue(open.trial() == Trial.OPEN && open.quest().equals(java.util.Optional.of(questName(player, ADEPT))), "the trial is open: " + open);
        helper.assertTrue(open.place().isPresent(), "and says who gives it");
        helper.assertTrue(QuestService.accept(player, ADEPT, chief) == QuestService.Result.SUCCESS, "what the hover calls open is accepted");
        helper.assertTrue(guidance(player).trial() == Trial.ACTIVE, "taken");
        for (int i = 0; i < 30; i++) {
            TestSupport.killZombie(helper, player);
        }
        helper.assertTrue(guidance(player).trial() == Trial.DONE, "its goal is met");
        helper.assertTrue(guidance(player).slot().grade() == ClassGrade.APPRENTICE, "the grade waits for the claim");
        helper.assertTrue(QuestService.claim(player, ADEPT, chief) == QuestService.Result.SUCCESS, "claimed");
        GradeGuidance adept = guidance(player);
        helper.assertTrue(adept.slot().grade() == ClassGrade.ADEPT && adept.trial() == Trial.NOT_YET && adept.quest().isEmpty(), "on to the next: " + adept);
        helper.succeed();
    }

    /** A mastery's variant is never named in place of the generic quest, and one already taken is the one shown. */
    @GameTest(template = TestSupport.EMPTY)
    public static void theGenericTrialComesFirstUntilAVariantIsTaken(GameTestHelper helper) {
        ServerPlayer player = TestSupport.fakePlayer(helper);
        ResourceLocation fisher = Mitofus.id("grade_swordsman_expert_fisher");
        swordsman(player, 200, ClassGrade.ADEPT, ClassGrade.ADEPT);
        TestSupport.master(player, Mitofus.id("fisher"));
        helper.assertTrue(guidance(player).quest().orElseThrow().equals(questName(player, Mitofus.id("grade_swordsman_expert"))), "the generic one");
        helper.assertTrue(QuestService.accept(player, fisher, TestSupport.chief(helper)) == QuestService.Result.SUCCESS, "the variant is taken");
        helper.assertTrue(guidance(player).trial() == Trial.ACTIVE && guidance(player).quest().orElseThrow().equals(questName(player, fisher)), "now the variant");
        helper.succeed();
    }

    /** The same trial, hidden until a secret goal: with every condition met the hover gives no name, giver or hint of it. */
    @GameTest(template = TestSupport.EMPTY)
    public static void anUndiscoveredTrialIsNotRevealed(GameTestHelper helper) {
        ServerPlayer player = TestSupport.fakePlayer(helper);
        RegistryOps<com.google.gson.JsonElement> ops = RegistryOps.create(JsonOps.INSTANCE, helper.getLevel().registryAccess());
        QuestDefinition shown = Definitions.get(player.level(), ModDatapackRegistries.QUEST, ADEPT).orElseThrow();
        JsonObject json = QuestDefinition.CODEC.encodeStart(ops, shown).getOrThrow().getAsJsonObject();
        json.add("discover_when", JsonParser.parseString("{\"type\": \"kill\", \"count\": 5}"));
        QuestDefinition hidden = QuestDefinition.CODEC.parse(ops, json).getOrThrow();
        helper.assertTrue(hidden.isHidden(), "the quest is hidden");
        List<Definitions.Entry<QuestDefinition>> quests = List.of(new Definitions.Entry<>(ADEPT, hidden));

        swordsman(player, 100, ClassGrade.APPRENTICE, ClassGrade.APPRENTICE);
        GradeGuidance unknown = GradeGuidance.of(player, slot(player), quests);
        helper.assertTrue(unknown.trial() == Trial.NONE_OPEN && unknown.quest().isEmpty() && unknown.place().isEmpty(), "nothing told: " + unknown);
        helper.assertTrue(unknown.equals(GradeGuidance.of(player, slot(player), List.of())), "the same as with no quest at all");
        player.setData(ModAttachments.PLAYER_QUESTS, QuestService.get(player).discover(ADEPT));
        helper.assertTrue(GradeGuidance.of(player, slot(player), quests).trial() == Trial.OPEN, "told once discovered");
        helper.succeed();
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void theHighestGradeHasOnlyItsSeparateTrial(GameTestHelper helper) {
        ServerPlayer player = TestSupport.fakePlayer(helper);
        swordsman(player, 499, ClassGrade.GRAND_MASTER, ClassGrade.GRAND_MASTER);
        helper.assertTrue(guidance(player).trial() == Trial.NOT_YET && guidance(player).quest().isEmpty(), "the last trial is not announced before it opens");
        swordsman(player, 500, ClassGrade.GRAND_MASTER, ClassGrade.GRAND_MASTER);
        helper.assertTrue(guidance(player).trial() == Trial.OPEN, "the last trial");
        ResourceLocation sovereign = Mitofus.id("grade_swordsman_sovereign");
        player.setData(ModAttachments.PLAYER_QUESTS, QuestService.get(player).complete(sovereign));
        helper.assertTrue(guidance(player).quest().isEmpty(), "nothing left after it");
        helper.succeed();
    }

    /** The hover is about the class now in the slot; one put to sleep keeps its trial to itself. Reading changes nothing. */
    @GameTest(template = TestSupport.EMPTY)
    public static void theHoverFollowsAClassChangeAndChangesNothing(GameTestHelper helper) {
        ServerPlayer player = TestSupport.fakePlayer(helper);
        swordsman(player, 100, ClassGrade.APPRENTICE, ClassGrade.APPRENTICE);
        QuestService.accept(player, ADEPT, TestSupport.chief(helper));
        player.setData(ModAttachments.PLAYER_CLASSES, ClassSlotRules.swap(ClassService.classes(player), 0, MAGE));
        var classes = ClassService.classes(player);
        var quests = QuestService.get(player);
        GradeGuidance mage = guidance(player);
        helper.assertTrue(mage.slot().classId().equals(MAGE) && mage.trial() == Trial.NOT_YET && mage.quest().isEmpty(), "the mage's own state: " + mage);
        mage.tooltip(Component.literal("Mage"));
        helper.assertTrue(ClassService.classes(player).equals(classes) && QuestService.get(player).equals(quests), "nothing changed");
        helper.succeed();
    }
}
