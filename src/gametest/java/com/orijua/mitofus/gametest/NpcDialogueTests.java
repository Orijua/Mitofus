package com.orijua.mitofus.gametest;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import com.orijua.mitofus.Mitofus;
import com.orijua.mitofus.core.registry.Definitions;
import com.orijua.mitofus.core.registry.ModBlocks;
import com.orijua.mitofus.core.registry.ModDatapackRegistries;
import com.orijua.mitofus.core.registry.ModEntities;
import com.orijua.mitofus.feature.board.BoardState;
import com.orijua.mitofus.feature.board.CommissionBoards;
import com.orijua.mitofus.feature.coach.CoachInfoPayload;
import com.orijua.mitofus.feature.dialogue.DialogueDefinition;
import com.orijua.mitofus.feature.dialogue.NpcDialogue;
import com.orijua.mitofus.feature.dialogue.NpcGreeting;
import com.orijua.mitofus.feature.economy.Wallet;
import com.orijua.mitofus.feature.eibar.EibarStory;
import com.orijua.mitofus.feature.eibar.VelascoContest;
import com.orijua.mitofus.feature.eibar.VelascoNpc;
import com.orijua.mitofus.feature.npc.BlacksmithNpc;
import com.orijua.mitofus.feature.npc.VillageChiefNpc;
import com.orijua.mitofus.feature.quest.QuestService;
import com.orijua.mitofus.feature.quest.goal.GoalTracker;
import com.orijua.mitofus.feature.sancho.SanchoStory;
import com.orijua.mitofus.feature.storage.StorageInfoPayload;
import com.orijua.mitofus.feature.storage.StorageRules;
import com.orijua.mitofus.feature.vfx.VfxCue;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

/**
 * What the chief, Smith, the storekeeper, the coachman and Velasco say when their window opens (#430, #457): the data is valid
 * and localized, the line follows the player's own state, the board or what the service window was sent, and talking changes
 * nothing. The board is one state for the whole server, so the test that moves
 * it runs in a batch of its own and forgets the board when it ends.
 */
@GameTestHolder(Mitofus.MODID)
@PrefixGameTestTemplate(false)
public final class NpcDialogueTests {
    private static final String LANG = "assets/" + Mitofus.MODID + "/lang/";
    private static final ResourceLocation FIREWOOD = Mitofus.id("smith_firewood");
    private static final String CHIEF_GREETING = "dialogue.mitofus.village_chief.greeting";
    private static final String CHIEF_BOARD = "dialogue.mitofus.village_chief.board_standing";
    private static final String SMITH_GREETING = "dialogue.mitofus.blacksmith.greeting";
    private static final String SMITH_READY = "dialogue.mitofus.blacksmith.quest_ready";
    private static final String KEEPER_GREETING = "dialogue.mitofus.storekeeper.greeting";
    private static final String KEEPER_POOR = "dialogue.mitofus.storekeeper.storage_unaffordable";
    private static final String COACH_GREETING = "dialogue.mitofus.coachman.greeting";
    private static final String COACH_NO_ROAD = "dialogue.mitofus.coachman.no_destination";
    private static final String COACH_POOR = "dialogue.mitofus.coachman.unaffordable";
    private static final String VELASCO = "dialogue.mitofus.velasco.";

    private NpcDialogueTests() {
    }

    /** The five NPCs have dialogue data, every key it names is in both languages, and anything else has none. */
    @GameTest(template = TestSupport.EMPTY)
    public static void dialogueDataIsLocalizedAndOnlyForItsNpcs(GameTestHelper helper) {
        JsonObject en = json(LANG + "en_us.json");
        JsonObject es = json(LANG + "es_es.json");
        Map<ResourceLocation, DialogueDefinition> all = Definitions.entries(helper.getLevel().registryAccess(), ModDatapackRegistries.DIALOGUE);
        Set<EntityType<?>> npcs = new java.util.HashSet<>();
        Set<String> missing = new TreeSet<>();
        for (DialogueDefinition dialogue : all.values()) {
            npcs.add(dialogue.npc());
            for (String key : dialogue.keys()) {
                if (!en.has(key)) {
                    missing.add("en_us " + key);
                }
                if (!es.has(key)) {
                    missing.add("es_es " + key);
                }
            }
        }
        helper.assertTrue(missing.isEmpty(), "missing: " + missing);
        helper.assertTrue(npcs.equals(Set.of(ModEntities.VILLAGE_CHIEF.get(), ModEntities.BLACKSMITH.get(), ModEntities.STOREKEEPER.get(),
                ModEntities.COACHMAN.get(), ModEntities.VELASCO.get(), ModEntities.EXPLORER.get())),
                "the chief, Smith, the storekeeper, the coachman, Velasco and the explorer: " + npcs);
        ServerPlayer player = TestSupport.fakePlayer(helper);
        helper.assertTrue(NpcDialogue.line(player, ModEntities.MENCIA.get()).isEmpty(), "an NPC with no file keeps its window as it is");
        helper.succeed();
    }

    /** The five NPCs greet with their own cue, a registered sound; an NPC with no dialogue data (the Conde Nuño, Mencia) does not. */
    @GameTest(template = TestSupport.EMPTY)
    public static void onlyNpcsWithDialogueGreet(GameTestHelper helper) {
        ServerPlayer player = TestSupport.fakePlayer(helper);
        for (EntityType<?> npc : List.of(ModEntities.VILLAGE_CHIEF.get(), ModEntities.BLACKSMITH.get(), ModEntities.STOREKEEPER.get(),
                ModEntities.COACHMAN.get(), ModEntities.VELASCO.get())) {
            String name = BuiltInRegistries.ENTITY_TYPE.getKey(npc).getPath();
            ResourceLocation id = NpcGreeting.cue(player, npc).orElseThrow();
            helper.assertTrue(id.equals(Mitofus.id("greeting/" + name)), name + " greets with " + id);
            VfxCue cue = VfxCue.CODEC.parse(JsonOps.INSTANCE, json("assets/" + id.getNamespace() + "/vfx/" + id.getPath() + ".json")).getOrThrow();
            for (VfxCue.Sound sound : cue.sounds()) {
                helper.assertTrue(BuiltInRegistries.SOUND_EVENT.containsKey(sound.event()), name + " names no known sound: " + sound.event());
            }
        }
        for (EntityType<?> npc : List.of(ModEntities.CONDE_NUNO.get(), ModEntities.MENCIA.get())) {
            helper.assertTrue(NpcGreeting.cue(player, npc).isEmpty(), npc + " has no greeting");
        }
        helper.succeed();
    }

    /** A variant must name one of the known situations; anything else is refused when the data loads. */
    @GameTest(template = TestSupport.EMPTY)
    public static void anUnknownSituationIsRefused(GameTestHelper helper) {
        String good = "{\"npc\": \"mitofus:blacksmith\", \"greeting\": \"a\", \"variants\": [{\"when\": \"quest_ready\", \"text\": \"b\"}]}";
        String bad = "{\"npc\": \"mitofus:blacksmith\", \"greeting\": \"a\", \"variants\": [{\"when\": \"first_visit\", \"text\": \"b\"}]}";
        String bare = "{\"npc\": \"mitofus:blacksmith\", \"greeting\": \"a\"}";
        helper.assertTrue(parse(good).result().isPresent(), "a known situation");
        helper.assertTrue(parse(bad).error().isPresent(), "an unknown situation");
        helper.assertTrue(parse(bare).result().map(DialogueDefinition::variants).filter(java.util.List::isEmpty).isPresent(),
                "variants are optional");
        String quest = "{\"npc\": \"mitofus:velasco\", \"greeting\": \"a\", \"variants\": [{\"when\": \"quest_active\", \"quest\": \"mitofus:velascos_rage\", \"text\": \"b\"}]}";
        String noQuest = "{\"npc\": \"mitofus:velasco\", \"greeting\": \"a\", \"variants\": [{\"when\": \"quest_completed\", \"text\": \"b\"}]}";
        String strayQuest = "{\"npc\": \"mitofus:storekeeper\", \"greeting\": \"a\", \"variants\": [{\"when\": \"storage_unaffordable\", \"quest\": \"mitofus:velascos_rage\", \"text\": \"b\"}]}";
        helper.assertTrue(parse(quest).result().isPresent(), "a quest situation with its quest");
        helper.assertTrue(parse(noQuest).error().isPresent(), "a quest situation needs its quest");
        helper.assertTrue(parse(strayQuest).error().isPresent(), "a service situation takes no quest");
        helper.succeed();
    }

    /**
     * The chief points to the board only while it stands; with no board, a destroyed one or one waiting for his commissions, he
     * greets as usual.
     */
    @GameTest(template = TestSupport.EMPTY, batch = "npc_dialogue_board")
    public static void theChiefLineFollowsTheBoard(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        CommissionBoards.forget(level.getServer());
        ServerPlayer player = TestSupport.fakePlayer(helper);
        EntityType<?> chief = ModEntities.VILLAGE_CHIEF.get();
        try {
            helper.assertTrue(key(player, chief).equals(CHIEF_GREETING), "NONE: " + key(player, chief));
            BlockPos board = board(helper, 2, 1, 0);
            CommissionBoards.record(level, board);
            helper.assertTrue(CommissionBoards.state(level.getServer()) == BoardState.STANDING, "standing");
            helper.assertTrue(key(player, chief).equals(CHIEF_BOARD), "STANDING: " + key(player, chief));
            level.removeBlock(board, false);
            helper.assertTrue(CommissionBoards.state(level.getServer()) == BoardState.GONE, "gone");
            helper.assertTrue(key(player, chief).equals(CHIEF_GREETING), "GONE: " + key(player, chief));
            CommissionBoards.adopt(level, board(helper, 3, 1, 0));
            helper.assertTrue(CommissionBoards.state(level.getServer()) == BoardState.WAITING, "waiting");
            helper.assertTrue(key(player, chief).equals(CHIEF_GREETING), "WAITING: " + key(player, chief));
            helper.assertTrue(key(player, ModEntities.BLACKSMITH.get()).equals(SMITH_GREETING), "Smith does not care about the board");
        } finally {
            CommissionBoards.forget(level.getServer());
        }
        helper.succeed();
    }

    /** Smith asks for his due only from the player whose quest of his is ready; someone else hears the greeting. */
    @GameTest(template = TestSupport.EMPTY)
    public static void smithNoticesAReadyQuestOfHisOwn(GameTestHelper helper) {
        ServerPlayer player = TestSupport.fakePlayer(helper);
        ServerPlayer other = TestSupport.fakePlayer(helper);
        BlacksmithNpc smith = TestSupport.smith(helper);
        EntityType<?> type = ModEntities.BLACKSMITH.get();
        helper.assertTrue(key(player, type).equals(SMITH_GREETING), "no quest yet");
        QuestService.accept(player, FIREWOOD, smith);
        player.getInventory().add(new ItemStack(Items.OAK_LOG, 40));
        QuestService.deliver(player, FIREWOOD, smith);
        helper.assertTrue(key(player, type).equals(SMITH_GREETING), "40 of 64 is not ready");
        player.getInventory().add(new ItemStack(Items.OAK_LOG, 24));
        QuestService.deliver(player, FIREWOOD, smith);
        helper.assertTrue(key(player, type).equals(SMITH_READY), "ready to claim: " + key(player, type));
        helper.assertTrue(key(other, type).equals(SMITH_GREETING), "another player's quest is not theirs");
        QuestService.claim(player, FIREWOOD, smith);
        helper.assertTrue(key(player, type).equals(SMITH_GREETING), "claimed, back to the greeting");
        helper.succeed();
    }

    /** Right-clicking the chief or Smith accepts nothing, starts no walk and opens no shop. */
    @GameTest(template = TestSupport.EMPTY)
    public static void talkingChangesNothing(GameTestHelper helper) {
        ServerPlayer player = TestSupport.fakePlayer(helper);
        VillageChiefNpc chief = TestSupport.chief(helper);
        BlacksmithNpc smith = helper.spawn(ModEntities.BLACKSMITH.get(), 2, 1, 1);
        Map<ResourceLocation, Integer> before = Map.copyOf(QuestService.get(player).active());
        chief.interact(player, InteractionHand.MAIN_HAND);
        smith.interact(player, InteractionHand.MAIN_HAND);
        helper.assertTrue(QuestService.get(player).active().equals(before), "no quest accepted: " + QuestService.get(player).active());
        helper.assertTrue(chief.walk() == null, "no walk");
        helper.assertFalse(smith.isTrading(), "no shop");
        helper.succeed();
    }

    /**
     * The storekeeper speaks of money only when the purchase his window offers (the storage, or one more row) is beyond this
     * player's purse; at the most rows, or with coins enough, he greets. Each player's line comes from their own window and purse.
     */
    @GameTest(template = TestSupport.EMPTY)
    public static void theStorekeeperLineFollowsTheOfferAndThePurse(GameTestHelper helper) {
        ServerPlayer poor = TestSupport.fakePlayer(helper);
        ServerPlayer rich = TestSupport.fakePlayer(helper);
        Wallet.add(rich, StorageRules.openCost() + StorageRules.nextRowCost(StorageRules.FIRST_ROWS));
        EntityType<?> keeper = ModEntities.STOREKEEPER.get();
        StorageInfoPayload none = new StorageInfoPayload(0, 0, 0, StorageRules.openCost(), -1L);
        StorageInfoPayload rows = new StorageInfoPayload(0, StorageRules.FIRST_ROWS, 0, StorageRules.openCost(),
                StorageRules.nextRowCost(StorageRules.FIRST_ROWS));
        StorageInfoPayload full = new StorageInfoPayload(0, StorageRules.MAX_ROWS, 0, StorageRules.openCost(), -1L);
        helper.assertTrue(key(poor, keeper, none.dialogueFacts(poor)).equals(KEEPER_POOR), "cannot buy the storage");
        helper.assertTrue(key(rich, keeper, none.dialogueFacts(rich)).equals(KEEPER_GREETING), "can buy the storage");
        helper.assertTrue(key(poor, keeper, rows.dialogueFacts(poor)).equals(KEEPER_POOR), "cannot buy a row");
        helper.assertTrue(key(rich, keeper, rows.dialogueFacts(rich)).equals(KEEPER_GREETING), "can buy a row");
        helper.assertTrue(key(poor, keeper, full.dialogueFacts(poor)).equals(KEEPER_GREETING), "nothing left to buy");
        helper.assertTrue(key(poor, keeper).equals(KEEPER_GREETING), "with no window facts, the greeting");
        helper.succeed();
    }

    /** The coachman says when there is no road from here, or when the player can pay none of the fares; otherwise he greets. */
    @GameTest(template = TestSupport.EMPTY)
    public static void theCoachmanLineFollowsTheRoadsAndThePurse(GameTestHelper helper) {
        ServerPlayer poor = TestSupport.fakePlayer(helper);
        ServerPlayer rich = TestSupport.fakePlayer(helper);
        Wallet.add(rich, 30);
        EntityType<?> coachman = ModEntities.COACHMAN.get();
        CoachInfoPayload noRoad = new CoachInfoPayload(0, List.of(), List.of());
        CoachInfoPayload roads = new CoachInfoPayload(0, List.of("eibar", "covadonga"), List.of(30L, 500L));
        helper.assertTrue(key(poor, coachman, noRoad.dialogueFacts(poor)).equals(COACH_NO_ROAD), "no road, poor");
        helper.assertTrue(key(rich, coachman, noRoad.dialogueFacts(rich)).equals(COACH_NO_ROAD), "no road, rich");
        helper.assertTrue(key(poor, coachman, roads.dialogueFacts(poor)).equals(COACH_POOR), "no fare paid");
        helper.assertTrue(key(rich, coachman, roads.dialogueFacts(rich)).equals(COACH_GREETING), "one fare is enough");
        helper.succeed();
    }

    /**
     * Velasco's line follows the stage of his story the player can already see in his window, the latest first, and never the
     * stage of another player.
     */
    @GameTest(template = TestSupport.EMPTY)
    public static void velascoLineFollowsTheVisibleStory(GameTestHelper helper) {
        ServerPlayer player = TestSupport.fakePlayer(helper);
        ServerPlayer other = TestSupport.fakePlayer(helper);
        VelascoNpc velasco = helper.spawn(ModEntities.VELASCO.get(), 1, 1, 2);
        EntityType<?> type = ModEntities.VELASCO.get();
        GoalTracker.milestone(player, SanchoStory.READ);
        velasco.interact(player, InteractionHand.MAIN_HAND);
        helper.assertTrue(key(player, type).equals(VELASCO + "greeting"), "heard, nothing taken yet: " + key(player, type));
        helper.assertTrue(QuestService.accept(player, EibarStory.VELASCOS_RAGE, velasco) == QuestService.Result.SUCCESS, "rage accepted");
        helper.assertTrue(key(player, type).equals(VELASCO + "rage_active"), "rage active: " + key(player, type));
        helper.assertTrue(key(other, type).equals(VELASCO + "greeting"), "another player's story is not theirs");
        TestSupport.completed(player, EibarStory.VELASCOS_RAGE.getPath());
        helper.assertTrue(key(player, type).equals(VELASCO + "rage_done"), "rage done: " + key(player, type));
        helper.assertTrue(QuestService.accept(player, VelascoContest.VELASCOS_CONTEST, velasco) == QuestService.Result.SUCCESS, "contest accepted");
        helper.assertTrue(key(player, type).equals(VELASCO + "contest_active"), "contest active: " + key(player, type));
        TestSupport.completed(player, VelascoContest.VELASCOS_CONTEST.getPath());
        helper.assertTrue(key(player, type).equals(VELASCO + "contest_done"), "contest done: " + key(player, type));
        helper.succeed();
    }

    private static String key(ServerPlayer player, EntityType<?> npc, Set<DialogueDefinition.When> known) {
        Component line = NpcDialogue.line(player, npc, known).orElseThrow();
        return ((TranslatableContents) line.getContents()).getKey();
    }

    private static String key(ServerPlayer player, EntityType<?> npc) {
        Component line = NpcDialogue.line(player, npc).orElseThrow();
        return ((TranslatableContents) line.getContents()).getKey();
    }

    private static BlockPos board(GameTestHelper helper, int x, int y, int z) {
        BlockPos pos = helper.absolutePos(new BlockPos(x, y, z));
        helper.getLevel().setBlockAndUpdate(pos, ModBlocks.COMMISSION_BOARD.get().defaultBlockState());
        return pos;
    }

    private static com.mojang.serialization.DataResult<DialogueDefinition> parse(String json) {
        return DialogueDefinition.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString(json));
    }

    private static JsonObject json(String resource) {
        try (InputStream in = NpcDialogueTests.class.getClassLoader().getResourceAsStream(resource)) {
            if (in == null) {
                throw new IllegalStateException("Missing " + resource);
            }
            return JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
        } catch (IOException e) {
            throw new IllegalStateException(resource, e);
        }
    }
}
