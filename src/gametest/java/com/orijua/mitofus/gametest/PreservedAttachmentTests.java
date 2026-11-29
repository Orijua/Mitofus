package com.orijua.mitofus.gametest;

import com.orijua.mitofus.Mitofus;
import com.orijua.mitofus.core.registry.ModAttachments;
import com.orijua.mitofus.core.save.PreservedAttachments;
import com.orijua.mitofus.feature.character.Characters;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.TagParser;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.attachment.AttachmentHolder;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** S1: the real loader on synthetic player files (see save.PreservedAttachments). */
@GameTestHolder(Mitofus.MODID)
@PrefixGameTestTemplate(false)
public final class PreservedAttachmentTests {
    private PreservedAttachmentTests() {
    }

    private static CompoundTag attachments(String snbt) {
        try {
            return TagParser.parseTag(snbt);
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    private static void load(ServerPlayer player, CompoundTag attachments) {
        CompoundTag file = player.saveWithoutId(new CompoundTag());
        file.put(AttachmentHolder.ATTACHMENTS_NBT_KEY, attachments);
        player.load(file);
    }

    /** The purse of the file cannot be read by this build: the engine skips it and the original is kept aside. */
    static void freezePurse(ServerPlayer player) {
        load(player, attachments("{\"mitofus:purse\": {iron: \"many\"}}"));
    }

    private static CompoundTag save(ServerPlayer player) {
        return player.saveWithoutId(new CompoundTag()).getCompound(AttachmentHolder.ATTACHMENTS_NBT_KEY);
    }

    private static CompoundTag record(CompoundTag saved) {
        return saved.getCompound("mitofus:unreadable_attachments");
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void unreadableVaultIsKeptAndBlocksSettle(GameTestHelper helper) {
        ServerPlayer player = TestSupport.fakePlayer(helper);
        CompoundTag in = attachments("{\"mitofus:character_vault\": {live: \"future_world\", stored: {xp_level: 4}}, \"mitofus:purse\": {iron: 250L}}");
        load(player, in);
        // The engine's behavior: skipped, so a read gives the empty vault of a new character.
        helper.assertTrue(!player.hasData(ModAttachments.CHARACTER_VAULT.get()), "the unreadable vault is not loaded");
        helper.assertTrue(PreservedAttachments.blocksCharacter(player), "the character operations are blocked");
        helper.assertValueEqual(Characters.settle(player), Characters.Result.FAILED, "settle refuses to adopt");
        CompoundTag saved = save(player);
        helper.assertTrue(!saved.getCompound("mitofus:character_vault").contains("live"), "no character was adopted into the saved vault");
        helper.assertValueEqual(record(saved).getCompound("character_vault").get("raw"), in.get("mitofus:character_vault"), "the original is kept");
        // Second cycle: nothing is lost.
        ServerPlayer again = TestSupport.fakePlayer(helper);
        load(again, saved);
        helper.assertValueEqual(record(save(again)).getCompound("character_vault").get("raw"), in.get("mitofus:character_vault"), "the original survives another load and save");
        helper.assertValueEqual(again.getData(ModAttachments.PURSE.get()).iron(), 250L, "the readable attachments are unaffected");
        helper.succeed();
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void unknownFieldsAreKeptWhenDecodingSucceeds(GameTestHelper helper) {
        ServerPlayer player = TestSupport.fakePlayer(helper);
        CompoundTag in = attachments("{\"mitofus:purse\": {iron: 250L, future_field: 7}}");
        load(player, in);
        helper.assertValueEqual(player.getData(ModAttachments.PURSE.get()).iron(), 250L, "decoded");
        CompoundTag saved = save(player);
        helper.assertTrue(!saved.getCompound("mitofus:purse").contains("future_field"), "the live value drops the unknown field");
        helper.assertValueEqual(record(saved).getCompound("purse").get("raw"), in.get("mitofus:purse"), "but the original keeps it");
        helper.succeed();
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void recoveryIsIdempotentAndConfirmedBeforeDropping(GameTestHelper helper) {
        ServerPlayer player = TestSupport.fakePlayer(helper);
        // A file whose copy is readable now (as after re-upgrading) but whose attachment is missing.
        CompoundTag rec = attachments("{purse: {raw: {iron: 90L}}}");
        CompoundTag in = new CompoundTag();
        in.put("mitofus:unreadable_attachments", rec);
        load(player, in);
        PreservedAttachments.recover(player);
        helper.assertValueEqual(player.getData(ModAttachments.PURSE.get()).iron(), 90L, "restored");
        PreservedAttachments.recover(player);
        helper.assertValueEqual(player.getData(ModAttachments.PURSE.get()).iron(), 90L, "restoring twice changes nothing");
        CompoundTag saved = save(player);
        helper.assertTrue(record(saved).contains("purse"), "the copy stays until the restoration is saved and reloaded");
        ServerPlayer next = TestSupport.fakePlayer(helper);
        load(next, saved);
        PreservedAttachments.recover(next);
        helper.assertTrue(save(next).getCompound("mitofus:unreadable_attachments").isEmpty() && !save(next).contains("mitofus:unreadable_attachments"), "the copy is dropped after a saved restoration");
        helper.assertValueEqual(next.getData(ModAttachments.PURSE.get()).iron(), 90L, "value kept");
        helper.succeed();
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void progressSinceTheCopyIsAConflictNotAnOverwrite(GameTestHelper helper) {
        ServerPlayer player = TestSupport.fakePlayer(helper);
        CompoundTag in = attachments("{\"mitofus:purse\": {iron: 5L}, \"mitofus:unreadable_attachments\": {purse: {raw: {iron: 90L}}}}");
        load(player, in);
        PreservedAttachments.recover(player);
        helper.assertValueEqual(player.getData(ModAttachments.PURSE.get()).iron(), 5L, "the live value is not overwritten");
        helper.assertTrue(record(save(player)).getCompound("purse").getBoolean("conflict"), "the conflict is recorded");
        helper.succeed();
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void anAbsentKeyIsNewAndAnInvalidOneIsKept(GameTestHelper helper) {
        ServerPlayer fresh = TestSupport.fakePlayer(helper);
        load(fresh, attachments("{\"mitofus:purse\": {iron: 5L}}"));
        helper.assertTrue(record(save(fresh)).isEmpty(), "an absent attachment is just a new one: nothing is kept");
        ServerPlayer broken = TestSupport.fakePlayer(helper);
        load(broken, attachments("{\"mitofus:purse\": {iron: \"many\"}}"));
        helper.assertTrue(record(save(broken)).contains("purse"), "a present but invalid one is kept");
        helper.succeed();
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void anUnreadablePurseFreezesMoneyUntilItReturns(GameTestHelper helper) {
        ServerPlayer player = TestSupport.fakePlayer(helper);
        CompoundTag in = attachments("{\"mitofus:purse\": {iron: \"many\"}}");
        load(player, in);
        com.orijua.mitofus.feature.economy.Wallet.add(player, 50L);
        helper.assertTrue(!com.orijua.mitofus.feature.economy.Wallet.pay(player, 1L), "nothing can be spent");
        helper.assertValueEqual(com.orijua.mitofus.feature.economy.Wallet.purse(player).iron(), 0L, "and nothing was added to a stand-in purse");
        helper.assertValueEqual(record(save(player)).getCompound("purse").get("raw"), in.get("mitofus:purse"), "the original stays");
        // Stats are not affected: the player keeps playing.
        helper.assertTrue(!PreservedAttachments.blocked(player, "player_stats"), "other systems are not blocked");
        helper.succeed();
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void aNewerSaveVersionIsNeverOverwrittenAndBlocksCrossing(GameTestHelper helper) {
        ServerPlayer player = TestSupport.fakePlayer(helper);
        load(player, attachments("{\"mitofus:save_version\": 99}"));
        helper.assertTrue(PreservedAttachments.blocksCharacter(player), "the character is protected");
        helper.assertValueEqual(Characters.settle(player), Characters.Result.FAILED, "nothing is adopted");
        com.orijua.mitofus.core.save.SaveMigrations.upgrade(player);
        helper.assertValueEqual(save(player).getInt("mitofus:save_version"), 99, "the newer version stamp is written back as it was");
        helper.succeed();
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void downgradeAndReupgradeRestoresTheVaultOnce(GameTestHelper helper) {
        // Downgraded: the newer build's vault cannot be read and is kept.
        ServerPlayer old = TestSupport.fakePlayer(helper);
        load(old, attachments("{\"mitofus:character_vault\": {live: \"future_world\", stored: {xp_level: 4}}}"));
        CompoundTag kept = save(old);
        helper.assertTrue(Characters.unsettled(old), "the player is held in recovery, not given an empty character");
        // Re-upgraded: this build can read the original (the unknown value is now a known one).
        CompoundTag record = record(kept).copy();
        CompoundTag raw = attachments("{live: \"real\", stored: {xp_level: 4}}");
        record.getCompound("character_vault").put("raw", raw);
        kept.put("mitofus:unreadable_attachments", record);
        ServerPlayer upgraded = TestSupport.fakePlayer(helper);
        load(upgraded, kept);
        PreservedAttachments.recover(upgraded);
        PreservedAttachments.recover(upgraded);
        helper.assertTrue(!Characters.unsettled(upgraded) || Characters.vault(upgraded).live().isPresent(), "the vault is back");
        helper.assertValueEqual(Characters.vault(upgraded).stored().orElseThrow().getInt("xp_level"), 4, "with the original belongings");
        CompoundTag saved = save(upgraded);
        ServerPlayer next = TestSupport.fakePlayer(helper);
        load(next, saved);
        PreservedAttachments.recover(next);
        helper.assertTrue(!save(next).contains("mitofus:unreadable_attachments"), "the copy is dropped only after the saved restoration");
        helper.assertValueEqual(Characters.vault(next).stored().orElseThrow().getInt("xp_level"), 4, "still intact");
        helper.succeed();
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void progressMadeOnAnotherVersionIsAConflictAndStaysPlayable(GameTestHelper helper) {
        ServerPlayer player = TestSupport.fakePlayer(helper);
        CompoundTag in = attachments("{\"mitofus:player_stats\": {level: 12, xp: 340, free_points: 5, strength: 7, stamina: 6, agility: 4, intelligence: 3, dexterity: 9, smithing_xp: 1500}, "
                + "\"mitofus:unreadable_attachments\": {player_stats: {raw: {level: 13, xp: 340, free_points: 5, strength: 7, stamina: 6, agility: 4, intelligence: 3, dexterity: 9, smithing_xp: 1500}}}}");
        load(player, in);
        PreservedAttachments.recover(player);
        helper.assertValueEqual(player.getData(ModAttachments.PLAYER_STATS.get()).level(), 12, "the live progress is not overwritten");
        helper.assertTrue(record(save(player)).getCompound("player_stats").getBoolean("conflict"), "both versions are kept as a conflict");
        helper.assertTrue(!Characters.unsettled(player), "the player is not locked out for stats");
        helper.succeed();
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void aSecondDowngradeReopensTheRestoredCopyAndKeepsBothOriginals(GameTestHelper helper) {
        // Restored once: the copy is flagged and the purse carries the restored value.
        ServerPlayer first = TestSupport.fakePlayer(helper);
        load(first, attachments("{\"mitofus:unreadable_attachments\": {purse: {raw: {iron: 90L}}}}"));
        PreservedAttachments.recover(first);
        CompoundTag restored = save(first);
        // A second downgrade: an older build reads the saved purse only in part (a field it does not know), which a
        // real older build would do; here the unknown field is added to the saved file.
        restored.getCompound("mitofus:purse").putInt("future_field", 7);
        ServerPlayer again = TestSupport.fakePlayer(helper);
        load(again, restored);
        PreservedAttachments.recover(again);
        CompoundTag entry = record(save(again)).getCompound("purse");
        helper.assertTrue(!entry.getBoolean("restored"), "the copy is open again, not confirmed");
        helper.assertTrue(entry.getCompound("raw").contains("future_field"), "the latest original is the one kept");
        helper.assertTrue(entry.getCompound("previous_raw").getLong("iron") == 90L, "the earlier original stays beside it");
        helper.assertTrue(PreservedAttachments.unresolved(again, "purse"), "so the purse stays protected");
        helper.succeed();
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void anUnreadableSaveVersionIsNotVersionOne(GameTestHelper helper) {
        ServerPlayer player = TestSupport.fakePlayer(helper);
        load(player, attachments("{\"mitofus:save_version\": \"two\"}"));
        helper.assertTrue(PreservedAttachments.blocksCharacter(player), "the character is protected");
        helper.assertValueEqual(com.orijua.mitofus.core.save.SaveMigrations.upgrade(player), 0, "no migration ran");
        CompoundTag saved = save(player);
        helper.assertTrue(record(saved).contains("save_version"), "the stamp is kept");
        helper.assertTrue(!saved.contains("mitofus:save_version") || saved.getInt("mitofus:save_version") == 1,
                "and nothing was stamped as current");
        helper.succeed();
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void anInvalidRecordIsKeptNotReplacedByAnEmptyOne(GameTestHelper helper) {
        ServerPlayer player = TestSupport.fakePlayer(helper);
        load(player, attachments("{\"mitofus:unreadable_attachments\": 5}"));
        helper.assertTrue(PreservedAttachments.blocksCharacter(player), "the character is protected");
        helper.assertValueEqual(record(save(player)).getInt("_invalid_record"), 5, "the invalid record is kept as it was");
        PreservedAttachments.recover(player);
        helper.assertValueEqual(record(save(player)).getInt("_invalid_record"), 5, "and recovery does not touch it");
        // An entry without an original is skipped instead of failing the login.
        ServerPlayer odd = TestSupport.fakePlayer(helper);
        load(odd, attachments("{\"mitofus:unreadable_attachments\": {purse: {note: 1b}, stats: 3}}"));
        PreservedAttachments.recover(odd);
        helper.assertTrue(record(save(odd)).contains("purse") && record(save(odd)).contains("stats"), "odd entries are kept");
        helper.succeed();
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void aValueThatCannotBeEncodedAgainKeepsItsOriginal(GameTestHelper helper) {
        ServerPlayer player = TestSupport.fakePlayer(helper);
        // Decodes anything, but encoding it back fails: it would be lost at the next save.
        com.mojang.serialization.Codec<Integer> oneWay = com.mojang.serialization.Codec.of(
                new com.mojang.serialization.Encoder<Integer>() {
                    @Override
                    public <T> com.mojang.serialization.DataResult<T> encode(Integer input, com.mojang.serialization.DynamicOps<T> ops, T prefix) {
                        return com.mojang.serialization.DataResult.error(() -> "cannot encode");
                    }
                }, com.mojang.serialization.Codec.INT);
        var serializer = PreservedAttachments.serializer("one_way", oneWay);
        serializer.read(player, net.minecraft.nbt.IntTag.valueOf(5), player.registryAccess());
        helper.assertValueEqual(player.getExistingDataOrNull(ModAttachments.UNREADABLE.get()).getCompound("one_way").getInt("raw"), 5,
                "the original is kept");
        helper.succeed();
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void anAttachmentThatFailsToRecoverDoesNotStopTheOthers(GameTestHelper helper) {
        com.mojang.serialization.Codec<Float> boom = com.mojang.serialization.Codec.of(com.mojang.serialization.Codec.FLOAT,
                new com.mojang.serialization.Decoder<Float>() {
                    @Override
                    public <T> com.mojang.serialization.DataResult<com.mojang.datafixers.util.Pair<Float, T>> decode(
                            com.mojang.serialization.DynamicOps<T> ops, T input) {
                        throw new IllegalStateException("boom");
                    }
                });
        PreservedAttachments.track("boom", ModAttachments.MANA, boom, () -> 20.0f);
        ServerPlayer player = TestSupport.fakePlayer(helper);
        load(player, attachments("{\"mitofus:unreadable_attachments\": {boom: {raw: 1.0f}, purse: {raw: {iron: 90L}}}}"));
        PreservedAttachments.recover(player);
        helper.assertValueEqual(player.getData(ModAttachments.PURSE.get()).iron(), 90L, "the other attachment is restored");
        helper.assertTrue(record(save(player)).contains("boom"), "and the failing one keeps its copy");
        helper.succeed();
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void reconnectingWithTheSameIdentityConfirmsTheRestoration(GameTestHelper helper) {
        com.mojang.authlib.GameProfile profile = new com.mojang.authlib.GameProfile(java.util.UUID.randomUUID(), "mitofus-test");
        ServerPlayer first = new net.neoforged.neoforge.common.util.FakePlayer(helper.getLevel(), profile);
        load(first, attachments("{\"mitofus:unreadable_attachments\": {purse: {raw: {iron: 90L}}}}"));
        PreservedAttachments.recover(first);
        CompoundTag saved = save(first);
        helper.assertTrue(record(saved).contains("purse"), "the restoring login keeps the copy");
        // The same player connects again in the same server process: a new object with the same UUID.
        ServerPlayer second = new net.neoforged.neoforge.common.util.FakePlayer(helper.getLevel(), profile);
        load(second, saved);
        PreservedAttachments.recover(second);
        helper.assertTrue(!save(second).contains("mitofus:unreadable_attachments"), "the next login confirms and drops it");
        helper.assertValueEqual(second.getData(ModAttachments.PURSE.get()).iron(), 90L, "with the value intact");
        helper.succeed();
    }
}
