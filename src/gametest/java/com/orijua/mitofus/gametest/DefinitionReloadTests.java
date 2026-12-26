package com.orijua.mitofus.gametest;

import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import com.orijua.mitofus.Mitofus;
import com.orijua.mitofus.core.registry.DefinitionOverlay;
import com.orijua.mitofus.core.registry.ModAttachments;
import com.orijua.mitofus.core.registry.ModDatapackRegistries;
import com.orijua.mitofus.core.registry.ReloadableDefinitions;
import com.orijua.mitofus.feature.progression.ProgressionService;
import com.orijua.mitofus.feature.skill.SkillDefinition;
import com.orijua.mitofus.feature.skill.SkillService;
import net.minecraft.core.RegistryAccess;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.resources.RegistryOps;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import net.minecraft.network.chat.Component;
import net.minecraft.server.packs.PackLocationInfo;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.PathPackResources;
import net.minecraft.server.packs.repository.PackSource;
import net.minecraft.server.packs.resources.MultiPackResourceManager;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.OnDatapackSyncEvent;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.List;
import java.util.Optional;
import java.util.Map;

/**
 * What {@code /reload} does to skill and passive definitions. Each test swaps the server's definitions as a reload would and
 * puts the shipped ones back before it ends; they run to the end in one tick, so no other test sees the swap.
 */
@GameTestHolder(Mitofus.MODID)
@PrefixGameTestTemplate(false)
public final class DefinitionReloadTests {
    private static final ResourceLocation WAR_CRY = Mitofus.id("war_cry");
    private static final ResourceLocation FLAME_BOLT = Mitofus.id("flame_bolt");
    private static final ResourceLocation IRON_GUARD = Mitofus.id("iron_guard");
    private static final ResourceLocation ADDED = Mitofus.id("reload_added");

    private static final String BUFF = "{\"type\":\"self_buff\",\"effects\":[{\"id\":\"minecraft:strength\",\"amplifier\":0,\"duration\":200}]}";

    private DefinitionReloadTests() {
    }

    private static String skillJson(String name, String extra) {
        return "{\"name\":{\"text\":\"" + name + "\"},\"mana_cost\":1,\"cooldown_ticks\":1,\"effects\":[" + BUFF + "]" + extra + "}";
    }

    private static Map<ResourceKey<?>, Map<ResourceLocation, JsonElement>> shipped(GameTestHelper helper) {
        Map<ResourceKey<?>, Map<ResourceLocation, JsonElement>> files = new HashMap<>();
        ReloadableDefinitions.read(helper.getLevel().getServer().getResourceManager())
                .forEach((key, map) -> files.put(key, new HashMap<>(map)));
        return files;
    }

    private static Map<ResourceLocation, JsonElement> skills(Map<ResourceKey<?>, Map<ResourceLocation, JsonElement>> files) {
        return files.get(ModDatapackRegistries.SKILL);
    }

    private static SkillDefinition skill(GameTestHelper helper, ResourceLocation id) {
        return com.orijua.mitofus.core.registry.Definitions.get(helper.getLevel(), ModDatapackRegistries.SKILL, id).orElse(null);
    }

    private static void reload(GameTestHelper helper, ServerPlayer player, Map<ResourceKey<?>, Map<ResourceLocation, JsonElement>> files) {
        RegistryAccess access = helper.getLevel().registryAccess();
        ReloadableDefinitions.apply(files, access);
        ReloadableDefinitions.reconcile(player);
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void reloadedPassiveAppearsChangesAndGoesAwayWithoutLosingTheSkill(GameTestHelper helper) {
        ServerPlayer player = TestSupport.fakePlayer(helper);
        try {
            helper.assertTrue(SkillService.learn(player, WAR_CRY) && SkillService.learn(player, IRON_GUARD), "both skills are learned");
            float base = ProgressionService.maxMana(player);
            player.setData(ModAttachments.MANA, base);

            // The shipped files, with War Cry given a passive and renamed, an extra skill added and Iron Guard removed.
            Map<ResourceKey<?>, Map<ResourceLocation, JsonElement>> files = shipped(helper);
            skills(files).put(WAR_CRY, JsonParser.parseString(skillJson("War Cry (reloaded)",
                    ",\"passive\":{\"bonuses\":[{\"type\":\"max_mana\",\"amount\":30}]}")));
            skills(files).put(ADDED, JsonParser.parseString(skillJson("Added", "")));
            skills(files).remove(IRON_GUARD);
            reload(helper, player, files);

            helper.assertTrue(ProgressionService.maxMana(player) == base + 30, "the passive adds 30 maximum mana, got " + ProgressionService.maxMana(player));
            helper.assertTrue("War Cry (reloaded)".equals(skill(helper, WAR_CRY).name().getString()), "the changed name is in force");
            helper.assertTrue(skill(helper, ADDED) != null, "the added definition exists");
            helper.assertTrue(skill(helper, IRON_GUARD) == null, "the removed definition is gone");
            helper.assertTrue(SkillService.get(player).knows(IRON_GUARD) && SkillService.get(player).knows(WAR_CRY),
                    "learned skills are kept, even the one without a definition");
            helper.assertTrue(SkillService.get(player).slot(1).filter(IRON_GUARD::equals).isPresent(), "and so is its slot");
            helper.assertTrue(SkillService.learn(player, ADDED), "the added skill can be learned in the same session");

            // Reloading the same files again must not add the bonus twice.
            reload(helper, player, files);
            helper.assertTrue(ProgressionService.maxMana(player) == base + 30, "a second reload adds nothing");

            // The shipped files come back: only the passive's own contribution leaves.
            reload(helper, player, shipped(helper));
            helper.assertTrue(ProgressionService.maxMana(player) == base, "the maximum is back to " + base + ", got " + ProgressionService.maxMana(player));
            helper.assertTrue(player.getData(ModAttachments.MANA) <= base, "the mana is not above the new ceiling");
            helper.assertTrue(!"War Cry (reloaded)".equals(skill(helper, WAR_CRY).name().getString()), "the shipped name is back");
            helper.assertTrue(skill(helper, IRON_GUARD) != null && skill(helper, ADDED) == null, "removed returns, added leaves");
            helper.assertTrue(SkillService.get(player).knows(IRON_GUARD), "Iron Guard was never forgotten");
            helper.succeed();
        } finally {
            DefinitionOverlay.clearServer();
        }
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void reloadedConditionIsEnforcedAndThenRemoved(GameTestHelper helper) {
        ServerPlayer player = TestSupport.armedPlayer(helper);
        try {
            helper.assertTrue(SkillService.learn(player, FLAME_BOLT), "flame_bolt is defined");
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.IRON_SWORD));
            player.setData(ModAttachments.MANA, 1000f);

            Map<ResourceKey<?>, Map<ResourceLocation, JsonElement>> files = shipped(helper);
            skills(files).put(FLAME_BOLT, JsonParser.parseString(skillJson("Flame Bolt (reloaded)", ",\"conditions\":[{\"type\":\"while_sneaking\"}]")));
            reload(helper, player, files);
            helper.assertTrue(SkillService.use(player, 0) == SkillService.Result.CONDITION_UNMET, "standing, the cast is refused");
            helper.assertTrue(player.getData(ModAttachments.SKILL_MASTERY).uses(FLAME_BOLT) == 0, "and no use is counted");

            reload(helper, player, shipped(helper));
            helper.assertTrue(skill(helper, FLAME_BOLT).conditions().isEmpty(), "the condition is gone");
            SkillService.Result result = SkillService.use(player, 0);
            helper.assertTrue(result == SkillService.Result.SUCCESS, "an ordinary cast succeeds again, got " + result);
            // The use counts once the bolts are gone: until then it is not known whether they hit a training dummy.
            helper.getLevel().getEntitiesOfClass(net.minecraft.world.entity.projectile.SmallFireball.class, player.getBoundingBox().inflate(4),
                    bolt -> bolt.getOwner() == player).forEach(net.minecraft.world.entity.Entity::discard);
            helper.runAfterDelay(2, () -> {
                helper.assertTrue(player.getData(ModAttachments.SKILL_MASTERY).uses(FLAME_BOLT) == 1, "and counts its use");
                helper.succeed();
            });
        } finally {
            DefinitionOverlay.clearServer();
        }
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void aBrokenFileKeepsTheDefinitionInForce(GameTestHelper helper) {
        ServerPlayer player = TestSupport.fakePlayer(helper);
        try {
            Map<ResourceKey<?>, Map<ResourceLocation, JsonElement>> files = shipped(helper);
            skills(files).put(WAR_CRY, JsonParser.parseString(skillJson("Good edit", "")));
            reload(helper, player, files);
            helper.assertTrue("Good edit".equals(skill(helper, WAR_CRY).name().getString()), "the edit is in force");

            skills(files).put(WAR_CRY, JsonParser.parseString("{\"name\":{\"text\":\"No effects\"}}"));
            skills(files).put(FLAME_BOLT, JsonParser.parseString(skillJson("Edited at the same time", "")));
            reload(helper, player, files);
            helper.assertTrue("Good edit".equals(skill(helper, WAR_CRY).name().getString()), "the broken file leaves the last good definition");
            helper.assertTrue("Edited at the same time".equals(skill(helper, FLAME_BOLT).name().getString()), "the other files still load");
            helper.succeed();
        } finally {
            DefinitionOverlay.clearServer();
        }
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void theClientReceivesTheReloadedDefinitions(GameTestHelper helper) {
        ServerPlayer player = TestSupport.fakePlayer(helper);
        try {
            Map<ResourceKey<?>, Map<ResourceLocation, JsonElement>> files = shipped(helper);
            skills(files).put(WAR_CRY, JsonParser.parseString(skillJson("War Cry (synced)",
                    ",\"passive\":{\"bonuses\":[{\"type\":\"max_mana\",\"amount\":30}]}")));
            skills(files).remove(IRON_GUARD);
            reload(helper, player, files);

            CompoundTag sent = ReloadableDefinitions.encode(RegistryOps.create(NbtOps.INSTANCE, helper.getLevel().registryAccess()));
            ReloadableDefinitions.receive(sent, helper.getLevel().registryAccess());
            Map<ResourceLocation, SkillDefinition> clientSkills = DefinitionOverlay.of(true, ModDatapackRegistries.SKILL).orElseThrow();
            helper.assertTrue("War Cry (synced)".equals(clientSkills.get(WAR_CRY).name().getString()), "the client shows the new name");
            helper.assertTrue(clientSkills.get(WAR_CRY).passive().isPresent(), "and the passive");
            helper.assertTrue(!clientSkills.containsKey(IRON_GUARD), "and the removal");
            helper.assertTrue(clientSkills.size() == DefinitionOverlay.of(false, ModDatapackRegistries.SKILL).orElseThrow().size(),
                    "the client holds the same set as the server");

            DefinitionOverlay.clearClient();
            helper.assertTrue(DefinitionOverlay.of(true, ModDatapackRegistries.SKILL).isEmpty(), "leaving the world clears it");
            helper.succeed();
        } finally {
            DefinitionOverlay.clearServer();
            DefinitionOverlay.clearClient();
        }
    }

    /** Reads skill files from a throwaway datapack, the same way a reload reads them from the resource manager. */
    private static Map<ResourceKey<?>, Map<ResourceLocation, JsonElement>> readFromPack(Map<String, String> skillFiles) throws IOException {
        Path root = Files.createTempDirectory("mitofus-reload-test");
        Path dir = Files.createDirectories(root.resolve("data/mitofus/mitofus/skill"));
        for (Map.Entry<String, String> file : skillFiles.entrySet()) {
            Files.writeString(dir.resolve(file.getKey() + ".json"), file.getValue());
        }
        PackLocationInfo info = new PackLocationInfo("mitofus_reload_test", Component.literal("test"), PackSource.BUILT_IN, Optional.empty());
        try (PathPackResources pack = new PathPackResources(info, root);
             MultiPackResourceManager manager = new MultiPackResourceManager(PackType.SERVER_DATA, List.of(pack))) {
            return ReloadableDefinitions.read(manager);
        }
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void aFileWithBrokenSyntaxIsNotTakenForADeletion(GameTestHelper helper) {
        ServerPlayer player = TestSupport.fakePlayer(helper);
        try {
            reload(helper, player, shipped(helper));
            String shippedName = skill(helper, WAR_CRY).name().getString();

            Map<ResourceKey<?>, Map<ResourceLocation, JsonElement>> files = readFromPack(Map.of(
                    "war_cry", "{ this is not json",
                    "flame_bolt", skillJson("Edited", "")));
            helper.assertTrue(skills(files).containsKey(WAR_CRY), "the unreadable file is still present in what was read");
            reload(helper, player, files);
            helper.assertTrue(skill(helper, WAR_CRY) != null && shippedName.equals(skill(helper, WAR_CRY).name().getString()),
                    "the unreadable file leaves the last good definition");
            helper.assertTrue("Edited".equals(skill(helper, FLAME_BOLT).name().getString()), "a valid file beside it loads");
            helper.assertTrue(skill(helper, IRON_GUARD) == null, "an id with no file at all is removed");
            helper.succeed();
        } catch (IOException e) {
            throw new AssertionError(e);
        } finally {
            DefinitionOverlay.clearServer();
        }
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void aFileWhoseConditionsAreNotMetIsLeftOut(GameTestHelper helper) {
        ServerPlayer player = TestSupport.fakePlayer(helper);
        try {
            String off = skillJson("Off", ",\"neoforge:conditions\":[{\"type\":\"neoforge:false\"}]");
            String on = skillJson("On", ",\"neoforge:conditions\":[{\"type\":\"neoforge:true\"}]");
            reload(helper, player, readFromPack(Map.of("war_cry", off, "flame_bolt", on, "reload_added", off)));
            helper.assertTrue(skill(helper, WAR_CRY) == null, "a file disabled by a condition is absent, as at world load");
            helper.assertTrue(skill(helper, ADDED) == null, "also when it is new");
            helper.assertTrue(skill(helper, FLAME_BOLT) != null && "On".equals(skill(helper, FLAME_BOLT).name().getString()),
                    "a file whose condition holds loads");
            helper.succeed();
        } catch (IOException e) {
            throw new AssertionError(e);
        } finally {
            DefinitionOverlay.clearServer();
        }
    }

    /** A reload whose later listeners fail never announces itself, so what it read must not be in force. */
    @GameTest(template = TestSupport.EMPTY)
    public static void readDefinitionsOnlyCountOnceTheReloadHasSucceeded(GameTestHelper helper) {
        ServerPlayer player = TestSupport.fakePlayer(helper);
        try {
            Map<ResourceKey<?>, Map<ResourceLocation, JsonElement>> files = shipped(helper);
            skills(files).put(WAR_CRY, JsonParser.parseString(skillJson("Staged only", "")));
            ReloadableDefinitions.stage(files, helper.getLevel().registryAccess());
            helper.assertTrue(DefinitionOverlay.of(false, ModDatapackRegistries.SKILL).isEmpty()
                    && !"Staged only".equals(skill(helper, WAR_CRY).name().getString()), "staged definitions are not in force yet");

            NeoForge.EVENT_BUS.post(new OnDatapackSyncEvent(helper.getLevel().getServer().getPlayerList(), null));
            helper.assertTrue("Staged only".equals(skill(helper, WAR_CRY).name().getString()), "the announced reload puts them in force");
            helper.succeed();
        } finally {
            DefinitionOverlay.clearServer();
        }
    }
}
