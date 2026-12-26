package com.orijua.mitofus.core.network;

import com.orijua.mitofus.feature.guide.StatusOpenedPayload;
import com.orijua.mitofus.feature.progression.MasteryPayload;
import com.orijua.mitofus.feature.economy.ClientOffer;
import com.orijua.mitofus.feature.economy.OfferBuyPayload;
import com.orijua.mitofus.feature.economy.OfferRequestPayload;
import com.orijua.mitofus.feature.economy.OfferStatePayload;
import com.orijua.mitofus.feature.economy.TradeSellPayload;
import com.orijua.mitofus.feature.notification.ClientNotifications;
import com.orijua.mitofus.feature.notification.SystemNotificationPayload;
import com.orijua.mitofus.feature.npc.ApprenticeActionPayload;
import com.orijua.mitofus.feature.npc.GeneralMerchantMenu;
import com.orijua.mitofus.feature.npc.MerchantCommodityPayload;
import com.orijua.mitofus.feature.npc.MerchantGearPayload;
import com.orijua.mitofus.feature.npc.MerchantStatePayload;
import com.orijua.mitofus.feature.npc.NpcTradePayload;
import com.orijua.mitofus.feature.sancho.ReadOrbePayload;
import com.orijua.mitofus.feature.eibar.StartContestPayload;
import com.orijua.mitofus.feature.progression.AllocateStatPayload;
import com.orijua.mitofus.feature.progression.ChooseClassPayload;
import com.orijua.mitofus.feature.progression.ChangeBranchPayload;
import com.orijua.mitofus.feature.talent.BuyTalentPayload;
import com.orijua.mitofus.feature.quest.NpcQuestPayload;
import com.orijua.mitofus.feature.quest.QuestActionPayload;
import com.orijua.mitofus.feature.coach.CoachTripPayload;
import com.orijua.mitofus.feature.storage.StorageInfoPayload;
import com.orijua.mitofus.feature.storage.StoragePayload;
import com.orijua.mitofus.feature.coach.CoachInfoPayload;
import com.orijua.mitofus.feature.quest.QuestsSeenPayload;
import com.orijua.mitofus.feature.form.EquipFormPayload;
import com.orijua.mitofus.feature.skill.AssignSkillPayload;
import com.orijua.mitofus.feature.skill.UseSkillPayload;
import com.orijua.mitofus.feature.smelting.ManualSmeltPayload;
import com.orijua.mitofus.feature.npc.SmithBuyPayload;
import com.orijua.mitofus.feature.npc.SmithShopMenu;
import com.orijua.mitofus.feature.npc.SmithShopStatePayload;
import com.orijua.mitofus.feature.smithing.ManualForgePayload;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

/**
 * Custom packets. Mostly client → server intents: server → client data syncs itself through the
 * attachments in ModAttachments. The exception is one-off events with no state, like system windows.
 */
public final class ModNetwork {
    private static final String PROTOCOL_VERSION = "17"; // 17: the materials bags are synced to their owner

    private ModNetwork() {
    }

    public static void register(RegisterPayloadHandlersEvent event) {
        PayloadRegistrar registrar = event.registrar(PROTOCOL_VERSION);
        registrar.playToServer(UseSkillPayload.TYPE, UseSkillPayload.STREAM_CODEC, ServerPayloadHandler::useSkill);
        registrar.playToServer(AssignSkillPayload.TYPE, AssignSkillPayload.STREAM_CODEC, ServerPayloadHandler::assignSkill);
        registrar.playToClient(com.orijua.mitofus.feature.form.FormMessagePayload.TYPE, com.orijua.mitofus.feature.form.FormMessagePayload.STREAM_CODEC,
                (payload, context) -> com.orijua.mitofus.feature.form.client.FormsTab.showMessage(payload.key()));
        registrar.playToServer(EquipFormPayload.TYPE, EquipFormPayload.STREAM_CODEC, ServerPayloadHandler::equipForm);
        registrar.playToServer(AllocateStatPayload.TYPE, AllocateStatPayload.STREAM_CODEC, ServerPayloadHandler::allocateStat);
        registrar.playToServer(com.orijua.mitofus.feature.progression.FreeRespecPayload.TYPE, com.orijua.mitofus.feature.progression.FreeRespecPayload.STREAM_CODEC,
                ServerPayloadHandler::freeRespec);
        registrar.playToServer(com.orijua.mitofus.feature.progression.PaidRespecPayload.TYPE, com.orijua.mitofus.feature.progression.PaidRespecPayload.STREAM_CODEC,
                ServerPayloadHandler::paidRespec);
        registrar.playToServer(com.orijua.mitofus.feature.talent.TalentScrollRefundPayload.TYPE, com.orijua.mitofus.feature.talent.TalentScrollRefundPayload.STREAM_CODEC,
                ServerPayloadHandler::talentScrollRefund);
        // The Talent Scroll chooser. The handler runs only on a client, so its client classes never load on a dedicated server.
        registrar.playToClient(com.orijua.mitofus.feature.talent.TalentScrollChoicesPayload.TYPE, com.orijua.mitofus.feature.talent.TalentScrollChoicesPayload.STREAM_CODEC,
                (payload, context) -> com.orijua.mitofus.feature.talent.client.TalentScrollScreen.show(payload));
        registrar.playToServer(ChooseClassPayload.TYPE, ChooseClassPayload.STREAM_CODEC, ServerPayloadHandler::chooseClass);
        registrar.playToServer(BuyTalentPayload.TYPE, BuyTalentPayload.STREAM_CODEC, ServerPayloadHandler::buyTalent);
        registrar.playToServer(ChangeBranchPayload.TYPE, ChangeBranchPayload.STREAM_CODEC, ServerPayloadHandler::changeBranch);
        registrar.playToServer(MasteryPayload.TYPE, MasteryPayload.STREAM_CODEC, ServerPayloadHandler::mastery);
        registrar.playToServer(StatusOpenedPayload.TYPE, StatusOpenedPayload.STREAM_CODEC, ServerPayloadHandler::statusOpened);
        registrar.playToServer(QuestActionPayload.TYPE, QuestActionPayload.STREAM_CODEC, ServerPayloadHandler::questAction);
        registrar.playToServer(CoachTripPayload.TYPE, CoachTripPayload.STREAM_CODEC, ServerPayloadHandler::coachTrip);
        registrar.playToServer(StoragePayload.TYPE, StoragePayload.STREAM_CODEC, ServerPayloadHandler::storage);
        registrar.playToServer(QuestsSeenPayload.TYPE, QuestsSeenPayload.STREAM_CODEC, ServerPayloadHandler::questsSeen);
        registrar.playToServer(NpcQuestPayload.TYPE, NpcQuestPayload.STREAM_CODEC, ServerPayloadHandler::npcQuest);
        registrar.playToServer(com.orijua.mitofus.feature.board.BoardQuestPayload.TYPE, com.orijua.mitofus.feature.board.BoardQuestPayload.STREAM_CODEC,
                ServerPayloadHandler::boardQuest);
        registrar.playToServer(com.orijua.mitofus.feature.npc.ChiefWalkPayload.TYPE, com.orijua.mitofus.feature.npc.ChiefWalkPayload.STREAM_CODEC,
                ServerPayloadHandler::chiefWalk);
        // The handler only touches ClientBoardState (no client classes), so this is safe on a dedicated server.
        registrar.playToClient(com.orijua.mitofus.feature.board.BoardStatePayload.TYPE, com.orijua.mitofus.feature.board.BoardStatePayload.STREAM_CODEC,
                (payload, context) -> com.orijua.mitofus.feature.board.ClientBoardState.update(payload.state()));
        registrar.playToServer(NpcTradePayload.TYPE, NpcTradePayload.STREAM_CODEC, ServerPayloadHandler::npcTrade);
        registrar.playToServer(ManualForgePayload.TYPE, ManualForgePayload.STREAM_CODEC, ServerPayloadHandler::manualForge);
        registrar.playToServer(ManualSmeltPayload.TYPE, ManualSmeltPayload.STREAM_CODEC, ServerPayloadHandler::manualSmelt);
        registrar.playToServer(com.orijua.mitofus.feature.woodcutting.CutStrikePayload.TYPE,
                com.orijua.mitofus.feature.woodcutting.CutStrikePayload.STREAM_CODEC, ServerPayloadHandler::cutStrike);
        registrar.playToServer(ReadOrbePayload.TYPE, ReadOrbePayload.STREAM_CODEC, ServerPayloadHandler::readOrbeAurifero);
        registrar.playToServer(ApprenticeActionPayload.TYPE, ApprenticeActionPayload.STREAM_CODEC, ServerPayloadHandler::apprenticeAction);
        registrar.playToServer(TradeSellPayload.TYPE, TradeSellPayload.STREAM_CODEC, ServerPayloadHandler::tradeSell);
        registrar.playToServer(StartContestPayload.TYPE, StartContestPayload.STREAM_CODEC, ServerPayloadHandler::startContest);
        registrar.playToServer(OfferBuyPayload.TYPE, OfferBuyPayload.STREAM_CODEC, ServerPayloadHandler::offerBuy);
        registrar.playToServer(OfferRequestPayload.TYPE, OfferRequestPayload.STREAM_CODEC, ServerPayloadHandler::offerRequest);
        registrar.playToServer(SmithBuyPayload.TYPE, SmithBuyPayload.STREAM_CODEC, ServerPayloadHandler::smithBuy);
        registrar.playToServer(MerchantGearPayload.TYPE, MerchantGearPayload.STREAM_CODEC, ServerPayloadHandler::merchantGear);
        registrar.playToServer(MerchantCommodityPayload.TYPE, MerchantCommodityPayload.STREAM_CODEC, ServerPayloadHandler::merchantCommodity);
        // The two handlers below only touch the menu (no client classes), so they are safe on a dedicated server.
        registrar.playToClient(MerchantStatePayload.TYPE, MerchantStatePayload.STREAM_CODEC, (payload, context) -> {
            if (context.player().containerMenu instanceof GeneralMerchantMenu menu && menu.containerId == payload.containerId()) {
                menu.receive(payload.quote(), payload.message());
            }
        });
        registrar.playToClient(SmithShopStatePayload.TYPE, SmithShopStatePayload.STREAM_CODEC, (payload, context) -> {
            if (context.player().containerMenu instanceof SmithShopMenu menu && menu.containerId == payload.containerId()) {
                menu.receive(payload.offers(), payload.message());
            }
        });
        // The windows of the storekeeper and the coachman open when the server sends what they show.
        registrar.playToClient(StorageInfoPayload.TYPE, StorageInfoPayload.STREAM_CODEC,
                (payload, context) -> com.orijua.mitofus.feature.storage.client.StorageScreen.show(payload));
        registrar.playToClient(CoachInfoPayload.TYPE, CoachInfoPayload.STREAM_CODEC,
                (payload, context) -> com.orijua.mitofus.feature.coach.client.CoachScreen.show(payload));
        // The handler only touches ClientOffer (no client classes), so this is safe on a dedicated server.
        registrar.playToClient(OfferStatePayload.TYPE, OfferStatePayload.STREAM_CODEC,
                (payload, context) -> ClientOffer.update(payload.state()));
        // The handler only touches the definition overlay and codecs (no client classes), so this is safe on a dedicated server.
        registrar.playToClient(DefinitionsReloadPayload.TYPE, DefinitionsReloadPayload.STREAM_CODEC,
                (payload, context) -> com.orijua.mitofus.core.registry.ReloadableDefinitions.receive(payload.definitions(), context.player().registryAccess()));
        // The handler only touches ClientNotifications (no client classes), so this is safe on a dedicated server.
        registrar.playToClient(SystemNotificationPayload.TYPE, SystemNotificationPayload.STREAM_CODEC,
                (payload, context) -> ClientNotifications.receive(payload.notification()));
        // Visual cue events. The handler runs only on a client, so its client classes never load on a dedicated server.
        registrar.playToClient(com.orijua.mitofus.feature.vfx.VfxPayload.TYPE, com.orijua.mitofus.feature.vfx.VfxPayload.STREAM_CODEC,
                (payload, context) -> com.orijua.mitofus.feature.vfx.client.VfxPlayer.play(payload));
        // The number over a training dummy. The handler runs only on a client, like the one above.
        registrar.playToClient(com.orijua.mitofus.feature.training.TrainingHitPayload.TYPE, com.orijua.mitofus.feature.training.TrainingHitPayload.STREAM_CODEC,
                (payload, context) -> com.orijua.mitofus.feature.training.client.DamageNumbers.show(payload));
        // The look of a named weapon's arrow. The handler only touches the arrow's data (no client classes).
        registrar.playToClient(com.orijua.mitofus.feature.weapon.ArrowLooks.Payload.TYPE, com.orijua.mitofus.feature.weapon.ArrowLooks.Payload.STREAM_CODEC,
                (payload, context) -> com.orijua.mitofus.feature.weapon.ArrowLooks.receive(payload, context.player()));
    }
}
