package com.orijua.mitofus.gametest;

import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import com.orijua.mitofus.Mitofus;
import com.orijua.mitofus.core.config.SkillBalance;
import com.orijua.mitofus.core.registry.ModAttachments;
import com.orijua.mitofus.feature.npc.BlacksmithNpc;
import com.orijua.mitofus.feature.progression.ClassService;
import com.orijua.mitofus.feature.progression.ClassSlot;
import com.orijua.mitofus.feature.quest.QuestService;
import com.orijua.mitofus.feature.skill.MasteryRules;
import com.orijua.mitofus.feature.skill.PlayerSkills;
import com.orijua.mitofus.feature.skill.SkillMastery;
import com.orijua.mitofus.feature.skill.SkillService;
import com.orijua.mitofus.feature.talent.TalentService;
import com.orijua.mitofus.feature.vfx.VfxCue;
import com.orijua.mitofus.feature.vfx.VfxEvents;
import com.orijua.mitofus.feature.vfx.VfxPayload;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.protocol.common.ClientboundCustomPayloadPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** The private sounds of a talent click, a new mastery rank and a quest taken: once, and only for what really happened. */
@GameTestHolder(Mitofus.MODID)
@PrefixGameTestTemplate(false)
public final class ProgressFeedbackTests {
    private static final ResourceLocation SWORD = Mitofus.id("swordsman");
    private static final ResourceLocation SHARP_EDGE = Mitofus.id("sharp_edge");
    private static final ResourceLocation HEAVY_STRIKE_1 = Mitofus.id("heavy_strike_1");
    private static final ResourceLocation HEAVY_STRIKE_2 = Mitofus.id("heavy_strike_2");
    private static final ResourceLocation SWEEP = Mitofus.id("sweeping_strike");
    private static final ResourceLocation IRON_GUARD = Mitofus.id("iron_guard");
    private static final ResourceLocation FIREWOOD = Mitofus.id("smith_firewood");
    private static final ResourceLocation IRON = Mitofus.id("smith_iron");
    private static final List<ResourceLocation> CUES = List.of(TalentService.BOUGHT_CUE, TalentService.VARIANT_CUE,
            SkillService.MASTERY_RANK_CUE, QuestService.ACCEPTED_CUE, QuestService.REFUSED_CUE);
    private static final List<ResourceLocation> SILENT = List.of();

    private ProgressFeedbackTests() {
    }

    /** The progress cues sent while {@code body} runs; a cast's own cues are left out. */
    private static List<ResourceLocation> cues(Runnable body) {
        List<ResourceLocation> sent = new ArrayList<>();
        VfxEvents.recording(payload -> sent.add(payload.cue()), body);
        sent.retainAll(CUES);
        return sent;
    }

    /** Swaps the connection of a fake player for one that keeps the progress cues it is sent. */
    private static List<ResourceLocation> received(ServerPlayer player) {
        List<ResourceLocation> sent = new ArrayList<>();
        new ServerGamePacketListenerImpl(player.server, new Connection(PacketFlow.CLIENTBOUND), player,
                CommonListenerCookie.createInitial(player.getGameProfile(), false)) {
            @Override
            public void send(Packet<?> packet) {
                if (packet instanceof ClientboundCustomPayloadPacket custom && custom.payload() instanceof VfxPayload payload
                        && CUES.contains(payload.cue())) {
                    sent.add(payload.cue());
                }
            }
        };
        return sent;
    }

    private static ClassSlot slot(ServerPlayer player) {
        return ClassService.classes(player).slot(0).orElseThrow();
    }

    private static List<ResourceLocation> click(ServerPlayer player, ResourceLocation node) {
        return cues(() -> TalentService.click(player, 0, node));
    }

    // ---- Talents ----

    @GameTest(template = TestSupport.EMPTY)
    public static void aTalentSoundsWhenItIsBoughtAndNotWhenItIsRefused(GameTestHelper helper) {
        ServerPlayer player = TestSupport.fakePlayer(helper);
        helper.assertValueEqual(click(player, SHARP_EDGE), SILENT, "no class yet");
        ClassService.chooseClass(player, 0, SWORD);
        helper.assertValueEqual(click(player, HEAVY_STRIKE_1), SILENT, "a locked node");
        helper.assertValueEqual(click(player, SHARP_EDGE), List.of(TalentService.BOUGHT_CUE), "the purchase");
        ClassSlot bought = slot(player);
        helper.assertValueEqual(click(player, SHARP_EDGE), SILENT, "a node already owned");
        helper.assertValueEqual(click(player, HEAVY_STRIKE_1), SILENT, "no points left");
        helper.assertValueEqual(slot(player), bought, "refused clicks change nothing");
        helper.assertValueEqual(cues(() -> TalentService.refundAll(player)), SILENT, "a refund has its own page sound");
        helper.succeed();
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void aVariantSoundsOnceWhenBoughtAndOnEverySwitch(GameTestHelper helper) {
        ServerPlayer player = TestSupport.fakePlayer(helper);
        ClassService.chooseClass(player, 0, SWORD);
        ClassService.setClassLevel(player, 0, 100);
        helper.assertValueEqual(cues(() -> {
            for (ResourceLocation node : List.of(SHARP_EDGE, HEAVY_STRIKE_1, HEAVY_STRIKE_2)) {
                TalentService.buy(player, 0, node);
            }
        }), SILENT, "bought by a command");
        helper.assertValueEqual(click(player, SWEEP), List.of(TalentService.BOUGHT_CUE), "buying it also chooses it, with one sound");
        helper.assertTrue(slot(player).variant().filter(SWEEP::equals).isPresent(), "chosen");
        helper.assertValueEqual(click(player, SWEEP), List.of(TalentService.VARIANT_CUE), "switched off");
        helper.assertTrue(slot(player).variant().isEmpty(), "off");
        helper.assertValueEqual(click(player, SWEEP), List.of(TalentService.VARIANT_CUE), "switched on again");
        helper.assertTrue(slot(player).variant().filter(SWEEP::equals).isPresent(), "on");
        helper.succeed();
    }

    // ---- Mastery ----

    /** Casts Iron Guard with {@code uses} successful casts behind it; @return the cues of that cast. */
    private static List<ResourceLocation> castAfter(GameTestHelper helper, ServerPlayer player, int uses) {
        player.setData(ModAttachments.SKILL_MASTERY, new SkillMastery(Map.of(IRON_GUARD, uses)));
        player.setData(ModAttachments.MANA, 1000f);
        PlayerSkills skills = SkillService.get(player);
        player.setData(ModAttachments.PLAYER_SKILLS, skills.withCooldown(IRON_GUARD, player.level().getGameTime()));
        List<ResourceLocation> sent = cues(() -> SkillBalance.withOverride(new SkillBalance(0),
                () -> helper.assertValueEqual(SkillService.use(player, 0), SkillService.Result.SUCCESS, "the cast")));
        helper.assertValueEqual(player.getData(ModAttachments.SKILL_MASTERY).uses(IRON_GUARD), uses + 1, "one use counted");
        return sent;
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void masterySoundsOnANewRankAndNotOnEveryLevelOrCast(GameTestHelper helper) {
        ServerPlayer player = TestSupport.armedPlayer(helper);
        SkillService.learn(player, IRON_GUARD);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.IRON_SWORD));
        helper.assertValueEqual(castAfter(helper, player, 10), SILENT, "an ordinary cast");
        helper.assertValueEqual(castAfter(helper, player, MasteryRules.usesToReach(2) - 1), SILENT, "a new level in the same rank");
        for (int rank = 1; rank < MasteryRules.RANKS; rank++) {
            int first = MasteryRules.usesToReach(rank * MasteryRules.LEVELS_PER_RANK + 1);
            helper.assertValueEqual(castAfter(helper, player, first - 1), List.of(SkillService.MASTERY_RANK_CUE), "rank " + rank);
            helper.assertValueEqual(castAfter(helper, player, first), SILENT, "the cast after rank " + rank);
        }
        int before = player.getData(ModAttachments.SKILL_MASTERY).uses(IRON_GUARD);
        helper.assertValueEqual(cues(() -> SkillService.use(player, 0)), SILENT, "a cast on cooldown");
        helper.assertValueEqual(player.getData(ModAttachments.SKILL_MASTERY).uses(IRON_GUARD), before, "and it counts no use");
        helper.succeed();
    }

    // ---- Quests ----

    @GameTest(template = TestSupport.EMPTY)
    public static void aQuestSoundsWhenTakenAndWhenRefusedButNotTwice(GameTestHelper helper) {
        ServerPlayer player = TestSupport.fakePlayer(helper);
        BlacksmithNpc smith = TestSupport.smith(helper);
        accept(helper, player, FIREWOOD, null, QuestService.Result.TALK_TO_GIVER, List.of(QuestService.REFUSED_CUE));
        accept(helper, player, IRON, smith, QuestService.Result.NOT_AVAILABLE, List.of(QuestService.REFUSED_CUE));
        helper.assertTrue(QuestService.get(player).active().isEmpty(), "refusals start nothing");
        accept(helper, player, FIREWOOD, smith, QuestService.Result.SUCCESS, List.of(QuestService.ACCEPTED_CUE));
        accept(helper, player, FIREWOOD, smith, QuestService.Result.NOT_AVAILABLE, SILENT);
        helper.assertTrue(QuestService.get(player).isActive(FIREWOOD), "still held once");

        helper.assertValueEqual(cues(() -> QuestService.startOwnQuests(player)), SILENT, "quests that start on their own");
        player.getInventory().add(new ItemStack(Items.OAK_LOG, 64));
        helper.assertValueEqual(cues(() -> {
            QuestService.deliver(player, FIREWOOD, smith);
            QuestService.claim(player, FIREWOOD, smith);
        }), SILENT, "delivery and completion keep their own sounds");
        accept(helper, player, FIREWOOD, smith, QuestService.Result.NOT_AVAILABLE, List.of(QuestService.REFUSED_CUE));
        helper.succeed();
    }

    private static void accept(GameTestHelper helper, ServerPlayer player, ResourceLocation quest, Entity at, QuestService.Result result,
                               List<ResourceLocation> expected) {
        helper.assertValueEqual(cues(() -> helper.assertValueEqual(QuestService.accept(player, quest, at), result, quest + " at " + at)),
                expected, "cues of " + quest + ": " + result);
    }

    // ---- Audience and files ----

    /** A player standing next to the one who acts receives none of it. */
    @GameTest(template = TestSupport.EMPTY)
    public static void onlyTheActingPlayerHearsTheirProgress(GameTestHelper helper) {
        ServerPlayer player = TestSupport.fakePlayer(helper);
        ServerPlayer neighbour = TestSupport.fakePlayer(helper);
        BlacksmithNpc smith = TestSupport.smith(helper);
        ClassService.chooseClass(player, 0, SWORD);
        List<ResourceLocation> own = received(player);
        List<ResourceLocation> others = received(neighbour);
        try {
            helper.getLevel().addNewPlayer(player);
            helper.getLevel().addNewPlayer(neighbour);
            TalentService.click(player, 0, SHARP_EDGE);
            QuestService.accept(player, IRON, smith);
            QuestService.accept(player, FIREWOOD, smith);
        } finally {
            List.of(player, neighbour).forEach(each -> helper.getLevel().removePlayerImmediately(each, Entity.RemovalReason.DISCARDED));
        }
        helper.assertValueEqual(own, List.of(TalentService.BOUGHT_CUE, QuestService.REFUSED_CUE, QuestService.ACCEPTED_CUE), "the player's own");
        helper.assertValueEqual(others, SILENT, "the neighbour");
        helper.succeed();
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void theProgressCuesDecodeAndTheirSoundsExist(GameTestHelper helper) {
        for (ResourceLocation id : CUES) {
            VfxCue cue = cue(id);
            helper.assertTrue(cue.layers().isEmpty() && cue.sounds().size() == 1, id + " is one sound and nothing drawn");
            ResourceLocation event = cue.sounds().get(0).event();
            helper.assertTrue(BuiltInRegistries.SOUND_EVENT.containsKey(event), id + ": unknown sound " + event);
        }
        helper.succeed();
    }

    private static VfxCue cue(ResourceLocation id) {
        try (InputStreamReader reader = new InputStreamReader(ProgressFeedbackTests.class.getResourceAsStream(
                "/assets/" + id.getNamespace() + "/vfx/" + id.getPath() + ".json"), StandardCharsets.UTF_8)) {
            return VfxCue.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseReader(reader)).getOrThrow(IllegalStateException::new);
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }
}
