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

import java.util.HashMap;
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
        ServerPlayer player = TestSupport.fakePlayer(helper);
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
            helper.assertTrue(result != SkillService.Result.CONDITION_UNMET, "an ordinary cast is no longer refused, got " + result);
            helper.succeed();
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
}
