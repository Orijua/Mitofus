package com.orijua.mitofus.gametest;

import com.mojang.authlib.GameProfile;
import com.orijua.mitofus.Mitofus;
import com.orijua.mitofus.core.config.Balance;
import com.orijua.mitofus.core.config.EnhanceBalance;
import com.orijua.mitofus.core.config.EquipLevelBalance;
import com.orijua.mitofus.core.config.OfferBalance;
import com.orijua.mitofus.core.config.TradeBalance;
import com.orijua.mitofus.core.registry.ModAttachments;
import com.orijua.mitofus.core.registry.ModEntities;
import com.orijua.mitofus.feature.equipment.ItemRating;
import com.orijua.mitofus.feature.mob.MobKilledEvent;
import com.orijua.mitofus.feature.npc.BlacksmithNpc;
import com.orijua.mitofus.feature.npc.VillageChiefNpc;
import com.orijua.mitofus.feature.quest.PlayerQuests;
import com.orijua.mitofus.feature.quest.QuestService;
import com.orijua.mitofus.feature.smithing.ItemForgedEvent;
import com.orijua.mitofus.feature.world.MitofusWorld;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.TicketType;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.damagesource.DamageContainer;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;

import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;

/**
 * Shared helpers for the game tests. Tests run with `gradlew runGameTestServer`
 * (or `/test runall` in a dev world); each class groups the tests of one system.
 */
final class TestSupport {
    /** data/mitofus/structure/empty.nbt: a 3x3x3 air box. */
    static final String EMPTY = "empty";
    private TestSupport() {
    }

    /** A ServerPlayer with a no-op connection (syncing is ignored), standing in the test area and looking towards +Z. */
    static ServerPlayer fakePlayer(GameTestHelper helper) {
        ServerPlayer player = FakePlayerFactory.get(helper.getLevel(), new GameProfile(UUID.randomUUID(), "mitofus-test"));
        Vec3 origin = helper.absoluteVec(new Vec3(0.5, 1, 0.5));
        player.moveTo(origin.x, origin.y, origin.z, 0.0f, 0.0f);
        player.setYHeadRot(0.0f);
        return player;
    }

    /** Whether a tooltip has the requirement row labelled {@code labelKey} ("Character level"...) that asks for {@code needed}. */
    static boolean asksFor(List<net.minecraft.network.chat.Component> lines, String labelKey, int needed) {
        return lines.stream().anyMatch(line -> asksFor(line, labelKey, needed));
    }

    /** The row is a translatable nested inside an indented literal, so the siblings are searched too: label, current, needed, missing. */
    private static boolean asksFor(net.minecraft.network.chat.Component line, String labelKey, int needed) {
        if (line.getContents() instanceof net.minecraft.network.chat.contents.TranslatableContents row
                && row.getKey().startsWith("tooltip.mitofus.requirement_") && row.getArgs().length >= 3
                && row.getArgs()[0] instanceof net.minecraft.network.chat.Component label
                && label.getContents() instanceof net.minecraft.network.chat.contents.TranslatableContents name
                && name.getKey().equals(labelKey) && row.getArgs()[2].equals(needed)) {
            return true;
        }
        return line.getSiblings().stream().anyMatch(sibling -> asksFor(sibling, labelKey, needed));
    }

    /** The level that lets a player fight with a plain iron sword, a bow or a mace ({@code equip_level/default.json}). */
    static final int IRON_LEVEL = 5;

    /** A {@link #fakePlayer} at {@link #IRON_LEVEL}, for tests that hold a plain vanilla weapon and are not about its level. */
    static ServerPlayer armedPlayer(GameTestHelper helper) {
        ServerPlayer player = fakePlayer(helper);
        characterLevel(player, IRON_LEVEL);
        return player;
    }

    /**
     * Gets every chunk within {@code blocks} of {@code local} ready with its entities, for a test that looks one up outside the
     * template's own chunks: the framework only waits for those, and an entity in a chunk that is not ready is not found. Test
     * positions change on every run, so the border can fall anywhere. The tickets expire by themselves (300 ticks).
     */
    static void loadAround(GameTestHelper helper, BlockPos local, int blocks) {
        ServerLevel level = helper.getLevel();
        BlockPos center = helper.absolutePos(local);
        List<ChunkPos> chunks = ChunkPos.rangeClosed(new ChunkPos(center.offset(-blocks, 0, -blocks)),
                new ChunkPos(center.offset(blocks, 0, blocks))).toList();
        chunks.forEach(chunk -> level.getChunkSource().addRegionTicket(TicketType.PORTAL, chunk, 3, center));
        chunks.forEach(chunk -> BoardTestSupport.waitUntilTicking(helper, chunk));
    }

    /** A fake player standing at the spawn of another level (e.g. the Nether), for tests that depend on the dimension. */
    static ServerPlayer fakePlayerIn(ServerLevel level) {
        ServerPlayer player = FakePlayerFactory.get(level, new GameProfile(UUID.randomUUID(), "mitofus-test-other"));
        BlockPos spawn = level.getSharedSpawnPos();
        player.moveTo(spawn.getX() + 0.5, spawn.getY(), spawn.getZ() + 0.5, 0.0f, 0.0f);
        return player;
    }

    /**
     * A ServerPlayer the game does not take for a machine (a {@link #fakePlayer} is one), in {@code mode} at the spawn of
     * {@code level}. It is never added to the world, and what is sent to it goes nowhere.
     */
    static ServerPlayer realPlayer(ServerLevel level, GameType mode) {
        var cookie = net.minecraft.server.network.CommonListenerCookie.createInitial(new GameProfile(UUID.randomUUID(), "mitofus-real"), false);
        ServerPlayer player = new ServerPlayer(level.getServer(), level, cookie.gameProfile(), cookie.clientInformation());
        var connection = new net.minecraft.network.Connection(net.minecraft.network.protocol.PacketFlow.SERVERBOUND);
        new io.netty.channel.embedded.EmbeddedChannel(connection);
        new net.minecraft.server.network.ServerGamePacketListenerImpl(level.getServer(), connection, player, cookie) {
            @Override
            public void send(net.minecraft.network.protocol.Packet<?> packet, @org.jetbrains.annotations.Nullable net.minecraft.network.PacketSendListener listener) {
            }
        };
        player.gameMode.changeGameModeForPlayer(mode);
        BlockPos spawn = level.getSharedSpawnPos();
        player.moveTo(spawn.getX() + 0.5, spawn.getY(), spawn.getZ() + 0.5, 0.0f, 0.0f);
        return player;
    }

    /**
     * Posts a zombie kill, as a real kill would after awarding XP (the zombie is never added to the world). It skips the
     * world filter of {@code ProgressionEvents.onLivingDeath}: don't use it in real-world tests (post a LivingDeathEvent).
     */
    static void killZombie(GameTestHelper helper, ServerPlayer player) {
        kill(helper, player, EntityType.ZOMBIE);
    }

    /** Posts a kill of a mob of {@code type}, which is never added to the world (also skips the world filter, see above). */
    static void kill(GameTestHelper helper, ServerPlayer player, EntityType<? extends LivingEntity> type) {
        NeoForge.EVENT_BUS.post(new MobKilledEvent(player, type.create(helper.getLevel())));
    }

    /** Posts a forge of the given rating, as taking it out of the smithing anvil would. */
    static void forge(ServerPlayer player, ItemRating rating) {
        forge(player, Items.IRON_SWORD, rating);
    }

    static void forge(ServerPlayer player, Item item, ItemRating rating) {
        NeoForge.EVENT_BUS.post(new ItemForgedEvent(player, new ItemStack(item), rating));
    }

    /** Smith (the blacksmith NPC), next to the fake player: the NPC to deal with for the quests he gives. */
    static BlacksmithNpc smith(GameTestHelper helper) {
        return helper.spawn(ModEntities.BLACKSMITH.get(), 1, 1, 2);
    }

    /** Ferrán's blacksmith trial, whose completion invites the player to learn the blacksmith job (#444). */
    static final net.minecraft.resources.ResourceLocation BLACKSMITH_TRIAL = Mitofus.id("blacksmith_trial");

    /** Makes {@code profession} a mastery whatever its level. */
    static void master(ServerPlayer player, net.minecraft.resources.ResourceLocation profession) {
        if (!com.orijua.mitofus.feature.progression.ProfessionService.forceMastery(player, profession)) {
            throw new IllegalStateException("no mastery for " + profession);
        }
    }

    /** Heir of Sancho II, as his quest makes the player. */
    static void heir(ServerPlayer player) {
        com.orijua.mitofus.feature.progression.ProfessionService.grantLegendary(player, Mitofus.id("legendary_blacksmith"));
    }

    /** What a character from before the masteries had saved with {@code job} as their one job. */
    static com.orijua.mitofus.feature.progression.PlayerClasses oldJob(net.minecraft.resources.ResourceLocation job) {
        return new com.orijua.mitofus.feature.progression.PlayerClasses(java.util.List.of(), java.util.Optional.of(job), java.util.List.of(), java.util.List.of(), false);
    }

    /** The village chief, next to the fake player. */
    static VillageChiefNpc chief(GameTestHelper helper) {
        return helper.spawn(ModEntities.VILLAGE_CHIEF.get(), 1, 1, 2);
    }

    /** Sets the character level (XP back to 0, free points kept). */
    static void characterLevel(ServerPlayer player, int level) {
        var stats = com.orijua.mitofus.feature.progression.ProgressionService.get(player);
        com.orijua.mitofus.feature.progression.ProgressionService.set(player, stats.withProgress(level, 0, stats.freePoints()));
    }

    /**
     * A character level 50 Arcane Duelist (swordsman, archer and mage). With {@code unlocked}, its Fire form unlock quest is
     * already completed, so Ember Blade is theirs.
     */
    static ServerPlayer arcaneDuelist(GameTestHelper helper, boolean unlocked) {
        ServerPlayer player = fakePlayer(helper);
        characterLevel(player, 50);
        com.orijua.mitofus.feature.progression.ClassService.forceClass(player, 0, Mitofus.id("swordsman"));
        com.orijua.mitofus.feature.progression.ClassService.forceClass(player, 1, Mitofus.id("archer"));
        com.orijua.mitofus.feature.progression.ClassService.forceClass(player, 2, Mitofus.id("mage"));
        if (unlocked) {
            completed(player, "arcane_duelist_fire_unlock");
        }
        return player;
    }

    /**
     * Makes {@code player} a character level 50 holder of the final class whose first form is {@code form} (ember_blade,
     * dawnblade, stonewarden or tidebreaker), with its unlock quest done, and puts the form on.
     */
    static void firstForm(ServerPlayer player, String form) {
        java.util.Map<String, java.util.List<String>> trios = java.util.Map.of(
                "ember_blade", java.util.List.of("swordsman", "archer", "mage", "arcane_duelist_fire_unlock"),
                "dawnblade", java.util.List.of("cleric", "mage", "swordsman", "paladin_light_unlock"),
                "stonewarden", java.util.List.of("archer", "cleric", "swordsman", "marchwarden_earth_unlock"),
                "tidebreaker", java.util.List.of("archer", "cleric", "mage", "augur_water_unlock"));
        java.util.List<String> trio = trios.get(form);
        characterLevel(player, 50);
        for (int slot = 0; slot < 3; slot++) {
            com.orijua.mitofus.feature.progression.ClassService.forceClass(player, slot, Mitofus.id(trio.get(slot)));
        }
        completed(player, trio.get(3));
        com.orijua.mitofus.feature.form.FormService.forceEquip(player, Mitofus.id(form));
    }

    /** Marks quests as already completed, to start a test further along a chain. */
    static void completed(ServerPlayer player, String... quests) {
        PlayerQuests state = QuestService.get(player);
        for (String quest : quests) {
            state = state.complete(Mitofus.id(quest));
        }
        player.setData(ModAttachments.PLAYER_QUESTS, state);
    }

    /** Attack damage {@code weapon} gives on top of a plain iron sword, for a player of its level. */
    static double attackBonusOver(GameTestHelper helper, ItemStack weapon) {
        return attackBonusOver(helper, weapon, IRON_LEVEL);
    }

    /** Like {@link #attackBonusOver(GameTestHelper, ItemStack)} for a player of the given level (a rated piece asks for one). */
    static double attackBonusOver(GameTestHelper helper, ItemStack weapon, int level) {
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        player.setData(ModAttachments.PLAYER_STATS, player.getData(ModAttachments.PLAYER_STATS).withProgress(level, 0, 0));
        // Equipment modifiers are applied on the entity tick; force it so tests needn't wait.
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.IRON_SWORD));
        player.tick();
        double base = player.getAttributeValue(Attributes.ATTACK_DAMAGE);
        player.setItemInHand(InteractionHand.MAIN_HAND, weapon);
        player.tick();
        return player.getAttributeValue(Attributes.ATTACK_DAMAGE) - base;
    }

    /** Armor points {@code piece} (worn on the chest) gives on top of a plain iron chestplate, for a level 1 player. */
    static double armorBonusOver(GameTestHelper helper, ItemStack piece) {
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        player.setData(ModAttachments.PLAYER_STATS, player.getData(ModAttachments.PLAYER_STATS).withProgress(1, 0, 0));
        player.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.IRON_CHESTPLATE));
        player.tick();
        double base = player.getAttributeValue(Attributes.ARMOR);
        player.setItemSlot(EquipmentSlot.CHEST, piece);
        player.tick();
        return player.getAttributeValue(Attributes.ARMOR) - base;
    }

    /** Runs {@code tick} on {@code player} {@code ticks} times, by hand (a fake player does not tick). */
    static void tickMany(ServerPlayer player, int ticks, Consumer<ServerPlayer> tick) {
        for (int i = 0; i < ticks; i++) {
            tick.accept(player);
        }
    }

    /** Posts the "damage applied" event for {@code amount} damage to {@code player} (nothing is actually taken). */
    static void hurt(ServerPlayer player, float amount) {
        NeoForge.EVENT_BUS.post(new LivingDamageEvent.Post(player, new DamageContainer(player.damageSources().generic(), amount)));
    }

    /**
     * Runs {@code body} with the factory numbers of every balance ({@code X.DEFAULT}), whatever the data says.
     * Use it as the OUTERMOST layer: the specific overrides of a test go inside it (the inner one wins), so never
     * call it inside another override. It only covers what runs synchronously inside {@code body}.
     */
    static void withAllDefaults(Runnable body) {
        Balance.withOverride(Balance.DEFAULT, () ->
                OfferBalance.withOverride(OfferBalance.DEFAULT, () ->
                        TradeBalance.withOverride(TradeBalance.DEFAULT, () ->
                                EquipLevelBalance.withOverride(EquipLevelBalance.DEFAULT, () ->
                                        EnhanceBalance.withOverride(EnhanceBalance.DEFAULT, body)))));
    }

    /** Runs {@code body} in Mitofus or the real world, as the world it stands in. */
    static void inWorld(GameTestHelper helper, boolean mitofus, Runnable body) {
        try {
            MitofusWorld.standIn(mitofus ? helper.getLevel() : null);
            body.run();
        } finally {
            MitofusWorld.restoreStandIn();
        }
    }

    /** The profession cues sent while {@code body} runs, each to the player who acted. */
    static List<net.minecraft.resources.ResourceLocation> professionCues(GameTestHelper helper, ServerPlayer actor, Runnable body) {
        List<net.minecraft.resources.ResourceLocation> sent = new java.util.ArrayList<>();
        com.orijua.mitofus.feature.vfx.VfxEvents.recording(payload -> {
            if (payload.cue().getPath().startsWith("profession/")) {
                helper.assertValueEqual(payload.source(), actor.getId(), "whose cue it is");
                sent.add(payload.cue());
            }
        }, body);
        return sent;
    }

    static void assertClose(GameTestHelper helper, double expected, double actual, String what) {
        helper.assertTrue(Math.abs(expected - actual) < 1e-4, what + ": expected " + expected + ", got " + actual);
    }

    /** Puts {@code iron} in the player's purse (the only money). */
    static void setIron(net.minecraft.server.level.ServerPlayer player, long iron) {
        player.setData(com.orijua.mitofus.core.registry.ModAttachments.PURSE.get(), new com.orijua.mitofus.feature.economy.Purse(iron));
    }
}
