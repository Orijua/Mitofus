package com.orijua.mitofus.gametest;

import com.google.gson.JsonElement;
import com.orijua.mitofus.Mitofus;
import com.orijua.mitofus.core.config.BestiaryBalance;
import com.orijua.mitofus.core.config.MobBalance;
import com.orijua.mitofus.core.registry.DefinitionOverlay;
import com.orijua.mitofus.core.registry.ModAttachments;
import com.orijua.mitofus.core.registry.ModDatapackRegistries;
import com.orijua.mitofus.core.registry.ModEntities;
import com.orijua.mitofus.core.registry.ModItems;
import com.orijua.mitofus.core.registry.ReloadableDefinitions;
import com.orijua.mitofus.feature.bestiary.Bestiary;
import com.orijua.mitofus.feature.bestiary.PlayerBestiary;
import com.orijua.mitofus.feature.bestiary.TargetInfo;
import com.orijua.mitofus.feature.bestiary.Threat;
import com.orijua.mitofus.feature.mob.MobLevel;
import com.orijua.mitofus.feature.mob.MobLevelService;
import com.orijua.mitofus.feature.notification.NotificationEvents;
import com.orijua.mitofus.feature.notification.SystemNotification;
import com.orijua.mitofus.feature.progression.ClassSlot;
import com.orijua.mitofus.feature.progression.PlayerClasses;
import com.orijua.mitofus.feature.progression.ProgressionService;
import com.orijua.mitofus.feature.view.LearnedToday;
import com.orijua.mitofus.feature.view.Observation;
import com.orijua.mitofus.feature.view.ViewRules;
import net.minecraft.core.RegistryAccess;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.TagParser;
import net.minecraft.resources.RegistryOps;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeType;
import net.neoforged.neoforge.attachment.AttachmentHolder;
import net.neoforged.neoforge.event.EventHooks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static com.orijua.mitofus.gametest.BalanceReloadTests.clientEntry;
import static com.orijua.mitofus.gametest.BalanceReloadTests.edit;
import static com.orijua.mitofus.gametest.BalanceReloadTests.reload;
import static com.orijua.mitofus.gametest.BalanceReloadTests.serverEntry;
import static com.orijua.mitofus.gametest.BalanceReloadTests.shipped;

/** The bestiary: studying species through the shared observation, telling elements apart, and what a targeted creature shows. */
@GameTestHolder(Mitofus.MODID)
@PrefixGameTestTemplate(false)
public final class BestiaryTests {
    private static final long TIME = 100;
    private static final ResourceLocation EARTH = Mitofus.id("earth");
    private static final ResourceLocation FIRE = Mitofus.id("fire");
    /** Seven species with no element. */
    private static final List<String> SEVEN = List.of("cow", "pig", "sheep", "chicken", "wolf", "spider", "creeper");

    private BestiaryTests() {
    }

    private static ServerPlayer player(GameTestHelper helper) {
        ServerPlayer player = TestSupport.fakePlayer(helper);
        Observation.forget(player);
        player.setData(ModAttachments.VIEW, 0);
        return player;
    }

    /** A whole study of {@code target} at {@code time}, from nothing; returns the View points it gave. */
    private static int study(ServerPlayer player, Entity target, long time) {
        Observation.stop(player);
        int gained = 0;
        for (int i = 0; i < ViewRules.OBSERVE_TICKS; i++) {
            gained += Observation.observe(player, target, time) ? 1 : 0;
        }
        Observation.stop(player);
        return gained;
    }

    private static <T extends Mob> T mob(GameTestHelper helper, EntityType<T> type) {
        return helper.spawnWithNoFreeWill(type, 1, 1, 1);
    }

    private static Zombie zombie(GameTestHelper helper, int level, boolean elite, ResourceLocation element) {
        Zombie zombie = mob(helper, EntityType.ZOMBIE);
        MobLevelService.assign(zombie, new MobLevel(level, elite, Optional.of(element)), MobBalance.DEFAULT);
        return zombie;
    }

    private static PlayerBestiary seven() {
        PlayerBestiary bestiary = PlayerBestiary.EMPTY;
        for (String species : SEVEN) {
            bestiary = bestiary.with(ResourceLocation.withDefaultNamespace(species), Optional.empty());
        }
        return bestiary;
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void eachSpeciesCountsOnceWhateverTheIndividual(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        for (EntityType<? extends Mob> type : List.of(EntityType.COW, EntityType.WOLF, EntityType.CREEPER)) {
            Mob target = mob(helper, type);
            study(player, target, TIME);
            helper.assertTrue(Bestiary.get(player).find(Bestiary.speciesOf(target)).isPresent(), type + " is recorded");
            target.discard();
        }
        helper.assertValueEqual(Bestiary.get(player).count(), 3, "passive, neutral and hostile");

        Zombie common = zombie(helper, 3, false, EARTH);
        study(player, common, TIME);
        Zombie elite = zombie(helper, 9, true, EARTH);
        study(player, elite, TIME);
        for (int day = 1; day <= 5; day++) {
            study(player, common, TIME + day * ViewRules.DAY_TICKS);
        }
        helper.assertValueEqual(Bestiary.get(player).count(), 4, "a common zombie, an elite one and other days are one species");
        common.discard();
        elite.discard();
        helper.succeed();
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void aBrokenStudyRecordsNothing(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        Mob cow = mob(helper, EntityType.COW);
        for (int i = 0; i < ViewRules.OBSERVE_TICKS - 1; i++) {
            Observation.observe(player, cow, TIME);
        }
        helper.assertValueEqual(Bestiary.get(player).count(), 0, "one tick short");
        Observation.stop(player);
        Observation.observe(player, cow, TIME);
        helper.assertValueEqual(Bestiary.get(player).count(), 0, "letting go starts again");
        cow.discard();
        helper.succeed();
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void charactersPlayersAndStandInsAreNotCreatures(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        for (EntityType<? extends Mob> type : List.of(EntityType.VILLAGER, EntityType.WANDERING_TRADER, ModEntities.BLACKSMITH.get(),
                ModEntities.VILLAGE_CHIEF.get(), ModEntities.CONDE_NUNO.get())) {
            Mob target = type.create(helper.getLevel());
            helper.assertTrue(!Bestiary.isCreature(target), type + " is a character");
            helper.assertValueEqual(study(player, target, TIME), 1, type + " still teaches View");
        }
        helper.assertTrue(!Bestiary.isCreature(TestSupport.fakePlayer(helper)), "a player");
        helper.assertTrue(!Bestiary.isCreature(EntityType.ARMOR_STAND.create(helper.getLevel())), "an armor stand");
        helper.assertTrue(Bestiary.isCreature(EntityType.IRON_GOLEM.create(helper.getLevel())), "a golem is a creature");
        helper.assertValueEqual(Bestiary.get(player).count(), 0, "none was recorded");
        player.setData(ModAttachments.VIEW, 500);
        helper.assertTrue(!Bestiary.identifiesElements(player), "View does not stand in for studied species");
        helper.succeed();
    }

    /** The two uses of one study are apart: neither holds the other back, and View still comes once per target and day. */
    @GameTest(template = TestSupport.EMPTY)
    public static void theBestiaryAndViewAreJudgedApart(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        Mob cow = mob(helper, EntityType.COW);
        // An older save: this cow already taught View today, before there was a bestiary.
        player.setData(ModAttachments.VIEW, 0);
        player.setData(ModAttachments.VIEW_LEARNED, LearnedToday.EMPTY.with(cow.getUUID(), ViewRules.day(TIME)));
        helper.assertValueEqual(study(player, cow, TIME), 0, "no second View point today");
        helper.assertValueEqual(Bestiary.get(player).count(), 1, "but the species is recorded");
        helper.assertValueEqual(Observation.view(player), 0, "and View did not move");
        helper.assertValueEqual(study(player, cow, TIME + ViewRules.DAY_TICKS), 1, "the next day it teaches View again");
        helper.assertValueEqual(Bestiary.get(player).count(), 1, "and no second species");
        cow.discard();
        helper.succeed();
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void eightSpeciesIdentifyTheElementsAlreadySeen(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        Zombie earth = zombie(helper, 5, false, EARTH);
        Zombie fire = zombie(helper, 5, false, FIRE);
        Mob rabbit = mob(helper, EntityType.RABBIT);
        List<SystemNotification> windows = new ArrayList<>();
        NotificationEvents.recording(windows::add, () -> {
            // Six species, and the Earth zombie as the seventh.
            PlayerBestiary six = PlayerBestiary.EMPTY;
            for (String species : SEVEN.subList(0, 6)) {
                six = six.with(ResourceLocation.withDefaultNamespace(species), Optional.empty());
            }
            player.setData(ModAttachments.BESTIARY, six);
            study(player, earth, TIME);
            TargetInfo before = TargetInfo.of(player, earth).orElseThrow();
            helper.assertTrue(before.unidentified() && before.element().isEmpty(), "seven species: the element is still unknown");
            helper.assertTrue(windows.stream().noneMatch(w -> w.kind() == SystemNotification.Kind.BESTIARY), "no notice yet");

            study(player, rabbit, TIME);
            TargetInfo after = TargetInfo.of(player, earth).orElseThrow();
            helper.assertTrue(after.element().equals(Optional.of(EARTH)) && !after.unidentified(), "eight: the one seen before shows with no new study");
            helper.assertTrue(TargetInfo.of(player, fire).orElseThrow().unidentified(), "a variant never studied stays unknown");

            study(player, fire, TIME);
            helper.assertTrue(TargetInfo.of(player, fire).orElseThrow().element().equals(Optional.of(FIRE)), "until it is studied");
        });
        helper.assertValueEqual(Bestiary.get(player).count(), 8, "a variant is not a species");
        helper.assertValueEqual(windows.stream().filter(w -> w.kind() == SystemNotification.Kind.BESTIARY).count(), 1L, "one notice in all");
        helper.assertTrue(Bestiary.get(player).find(ResourceLocation.withDefaultNamespace("rabbit")).orElseThrow().elements().isEmpty(),
                "a creature with no element gets none");
        earth.discard();
        fire.discard();
        rabbit.discard();
        helper.succeed();
    }

    /** A creature that already taught View today still records a new variant of its species. */
    @GameTest(template = TestSupport.EMPTY)
    public static void aVariantIsRecordedAfterTheDaysViewCredit(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        Zombie fire = zombie(helper, 5, false, FIRE);
        player.setData(ModAttachments.BESTIARY, PlayerBestiary.EMPTY.with(Bestiary.speciesOf(fire), Optional.of(EARTH)));
        player.setData(ModAttachments.VIEW_LEARNED, LearnedToday.EMPTY.with(fire.getUUID(), ViewRules.day(TIME)));
        study(player, fire, TIME);
        helper.assertTrue(Bestiary.get(player).hasSeen(Bestiary.speciesOf(fire), FIRE), "Fire is added");
        helper.assertValueEqual(Bestiary.get(player).count(), 1, "to the same species");
        fire.discard();
        helper.succeed();
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void theHintShowsOnceAndOnlyForAnAnimal(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        Mob cow = mob(helper, EntityType.COW);
        Zombie zombie = zombie(helper, 1, false, EARTH);
        helper.assertTrue(!Bestiary.hint(player, null) && !Bestiary.hint(player, zombie), "not for a monster");
        helper.assertTrue(Bestiary.hint(player, cow), "the first animal");
        helper.assertTrue(!Bestiary.hint(player, cow), "only once");
        ServerPlayer learned = player(helper);
        study(learned, cow, TIME);
        helper.assertTrue(!Bestiary.hint(learned, cow), "never after a first study");
        cow.discard();
        zombie.discard();
        helper.succeed();
    }

    private static void load(ServerPlayer player, String attachments) {
        CompoundTag file = player.saveWithoutId(new CompoundTag());
        try {
            file.put(AttachmentHolder.ATTACHMENTS_NBT_KEY, TagParser.parseTag(attachments));
        } catch (com.mojang.brigadier.exceptions.CommandSyntaxException e) {
            throw new IllegalStateException(e);
        }
        player.load(file);
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void discoveriesSurviveSavingDeathAndOldSaves(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        PlayerBestiary studied = seven().with(ResourceLocation.withDefaultNamespace("zombie"), Optional.of(EARTH)).withHint();
        player.setData(ModAttachments.BESTIARY, studied);
        CompoundTag saved = player.saveWithoutId(new CompoundTag());
        ServerPlayer rejoined = TestSupport.fakePlayer(helper);
        rejoined.load(saved);
        helper.assertValueEqual(Bestiary.get(rejoined), studied, "after saving and loading");
        for (boolean death : new boolean[]{true, false}) {
            ServerPlayer next = TestSupport.fakePlayer(helper);
            EventHooks.onPlayerClone(next, player, death);
            helper.assertValueEqual(Bestiary.get(next), studied, death ? "after dying" : "after coming back from the End");
        }

        // A save from before the bestiary: nothing invented, and its View and day stay.
        UUID known = UUID.randomUUID();
        ServerPlayer old = TestSupport.fakePlayer(helper);
        old.setData(ModAttachments.VIEW, 27);
        old.setData(ModAttachments.VIEW_LEARNED, LearnedToday.EMPTY.with(known, 3));
        CompoundTag oldSave = old.saveWithoutId(new CompoundTag());
        oldSave.getCompound(AttachmentHolder.ATTACHMENTS_NBT_KEY).remove("mitofus:bestiary");
        ServerPlayer upgraded = TestSupport.fakePlayer(helper);
        upgraded.load(oldSave);
        helper.assertValueEqual(Bestiary.get(upgraded), PlayerBestiary.EMPTY, "an old save starts with no species");
        helper.assertTrue(Observation.view(upgraded) == 27 && upgraded.getData(ModAttachments.VIEW_LEARNED).has(known, 3), "and keeps its View");
        helper.succeed();
    }

    /** Unreadable saved discoveries are kept as they were, nothing is written beside them, and View goes on. */
    @GameTest(template = TestSupport.EMPTY)
    public static void malformedDiscoveriesAreKeptAside(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        load(player, "{\"mitofus:view\": 4, \"mitofus:bestiary\": {species: [{id: \"minecraft:cow\"}, {id: \"minecraft:cow\"}]}}");
        Mob pig = mob(helper, EntityType.PIG);
        helper.assertValueEqual(study(player, pig, TIME), 1, "View is not affected");
        helper.assertValueEqual(Bestiary.get(player), PlayerBestiary.EMPTY, "nothing is recorded over them");
        CompoundTag saved = player.saveWithoutId(new CompoundTag()).getCompound(AttachmentHolder.ATTACHMENTS_NBT_KEY);
        helper.assertTrue(saved.getCompound("mitofus:unreadable_attachments").getCompound("bestiary").contains("raw"), "the original is kept");
        pig.discard();
        helper.succeed();
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void studyingGivesNoExperience(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        var stats = ProgressionService.get(player);
        int vanilla = player.totalExperience;
        Zombie zombie = zombie(helper, 5, true, EARTH);
        study(player, zombie, TIME);
        helper.assertTrue(ProgressionService.get(player).equals(stats) && player.totalExperience == vanilla, "no XP of any kind");
        zombie.discard();
        helper.succeed();
    }

    private static ServerPlayer withClass(GameTestHelper helper, int level) {
        ServerPlayer player = player(helper);
        player.setData(ModAttachments.PLAYER_CLASSES, PlayerClasses.DEFAULT.withSlot(ClassSlot.fresh(0, Mitofus.id("swordsman")).withProgress(level, 0)));
        return player;
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void theTargetShowsWhatFitsEachViewer(GameTestHelper helper) {
        Zombie zombie = zombie(helper, 25, true, EARTH);
        zombie.setHealth(zombie.getMaxHealth() / 2);
        TargetInfo low = TargetInfo.of(withClass(helper, 20), zombie).orElseThrow();
        TargetInfo high = TargetInfo.of(withClass(helper, 30), zombie).orElseThrow();
        helper.assertTrue(low.threat() == Threat.HARD && high.threat() == Threat.WEAK, "the danger depends on the viewer");
        helper.assertTrue(low.elite() && high.elite(), "being an elite does not");
        TestSupport.assertClose(helper, 0.5, low.health(), "the bar is a share of the health");
        helper.assertTrue(TargetInfo.of(player(helper), zombie).orElseThrow().threat() == Threat.UNKNOWN, "no class: unknown");

        Mob cow = mob(helper, EntityType.COW);
        helper.assertTrue(TargetInfo.of(withClass(helper, 20), cow).isEmpty(), "an animal has no level to show");
        Mob smith = TestSupport.smith(helper);
        helper.assertTrue(MobLevelService.get(smith).isLeveled() && TargetInfo.of(withClass(helper, 20), smith).isEmpty(),
                "a leveled character keeps its own label");
        zombie.setInvisible(true);
        helper.assertTrue(TargetInfo.of(withClass(helper, 20), zombie).isEmpty(), "nothing gives away an invisible one");
        zombie.discard();
        cow.discard();
        smith.discard();
        helper.succeed();
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void theFieldBookIsABookAndRawWolfram(GameTestHelper helper) {
        CraftingInput input = CraftingInput.of(2, 1, List.of(new ItemStack(Items.BOOK), new ItemStack(ModItems.RAW_WOLFRAM.get())));
        ItemStack made = helper.getLevel().getRecipeManager().getRecipeFor(RecipeType.CRAFTING, input, helper.getLevel())
                .map(recipe -> recipe.value().assemble(input, helper.getLevel().registryAccess())).orElse(ItemStack.EMPTY);
        helper.assertTrue(made.is(ModItems.FIELD_BOOK.get()) && made.getCount() == 1, "one field book, got " + made);
        helper.succeed();
    }

    /** What cannot be seen teaches no species, element or hint, and the time spent aiming at it does not count once it shows. */
    @GameTest(template = TestSupport.EMPTY)
    public static void anInvisibleCreatureTeachesOnlyViewUntilItShows(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        Mob cow = mob(helper, EntityType.COW);
        cow.setInvisible(true);
        helper.assertTrue(!Bestiary.hint(player, cow), "no hint for a cow nobody sees");
        cow.setInvisible(false);
        helper.assertTrue(Bestiary.hint(player, cow), "the hint comes with one in sight");
        cow.discard();

        Zombie zombie = zombie(helper, 5, false, EARTH);
        zombie.setInvisible(true);
        int view = 0;
        for (int i = 0; i < 2 * ViewRules.OBSERVE_TICKS; i++) {
            view += Observation.observe(player, zombie, TIME) ? 1 : 0;
        }
        helper.assertValueEqual(view, 1, "View works as before");
        helper.assertValueEqual(Bestiary.get(player).count(), 0, "no species from an invisible one");
        zombie.setInvisible(false);
        int needed = Observation.observeTicks(player); // the point of View just gained shortens it a little
        for (int i = 0; i < needed - 1; i++) {
            view += Observation.observe(player, zombie, TIME) ? 1 : 0;
        }
        helper.assertValueEqual(Bestiary.get(player).count(), 0, "it needs a whole study in sight");
        view += Observation.observe(player, zombie, TIME) ? 1 : 0;
        helper.assertTrue(Bestiary.get(player).count() == 1 && Bestiary.get(player).hasSeen(Bestiary.speciesOf(zombie), EARTH), "then the species and its element");
        study(player, zombie, TIME);
        helper.assertTrue(view == 1 && Bestiary.get(player).count() == 1, "once, with no second View point today");

        // Shown just before the end of the study that gives View: that one does not count for the bestiary either.
        Zombie late = zombie(helper, 5, false, FIRE);
        late.setInvisible(true);
        Observation.stop(player);
        for (int i = 0; i < needed - 1; i++) {
            Observation.observe(player, late, TIME);
        }
        late.setInvisible(false);
        helper.assertTrue(Observation.observe(player, late, TIME), "the View point comes on time");
        helper.assertTrue(!Bestiary.get(player).hasSeen(Bestiary.speciesOf(late), FIRE), "one visible tick is not a study");
        zombie.discard();
        late.discard();
        helper.succeed();
    }

    /** The study time is data, one for creatures and characters, and the swords of observation shorten whatever it is. */
    @GameTest(template = TestSupport.EMPTY)
    public static void aReloadChangesTheStudyTime(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        Mob cow = mob(helper, EntityType.COW);
        helper.assertValueEqual(Observation.observeTicks(player), 100, "five seconds");
        try {
            Map<ResourceKey<?>, Map<ResourceLocation, JsonElement>> files = shipped(helper);
            edit(files, ModDatapackRegistries.BESTIARY, json -> json.addProperty("study_ticks", 60));
            reload(helper, files);
            for (int i = 0; i < 59; i++) {
                Observation.observe(player, cow, TIME);
            }
            helper.assertValueEqual(Bestiary.get(player).count(), 0, "one tick short");
            helper.assertTrue(Observation.observe(player, cow, TIME) && Bestiary.get(player).count() == 1, "the View point and the species at 60");
            cow.discard();
            helper.succeed();
        } finally {
            DefinitionOverlay.clearServer();
        }
    }

    /** The threshold is data: a reload applies it to what was already studied, on both sides, and a bad file changes nothing. */
    @GameTest(template = TestSupport.EMPTY)
    public static void aReloadMovesTheThreshold(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        player.setData(ModAttachments.BESTIARY, seven());
        helper.assertTrue(!Bestiary.identifiesElements(player), "seven of eight");
        try {
            Map<ResourceKey<?>, Map<ResourceLocation, JsonElement>> files = shipped(helper);
            edit(files, ModDatapackRegistries.BESTIARY, json -> json.addProperty("element_species", 7));
            reload(helper, files);
            helper.assertTrue(Bestiary.identifiesElements(player), "seven of seven");
            RegistryAccess access = helper.getLevel().registryAccess();
            ReloadableDefinitions.receive(ReloadableDefinitions.encode(RegistryOps.create(NbtOps.INSTANCE, access)), access);
            helper.assertTrue(clientEntry(ModDatapackRegistries.BESTIARY).equals(serverEntry(ModDatapackRegistries.BESTIARY)), "the client reads the same");

            edit(files, ModDatapackRegistries.BESTIARY, json -> json.addProperty("element_species", 0));
            reload(helper, files);
            helper.assertValueEqual(BestiaryBalance.current().elementSpecies(), 7, "a bad file keeps the last good one");
            helper.succeed();
        } finally {
            DefinitionOverlay.clearServer();
            DefinitionOverlay.clearClient();
        }
    }
}
