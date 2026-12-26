package com.orijua.mitofus.core.network;

import com.orijua.mitofus.feature.guide.FirstStepsGuide;
import com.orijua.mitofus.feature.progression.ProfessionService;
import com.orijua.mitofus.feature.progression.MasteryPayload;
import com.orijua.mitofus.feature.guide.StatusOpenedPayload;
import com.orijua.mitofus.feature.economy.OfferBuyPayload;
import com.orijua.mitofus.feature.economy.OfferRequestPayload;
import com.orijua.mitofus.feature.economy.OfferService;
import com.orijua.mitofus.feature.economy.OfferShop;
import com.orijua.mitofus.feature.economy.TradeSellPayload;
import com.orijua.mitofus.feature.economy.TradeService;
import com.orijua.mitofus.feature.npc.ApprenticeActionPayload;
import com.orijua.mitofus.feature.npc.ApprenticeAssignments;
import com.orijua.mitofus.feature.npc.ApprenticeSmith;
import com.orijua.mitofus.feature.npc.BlacksmithNpc;
import com.orijua.mitofus.feature.npc.NpcTradePayload;
import com.orijua.mitofus.feature.npc.SmithBuyPayload;
import com.orijua.mitofus.feature.npc.SmithShop;
import com.orijua.mitofus.feature.npc.SmithShopMenu;
import com.orijua.mitofus.feature.sancho.OrbeAurifero;
import com.orijua.mitofus.feature.sancho.ReadOrbePayload;
import com.orijua.mitofus.feature.eibar.MenciaNpc;
import com.orijua.mitofus.feature.eibar.VelascoContest;
import com.orijua.mitofus.feature.eibar.StartContestPayload;
import com.orijua.mitofus.feature.progression.AllocateStatPayload;
import com.orijua.mitofus.feature.progression.ChooseClassPayload;
import com.orijua.mitofus.feature.progression.ChangeBranchPayload;
import com.orijua.mitofus.feature.talent.BuyTalentPayload;
import com.orijua.mitofus.feature.talent.TalentService;
import com.orijua.mitofus.feature.progression.ClassService;
import com.orijua.mitofus.feature.progression.ProgressionService;
import com.orijua.mitofus.feature.quest.NpcQuestPayload;
import com.orijua.mitofus.feature.quest.QuestActionPayload;
import com.orijua.mitofus.feature.quest.QuestService;
import com.orijua.mitofus.feature.coach.CoachService;
import com.orijua.mitofus.feature.coach.CoachTripPayload;
import com.orijua.mitofus.feature.coach.CoachmanNpc;
import com.orijua.mitofus.feature.storage.StoragePayload;
import com.orijua.mitofus.feature.storage.StorageService;
import com.orijua.mitofus.feature.storage.StorekeeperNpc;
import com.orijua.mitofus.feature.npc.VillageChiefNpc;
import com.orijua.mitofus.feature.quest.QuestsSeenPayload;
import com.orijua.mitofus.feature.skill.AssignSkillPayload;
import com.orijua.mitofus.feature.skill.SkillService;
import com.orijua.mitofus.feature.skill.UseSkillPayload;
import com.orijua.mitofus.feature.smelting.ManualSmeltPayload;
import com.orijua.mitofus.feature.smelting.SmelterMenu;
import com.orijua.mitofus.feature.smithing.ManualForgePayload;
import com.orijua.mitofus.feature.smithing.SmithingAnvilMenu;
import com.orijua.mitofus.feature.world.MitofusWorld;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * Every client → server packet lands here and is forwarded to a service.
 * Payloads only carry data; services re-check every rule, since the client can't be trusted.
 * Every packet works in every world (Mitofus-docs#231); a system that belongs to Mitofus only checks
 * {@code MitofusWorld.is(player.level())} in its service.
 */
final class ServerPayloadHandler {
    private ServerPayloadHandler() {
    }

    static void useSkill(UseSkillPayload payload, IPayloadContext context) {
        if (context.player() instanceof ServerPlayer player) {
            SkillService.use(player, payload.slot());
        }
    }

    static void assignSkill(AssignSkillPayload payload, IPayloadContext context) {
        if (context.player() instanceof ServerPlayer player) {
            SkillService.assign(player, payload.slot(), payload.skill());
        }
    }

    static void equipForm(com.orijua.mitofus.feature.form.EquipFormPayload payload, IPayloadContext context) {
        if (context.player() instanceof ServerPlayer player) {
            com.orijua.mitofus.feature.form.FormService.handle(player, payload.form());
        }
    }

    static void allocateStat(AllocateStatPayload payload, IPayloadContext context) {
        if (context.player() instanceof ServerPlayer player) {
            ProgressionService.allocatePoints(player, payload.amounts());
        }
    }

    /** K, Profile: the one free attribute respec (ProgressionService checks that it is still available). */
    static void freeRespec(com.orijua.mitofus.feature.progression.FreeRespecPayload payload, IPayloadContext context) {
        if (context.player() instanceof ServerPlayer player) {
            ProgressionService.freeRespec(player);
        }
    }

    /** K, Profile: the paid attribute respec (ProgressionService checks the scroll and the invested points). */
    static void paidRespec(com.orijua.mitofus.feature.progression.PaidRespecPayload payload, IPayloadContext context) {
        if (context.player() instanceof ServerPlayer player) {
            ProgressionService.paidRespec(player);
        }
    }

    /** The branch confirmed in the Talent Scroll chooser (the scroll item checks the token, the scroll in hand and the branch). */
    static void talentScrollRefund(com.orijua.mitofus.feature.talent.TalentScrollRefundPayload payload, IPayloadContext context) {
        if (context.player() instanceof ServerPlayer player) {
            com.orijua.mitofus.feature.talent.TalentScrollItem.confirm(player, payload.token(), payload.branch());
        }
    }

    static void chooseClass(ChooseClassPayload payload, IPayloadContext context) {
        if (context.player() instanceof ServerPlayer player) {
            ClassService.chooseClass(player, payload.slot(), payload.playerClass());
        }
    }

    /** A click on a talent node: buys it, or switches an owned skill variant on or off (TalentService checks everything). */
    static void buyTalent(BuyTalentPayload payload, IPayloadContext context) {
        if (context.player() instanceof ServerPlayer player) {
            TalentService.click(player, payload.slot(), payload.node());
        }
    }

    /** From the village chief's window: changes the branch of a slot (the player must stand near him; ClassService checks the rest). */
    static void changeBranch(ChangeBranchPayload payload, IPayloadContext context) {
        if (context.player() instanceof ServerPlayer player
                && player.level().getEntity(payload.npc()) instanceof VillageChiefNpc chief
                && chief.distanceToSqr(player) <= QuestService.GIVER_REACH * QuestService.GIVER_REACH) {
            ClassService.changeBranch(player, payload.slot(), payload.branch());
        }
    }

    static void statusOpened(StatusOpenedPayload payload, IPayloadContext context) {
        if (context.player() instanceof ServerPlayer player) {
            FirstStepsGuide.statusOpened(player);
        }
    }

    static void mastery(MasteryPayload payload, IPayloadContext context) {
        if (context.player() instanceof ServerPlayer player) {
            ProfessionService.master(player, payload.profession(), payload.leaving());
        }
    }

    /** Only for the anvil the player has open right now; the menu itself validates the result. */
    static void manualForge(ManualForgePayload payload, IPayloadContext context) {
        if (context.player() instanceof ServerPlayer player
                && player.containerMenu instanceof SmithingAnvilMenu anvil
                && anvil.containerId == payload.containerId()) {
            anvil.finishManual(player, payload.precision());
        }
    }

    /** Only for the smelter the player has open right now; the menu checks the timing, the smelter the rest. */
    static void manualSmelt(ManualSmeltPayload payload, IPayloadContext context) {
        if (context.player() instanceof ServerPlayer player
                && player.containerMenu instanceof SmelterMenu smelter
                && smelter.containerId == payload.containerId()) {
            smelter.finishManual(player, payload.precision());
        }
    }

    /** A strike at the cutting block; the cut the sender has in progress checks and scores it. */
    static void cutStrike(com.orijua.mitofus.feature.woodcutting.CutStrikePayload payload, IPayloadContext context) {
        if (context.player() instanceof ServerPlayer player) {
            com.orijua.mitofus.feature.woodcutting.ActiveCuts.strike(player, payload);
        }
    }

    /** From the coachman's window: a trip to another village (CoachService checks reach, destination and fare). */
    static void coachTrip(CoachTripPayload payload, IPayloadContext context) {
        if (context.player() instanceof ServerPlayer player && player.level().getEntity(payload.npc()) instanceof CoachmanNpc coachman) {
            CoachService.travel(player, coachman, payload.destination(), payload.seenFare());
        }
    }

    /** From the storekeeper's window: opens the storage or buys a row (StorageService checks reach and money). */
    static void storage(StoragePayload payload, IPayloadContext context) {
        if (context.player() instanceof ServerPlayer player && player.level().getEntity(payload.npc()) instanceof StorekeeperNpc keeper) {
            if (payload.expand()) {
                StorageService.expand(player, keeper, payload.rows(), payload.seenCost());
            } else {
                StorageService.open(player, keeper, payload.seenCost());
            }
        }
    }

    static void questsSeen(QuestsSeenPayload payload, IPayloadContext context) {
        if (context.player() instanceof ServerPlayer player) {
            QuestService.markDiscoveriesSeen(player);
        }
    }

    /** From the Quests tab: quests with a giver are refused here (QuestService checks it). */
    static void questAction(QuestActionPayload payload, IPayloadContext context) {
        if (context.player() instanceof ServerPlayer player) {
            switch (payload.action()) {
                case ACCEPT -> QuestService.accept(player, payload.quest());
                case CLAIM -> QuestService.claim(player, payload.quest());
                case ABANDON -> QuestService.abandon(player, payload.quest());
                case TRACK -> QuestService.toggleTracked(player, payload.quest());
            }
        }
    }

    /** From an NPC's quest window; QuestService checks the NPC gives that quest and stands within reach. */
    static void npcQuest(NpcQuestPayload payload, IPayloadContext context) {
        if (context.player() instanceof ServerPlayer player) {
            Entity npc = player.level().getEntity(payload.npc());
            switch (payload.action()) {
                case ACCEPT -> QuestService.accept(player, payload.quest(), npc);
                case DELIVER -> QuestService.deliver(player, payload.quest(), npc);
                case CLAIM -> QuestService.claim(player, payload.quest(), npc);
            }
        }
    }

    /** From the commission board's window; QuestService checks the board stands within reach and has that commission. */
    static void boardQuest(com.orijua.mitofus.feature.board.BoardQuestPayload payload, IPayloadContext context) {
        if (context.player() instanceof ServerPlayer player) {
            switch (payload.action()) {
                case ACCEPT -> QuestService.acceptAtBoard(player, payload.quest(), payload.board());
                case DELIVER -> QuestService.deliverAtBoard(player, payload.quest(), payload.board());
                case CLAIM -> QuestService.claimAtBoard(player, payload.quest(), payload.board());
            }
        }
    }

    /** From the chief's window: "Show me around". ChiefWalk checks the chief is near and free. */
    static void chiefWalk(com.orijua.mitofus.feature.npc.ChiefWalkPayload payload, IPayloadContext context) {
        if (context.player() instanceof ServerPlayer player
                && player.level().getEntity(payload.npc()) instanceof com.orijua.mitofus.feature.npc.VillageChiefNpc chief
                && chief.distanceToSqr(player) <= QuestService.GIVER_REACH * QuestService.GIVER_REACH) {
            com.orijua.mitofus.feature.npc.ChiefWalk.request(chief, player);
        }
    }

    static void npcTrade(NpcTradePayload payload, IPayloadContext context) {
        if (context.player() instanceof ServerPlayer player
                && player.level().getEntity(payload.npc()) instanceof BlacksmithNpc smith
                && smith.distanceToSqr(player) <= QuestService.GIVER_REACH * QuestService.GIVER_REACH) {
            smith.startTrading(player);
        }
    }

    /** From Smith's shop window: closes one deal. The menu must be the open one of the sender. */
    static void smithBuy(SmithBuyPayload payload, IPayloadContext context) {
        if (!(context.player() instanceof ServerPlayer player)) {
            return;
        }
        if (player.containerMenu instanceof SmithShopMenu menu && menu.containerId == payload.containerId()
                && menu.smith() != null && menu.stillValid(player)) {
            SmithShop.Result result = SmithShop.buy(player, menu.smith(), payload.index(), payload.seenResult(), payload.seenCostA(), payload.seenCostB());
            SmithShop.sendState(player, menu, SmithShop.message(result, payload.seenResult()));
        }
    }

    /** From the general merchant's window: the checks of who and where are in {@code GeneralMerchant}. */
    static void merchantGear(com.orijua.mitofus.feature.npc.MerchantGearPayload payload, IPayloadContext context) {
        if (context.player() instanceof ServerPlayer player) {
            com.orijua.mitofus.feature.npc.GeneralMerchant.sellGear(player, payload);
        }
    }

    static void merchantCommodity(com.orijua.mitofus.feature.npc.MerchantCommodityPayload payload, IPayloadContext context) {
        if (context.player() instanceof ServerPlayer player) {
            com.orijua.mitofus.feature.npc.GeneralMerchant.sellCommodity(player, payload);
        }
    }

    static void readOrbeAurifero(ReadOrbePayload payload, IPayloadContext context) {
        if (context.player() instanceof ServerPlayer player) {
            OrbeAurifero.read(player);
        }
    }

    /** Starting the contest: at Mencia, standing near her. */
    static void startContest(StartContestPayload payload, IPayloadContext context) {
        if (context.player() instanceof ServerPlayer player
                && player.level().getEntity(payload.mencia()) instanceof MenciaNpc mencia
                && mencia.distanceToSqr(player) <= QuestService.GIVER_REACH * QuestService.GIVER_REACH) {
            VelascoContest.start(player);
        }
    }

    /** From the Trade tab: sells the pieces the sender chose, in one batch. The Mitofus gate (BUG-050) is in {@code TradeService.sell}. */
    static void tradeSell(TradeSellPayload payload, IPayloadContext context) {
        if (!(context.player() instanceof ServerPlayer player)) {
            return;
        }
        TradeService.message(TradeService.sell(player, payload)).ifPresent(message -> player.displayClientMessage(message, true));
    }

    /** From the shop tab: buys a piece of the daily offer into the inventory. */
    static void offerBuy(OfferBuyPayload payload, IPayloadContext context) {
        if (!(context.player() instanceof ServerPlayer player)) {
            return;
        }
        OfferShop.Outcome outcome = OfferShop.buyOffer(player, payload);
        OfferService.send(player, OfferShop.message(outcome));
    }

    /** From the shop tab, when it opens: the current state of the offer. */
    static void offerRequest(OfferRequestPayload payload, IPayloadContext context) {
        if (context.player() instanceof ServerPlayer player) {
            OfferService.send(player, java.util.Optional.empty());
        }
    }

    /** From an apprentice's window: only his master, standing near him. */
    static void apprenticeAction(ApprenticeActionPayload payload, IPayloadContext context) {
        if (!(context.player() instanceof ServerPlayer player)
                || !(player.level().getEntity(payload.apprentice()) instanceof ApprenticeSmith apprentice)
                || !apprentice.isOwnedBy(player) || apprentice.distanceToSqr(player) > ApprenticeSmith.WINDOW_REACH * ApprenticeSmith.WINDOW_REACH) {
            return;
        }
        switch (payload.action()) {
            case PAY_DAY -> apprentice.payDays(player, 1, payload.seenWage(), payload.seenMaxDays());
            case PAY_5_DAYS -> apprentice.payDays(player, 5, payload.seenWage(), payload.seenMaxDays());
            case PAY_10_DAYS -> apprentice.payDays(player, 10, payload.seenWage(), payload.seenMaxDays());
            case CANCEL_ORDER -> apprentice.cancelOrder(player);
            case ASSIGN_MATERIALS -> ApprenticeAssignments.start(player, apprentice, ApprenticeSmith.Slot.MATERIALS);
            case ASSIGN_OUTPUT -> ApprenticeAssignments.start(player, apprentice, ApprenticeSmith.Slot.OUTPUT);
            case CLEAR_CONTAINERS -> apprentice.clearAssignments(player);
            case DISMISS -> apprentice.dismiss(player);
            case GIVE_HAMMER -> apprentice.giveHammer(player);
            case TAKE_HAMMER -> apprentice.takeHammer(player);
        }
    }
}
