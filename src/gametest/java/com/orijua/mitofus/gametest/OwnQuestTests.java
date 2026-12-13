package com.orijua.mitofus.gametest;

import com.orijua.mitofus.Mitofus;
import com.orijua.mitofus.core.registry.ModAttachments;
import com.orijua.mitofus.feature.quest.PlayerQuests;
import com.orijua.mitofus.feature.quest.QuestService;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.List;

/**
 * Quests nobody gives (#426): the final-class form unlocks and the hidden quests start on their own once the player qualifies
 * or discovers them, without changing the quests followed on the HUD. One the player dropped is set aside: it does not come
 * back on its own (as on a login) and the Quests tab takes it up again.
 */
@GameTestHolder(Mitofus.MODID)
@PrefixGameTestTemplate(false)
public final class OwnQuestTests {
    private static final ResourceLocation UNLOCK = Mitofus.id("arcane_duelist_fire_unlock");
    private static final ResourceLocation MOONLIT = Mitofus.id("moonlit_hunt");
    private static final ResourceLocation FOLLOWED = Mitofus.id("followed_elsewhere");

    private OwnQuestTests() {
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void aFormUnlockStartsOnItsOwnWithoutTakingTheHud(GameTestHelper helper) {
        ServerPlayer player = TestSupport.arcaneDuelist(helper, false);
        // Three quests followed already (the HUD is full): starting on its own must not push one out.
        PlayerQuests quests = QuestService.get(player);
        player.setData(ModAttachments.PLAYER_QUESTS, new PlayerQuests(quests.active(), quests.completed(), quests.discovered(),
                quests.seen(), quests.timesCompleted(), List.of(FOLLOWED, Mitofus.id("a"), Mitofus.id("b")), quests.kept(),
                quests.currentGoal(), quests.setAside()));
        QuestService.startOwnQuests(player);
        helper.assertTrue(QuestService.get(player).isActive(UNLOCK), "started on its own at level 50 with the trio");
        helper.assertTrue(QuestService.get(player).tracked().equals(List.of(FOLLOWED, Mitofus.id("a"), Mitofus.id("b"))),
                "the followed quests stay");
        helper.succeed();
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void aDiscoveredHiddenQuestStartsOnItsOwn(GameTestHelper helper) {
        ServerPlayer player = TestSupport.fakePlayer(helper);
        QuestService.startOwnQuests(player);
        helper.assertFalse(QuestService.get(player).isActive(MOONLIT), "not before it is discovered");
        player.setData(ModAttachments.PLAYER_QUESTS, QuestService.get(player).discover(MOONLIT));
        QuestService.startOwnQuests(player);
        helper.assertTrue(QuestService.get(player).isActive(MOONLIT), "discovered: started");
        helper.succeed();
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void aDroppedQuestStaysSetAsideUntilTakenUp(GameTestHelper helper) {
        ServerPlayer player = TestSupport.arcaneDuelist(helper, false);
        QuestService.startOwnQuests(player);
        helper.assertTrue(QuestService.abandon(player, UNLOCK) == QuestService.Result.SUCCESS, "abandoned");
        helper.assertTrue(QuestService.get(player).isSetAside(UNLOCK), "set aside");
        // As on the next login.
        QuestService.startOwnQuests(player);
        helper.assertFalse(QuestService.get(player).isActive(UNLOCK), "does not come back on its own");
        helper.assertTrue(QuestService.accept(player, UNLOCK) == QuestService.Result.SUCCESS, "taken up from the Quests tab");
        helper.assertTrue(QuestService.get(player).isActive(UNLOCK) && !QuestService.get(player).isSetAside(UNLOCK), "active again");
        helper.succeed();
    }
}
