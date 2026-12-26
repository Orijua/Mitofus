package com.orijua.mitofus.gametest;

import com.orijua.mitofus.Mitofus;
import com.orijua.mitofus.core.config.MaterialRank;
import com.orijua.mitofus.core.registry.ModAttachments;
import com.orijua.mitofus.core.registry.ModBlocks;
import com.orijua.mitofus.core.registry.ModDataComponents;
import com.orijua.mitofus.core.registry.ModItems;
import com.orijua.mitofus.feature.equipment.ItemRating;
import com.orijua.mitofus.feature.npc.ApprenticeAssignments;
import com.orijua.mitofus.feature.npc.ApprenticeContractItem;
import com.orijua.mitofus.feature.npc.ApprenticeMaterials;
import com.orijua.mitofus.feature.npc.ApprenticeRoster;
import com.orijua.mitofus.feature.npc.ApprenticeSmith;
import com.orijua.mitofus.feature.npc.ContainerItems;
import com.orijua.mitofus.feature.npc.Illumination;
import com.orijua.mitofus.feature.npc.MasteryStage;
import com.orijua.mitofus.feature.npc.NpcGrade;
import com.orijua.mitofus.feature.npc.Workshop;
import com.orijua.mitofus.feature.npc.WorkshopEntry;
import com.orijua.mitofus.feature.progression.PlayerStats;
import com.orijua.mitofus.feature.progression.ProgressionService;
import com.orijua.mitofus.feature.progression.ProfessionService;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.TextColor;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.List;
import java.util.Optional;

/** Apprentice blacksmiths (mass production, phase 2): hiring by smithing level, the wage, and forging from chest to barrel. */
@GameTestHolder(Mitofus.MODID)
@PrefixGameTestTemplate(false)
public final class ApprenticeTests {
    private static final BlockPos ANVIL = new BlockPos(1, 1, 1);
    private static final BlockPos CHEST = new BlockPos(0, 1, 1);
    private static final BlockPos BARREL = new BlockPos(2, 1, 1);
    static final BlockPos STAND = new BlockPos(1, 1, 0);

    private ApprenticeTests() {
    }

    /** A player whose smithing level is exactly {@code level}: his own up to 50, and above that as a mastery, which adds five. */
    static ServerPlayer smithOfLevel(GameTestHelper helper, int level) {
        ServerPlayer player = TestSupport.fakePlayer(helper);
        setSmithing(player, level > 50 ? level - 5 : level);
        if (level > 50) {
            TestSupport.master(player, Mitofus.id("blacksmith"));
        }
        return player;
    }

    private static void setSmithing(ServerPlayer player, int level) {
        ProgressionService.set(player, PlayerStats.DEFAULT.withSmithingXp(level * level * 10));
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void apprenticesComeAtFiftyAndOneMoreEveryTenLevels(GameTestHelper helper) {
        ServerPlayer player = smithOfLevel(helper, 49);
        helper.assertTrue(ProgressionService.effectiveSmithingLevel(player) == 49, "level 49");
        BlockPos at = helper.absolutePos(STAND);
        helper.assertTrue(ApprenticeContractItem.hire(player, at).isEmpty(), "not at 49");
        setSmithing(player, 50);
        Optional<ApprenticeSmith> first = ApprenticeContractItem.hire(player, at);
        helper.assertTrue(first.isPresent(), "the first at 50");
        helper.assertTrue(ApprenticeContractItem.hire(player, at).isEmpty(), "only one at 50");
        setSmithing(player, 60);
        helper.assertTrue(ApprenticeContractItem.hire(player, at).isEmpty(), "nor with the XP of 60, while the blacksmith is no mastery");
        // Level 55 and the 5 of the mastery.
        setSmithing(player, 55);
        TestSupport.master(player, Mitofus.id("blacksmith"));
        Optional<ApprenticeSmith> second = ApprenticeContractItem.hire(player, at);
        helper.assertTrue(second.isPresent(), "a second at 60");
        helper.assertTrue(player.getData(ModAttachments.APPRENTICES).size() == 2, "two hired");
        ProfessionService.resetMasteries(player);
        helper.assertTrue(ProgressionService.effectiveSmithingLevel(player) == 50 && player.getData(ModAttachments.APPRENTICES).size() == 2
                && first.get().isAlive() && second.get().isAlive(), "leaving the mastery sends nobody away");
        helper.assertTrue(first.get().isOwnedBy(player) && first.get().smithingLevel() == 5, "a beginner who works for the player");
        first.get().discard();
        second.get().discard();
        helper.succeed();
    }

    /** Cancels every entity joining the level while registered, as a protection mod could. */
    public static final class JoinBlocker {
        @SubscribeEvent
        public void onJoin(EntityJoinLevelEvent event) {
            if (event.getEntity() instanceof ApprenticeSmith) {
                event.setCanceled(true);
            }
        }
    }

    /** F2: a refused appearance keeps the contract, the places and the workshop; the next try works and spends the contract. */
    @GameTest(template = TestSupport.EMPTY)
    public static void aRefusedAppearanceKeepsTheContractUntilAnotherTrySucceeds(GameTestHelper helper) {
        ServerPlayer player = smithOfLevel(helper, 50);
        ItemStack contract = new ItemStack(ModItems.APPRENTICE_CONTRACT.get());
        player.setItemInHand(InteractionHand.MAIN_HAND, contract);
        BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(helper.absolutePos(STAND).below()), Direction.UP, helper.absolutePos(STAND).below(), false);
        UseOnContext use = new UseOnContext(player, InteractionHand.MAIN_HAND, hit);

        JoinBlocker blocker = new JoinBlocker();
        NeoForge.EVENT_BUS.register(blocker);
        InteractionResult refused;
        try {
            refused = contract.getItem().useOn(use);
        } finally {
            NeoForge.EVENT_BUS.unregister(blocker);
        }
        helper.assertTrue(refused == InteractionResult.FAIL, "the cancelled appearance fails: " + refused);
        helper.assertTrue(contract.getCount() == 1, "the contract is kept");
        helper.assertTrue(player.getData(ModAttachments.APPRENTICES).isEmpty(), "no apprentice is recorded, so the place is free");
        helper.assertTrue(Workshop.entries(player).isEmpty(), "and the workshop stays empty");

        InteractionResult done = contract.getItem().useOn(use);
        helper.assertTrue(done == InteractionResult.CONSUME && contract.isEmpty(), "the next try spends the contract: " + done);
        helper.assertTrue(player.getData(ModAttachments.APPRENTICES).size() == 1 && Workshop.entries(player).size() == 1, "and records one apprentice");
        helper.getLevel().getEntitiesOfClass(ApprenticeSmith.class, new AABB(helper.absolutePos(STAND)).inflate(8)).forEach(Entity::discard);
        helper.succeed();
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void smithGivesTheFirstContractOnce(GameTestHelper helper) {
        ServerPlayer player = smithOfLevel(helper, 40);
        ApprenticeContractItem.introduce(player);
        helper.assertTrue(player.getInventory().countItem(ModItems.APPRENTICE_CONTRACT.get()) == 0, "not before 50");
        setSmithing(player, 50);
        ApprenticeContractItem.introduce(player);
        ApprenticeContractItem.introduce(player);
        helper.assertTrue(player.getInventory().countItem(ModItems.APPRENTICE_CONTRACT.get()) == 1, "one contract, once");
        helper.assertTrue(player.getInventory().countItem(ModItems.WORKSHOP_LEDGER.get()) == 1, "and the workshop ledger");
        helper.succeed();
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void theWageBuysWholeDays(GameTestHelper helper) {
        ServerPlayer player = smithOfLevel(helper, 50);
        ApprenticeSmith apprentice = ApprenticeContractItem.hire(player, helper.absolutePos(STAND)).orElseThrow();
        helper.assertTrue(apprentice.daysPaid() == 1, "the first day is on Smith");
        ItemStack vanilla = new ItemStack(Items.EMERALD, 10);
        apprentice.pay(player, vanilla);
        helper.assertTrue(apprentice.daysPaid() == 1 && vanilla.getCount() == 10, "vanilla emeralds pay no day and are not spent");
        ItemStack gold = new ItemStack(ModItems.GOLD_COIN.get(), 10);
        apprentice.pay(player, gold);
        helper.assertTrue(apprentice.daysPaid() == 11 && gold.getCount() == 0, "ten more days for ten gold (one a day): "
                + apprentice.daysPaid() + ", " + gold.getCount() + " left");
        apprentice.discard();
        helper.succeed();
    }

    /** The order's materials leave the chest and the piece lands rated in the barrel; a botch loses the materials. */
    @GameTest(template = TestSupport.EMPTY)
    public static void heForgesFromTheChestIntoTheBarrel(GameTestHelper helper) {
        helper.setBlock(ANVIL, ModBlocks.SMITHING_ANVIL.get());
        helper.setBlock(CHEST, Blocks.CHEST);
        helper.setBlock(BARREL, Blocks.BARREL);
        ServerPlayer player = smithOfLevel(helper, 50);
        ApprenticeSmith apprentice = ApprenticeContractItem.hire(player, helper.absolutePos(STAND)).orElseThrow();
        helper.assertTrue(apprentice.takeOrder(player, ModItems.WOLFRAM_SWORD.get()), "he can forge the Wolfram sword");
        helper.assertFalse(apprentice.takeOrder(player, ModItems.GUADALETE_SWORD.get()), "but not a blueprint's");
        Container chest = helper.getBlockEntity(CHEST);
        Container barrel = helper.getBlockEntity(BARREL);

        helper.assertTrue(apprentice.forgeOne(0.99) == ApprenticeSmith.Status.NO_MATERIALS, "nothing in the chest yet");
        chest.setItem(0, new ItemStack(ModItems.WOLFRAM_INGOT.get(), 4));
        chest.setItem(1, new ItemStack(Items.STICK, 2));
        int before = apprentice.smithingXp();
        helper.assertTrue(apprentice.forgeOne(0.99) == ApprenticeSmith.Status.WORKING, "a piece");
        ItemStack sword = barrel.getItem(0);
        helper.assertTrue(sword.is(ModItems.WOLFRAM_SWORD.get()) && sword.has(ModDataComponents.ITEM_RATING), "a rated sword in the barrel");
        helper.assertTrue(sword.has(ModDataComponents.APPRENTICE_MADE), "marked as an apprentice's piece (#113)");
        helper.assertTrue(chest.getItem(0).getCount() == 2 && chest.getItem(1).getCount() == 1, "its materials left the chest");
        helper.assertTrue(apprentice.smithingXp() > before, "he learned");

        apprentice.forgeOne(0.0);
        helper.assertTrue(chest.getItem(0).isEmpty() && chest.getItem(1).isEmpty(), "a botch spends the materials");
        int pieces = 0;
        for (int i = 0; i < barrel.getContainerSize(); i++) {
            pieces += barrel.getItem(i).isEmpty() ? 0 : 1;
        }
        helper.assertTrue(pieces == 1, "and makes nothing: only the first sword is in the barrel, found " + pieces + " pieces");
        apprentice.discard();
        helper.succeed();
    }

    /**
     * The real loop, as in the client (#115 real-client check 8): an online blacksmith hires a named apprentice with the
     * debug command, gives him the iron sword order by right-clicking him, and he works on his own, step by step, until a
     * marked sword lands in the barrel.
     */
    @GameTest(template = TestSupport.EMPTY, timeoutTicks = 2400)
    public static void heForgesOnHisOwnForAnOnlineMaster(GameTestHelper helper) {
        helper.setBlock(ANVIL, ModBlocks.SMITHING_ANVIL.get());
        helper.setBlock(CHEST, Blocks.CHEST);
        helper.setBlock(BARREL, Blocks.BARREL);
        ServerPlayer player = TestSupport.fakePlayer(helper);
        Vec3 stand = helper.absoluteVec(Vec3.atBottomCenterOf(STAND));
        player.moveTo(stand.x, stand.y, stand.z, 0.0f, 0.0f);
        // Online in this level, as in the client: the apprentice finds his master every step (a fake player never joins).
        helper.getLevel().players().add(player);
        var commands = helper.getLevel().getServer().getCommands();
        var source = player.createCommandSourceStack().withPermission(4);
        commands.performPrefixedCommand(source, "mitofus set mastery blacksmith");
        commands.performPrefixedCommand(source, "mitofus set blacksmith 60");
        commands.performPrefixedCommand(source, "mitofus spawn apprentice named 64");
        ApprenticeSmith apprentice = helper.getLevel().getEntitiesOfClass(ApprenticeSmith.class, new AABB(helper.absolutePos(STAND)).inflate(2))
                .stream().filter(found -> found.isOwnedBy(player)).findFirst().orElseThrow();
        Container chest = helper.getBlockEntity(CHEST);
        chest.setItem(0, new ItemStack(Items.IRON_INGOT, 64));
        chest.setItem(1, new ItemStack(Items.STICK, 16));
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.IRON_SWORD));
        apprentice.interact(player, InteractionHand.MAIN_HAND);
        helper.assertTrue(apprentice.order().filter(Items.IRON_SWORD::equals).isPresent(), "right-clicking with the sword orders it");
        Container barrel = helper.getBlockEntity(BARREL);
        helper.succeedWhen(() -> {
            ItemStack sword = barrel.getItem(0);
            helper.assertTrue(sword.is(Items.IRON_SWORD) && sword.has(ModDataComponents.APPRENTICE_MADE),
                    "a marked iron sword in the barrel; status " + apprentice.status() + ", progress " + apprentice.shownProgress()
                            + ", missing " + apprentice.shownMissing() + ", level " + apprentice.smithingLevel()
                            + ", ingots " + chest.getItem(0).getCount() + ", sticks " + chest.getItem(1).getCount());
            helper.getLevel().players().remove(player);
            apprentice.discard();
        });
    }

    /** How many of {@code item} the master holds plus those lying on the ground (the test player is not online, so they are dropped). */
    private static int returnedCount(GameTestHelper helper, ServerPlayer player, net.minecraft.world.item.Item item) {
        int total = player.getInventory().countItem(item);
        for (ItemEntity drop : helper.getLevel().getEntitiesOfClass(ItemEntity.class, new AABB(helper.absolutePos(STAND)).inflate(6))) {
            total += drop.getItem().is(item) ? drop.getItem().getCount() : 0;
        }
        return total;
    }

    /** A material and a handle that match the same stack: both are taken together, or nothing leaves the container. */
    @GameTest(template = TestSupport.EMPTY)
    public static void overlappingMaterialAndHandleAreReservedTogetherOrNotAtAll(GameTestHelper helper) {
        Ingredient sticks = Ingredient.of(Items.STICK);
        SimpleContainer chest = new SimpleContainer(3);
        chest.setItem(0, new ItemStack(Items.STICK, 2));

        helper.assertTrue(ContainerItems.reserve(List.of(chest), sticks, 2, sticks).isEmpty(), "two sticks cannot pay for two plus a handle");
        helper.assertTrue(chest.getItem(0).getCount() == 2, "and none were taken");

        chest.setItem(1, new ItemStack(Items.STICK));
        int taken = ContainerItems.reserve(List.of(chest), sticks, 2, sticks).stream().mapToInt(ItemStack::getCount).sum();
        helper.assertTrue(taken == 3 && chest.getItem(0).isEmpty() && chest.getItem(1).isEmpty(), "three sticks pay for both: " + taken);
        helper.succeed();
    }

    /** What he holds is given back if the recipe is not the one it was reserved for, and stays if it is. */
    @GameTest(template = TestSupport.EMPTY)
    public static void aReservationThatNoLongerMatchesItsRecipeIsGivenBack(GameTestHelper helper) {
        helper.setBlock(ANVIL, ModBlocks.SMITHING_ANVIL.get());
        helper.setBlock(CHEST, Blocks.CHEST);
        helper.setBlock(BARREL, Blocks.BARREL);
        ServerPlayer player = smithOfLevel(helper, 50);
        ApprenticeSmith apprentice = ApprenticeContractItem.hire(player, helper.absolutePos(STAND)).orElseThrow();
        apprentice.takeOrder(player, ModItems.WOLFRAM_SWORD.get());
        Container chest = helper.getBlockEntity(CHEST);
        Container barrel = helper.getBlockEntity(BARREL);

        // Saved and reloaded unchanged: he finishes the piece.
        chest.setItem(0, new ItemStack(ModItems.WOLFRAM_INGOT.get(), 2));
        chest.setItem(1, new ItemStack(Items.STICK));
        helper.assertTrue(apprentice.startPiece() == ApprenticeSmith.Status.WORKING, "he starts");
        CompoundTag saved = new CompoundTag();
        apprentice.addAdditionalSaveData(saved);
        apprentice.readAdditionalSaveData(saved);
        helper.assertTrue(apprentice.forgeOne(0.99) == ApprenticeSmith.Status.WORKING && barrel.getItem(0).is(ModItems.WOLFRAM_SWORD.get()),
                "an unchanged reservation finishes");
        barrel.setItem(0, ItemStack.EMPTY);

        // An old save with no recipe id: the materials go back, nothing is forged.
        chest.setItem(0, new ItemStack(ModItems.WOLFRAM_INGOT.get(), 2));
        chest.setItem(1, new ItemStack(Items.STICK));
        apprentice.startPiece();
        saved = new CompoundTag();
        apprentice.addAdditionalSaveData(saved);
        saved.remove("OnAnvilRecipe");
        apprentice.readAdditionalSaveData(saved);
        apprentice.forgeOne(0.99);
        helper.assertTrue(barrel.getItem(0).isEmpty(), "nothing forged from an unknown reservation");
        helper.assertTrue(returnedCount(helper, player, ModItems.WOLFRAM_INGOT.get()) == 2
                && returnedCount(helper, player, Items.STICK) == 1, "the materials were given back");

        // Same id but the reserved ingredients no longer cover the recipe: back to the master again.
        chest.setItem(0, new ItemStack(ModItems.WOLFRAM_INGOT.get(), 2));
        chest.setItem(1, new ItemStack(Items.STICK));
        apprentice.startPiece();
        saved = new CompoundTag();
        apprentice.addAdditionalSaveData(saved);
        ListTag held = saved.getList("OnAnvil", 10);
        held.remove(held.size() - 1);
        apprentice.readAdditionalSaveData(saved);
        apprentice.forgeOne(0.99);
        helper.assertTrue(barrel.getItem(0).isEmpty(), "nothing forged from an incomplete reservation");
        helper.assertTrue(returnedCount(helper, player, ModItems.WOLFRAM_INGOT.get()) == 4, "the rest of it was given back too");
        apprentice.discard();
        helper.succeed();
    }

    /** Ranked planks add their skill to his pieces too; in a mix, the worst of them counts. */
    @GameTest(template = TestSupport.EMPTY)
    public static void selectPlanksHelpTheApprenticeToo(GameTestHelper helper) {
        helper.setBlock(ANVIL, ModBlocks.SMITHING_ANVIL.get());
        helper.setBlock(CHEST, Blocks.CHEST);
        helper.setBlock(BARREL, Blocks.BARREL);
        ServerPlayer player = smithOfLevel(helper, 50);
        ApprenticeSmith apprentice = ApprenticeContractItem.hire(player, helper.absolutePos(STAND)).orElseThrow();
        apprentice.setSmithingXp(50 * 50 * 10); // a new one only makes Common pieces
        apprentice.takeOrder(player, Items.WOODEN_SWORD);
        Container chest = helper.getBlockEntity(CHEST);
        Container barrel = helper.getBlockEntity(BARREL);
        ItemStack select = new ItemStack(ModItems.RANKED_PLANKS.get(MaterialRank.SELECT).get());
        ItemStack best = new ItemStack(ModItems.RANKED_PLANKS.get(MaterialRank.MASTERWORK).get());
        ItemStack oak = new ItemStack(Items.OAK_PLANKS);
        CompoundTag asHired = new CompoundTag();
        apprentice.addAdditionalSaveData(asHired);
        int[] total = new int[4];
        for (int seed = 0; seed < 1000; seed++) {
            List<List<ItemStack>> materials = List.of(List.of(oak, oak), List.of(select, oak), List.of(select, select), List.of(best, select));
            for (int i = 0; i < materials.size(); i++) {
                apprentice.readAdditionalSaveData(asHired); // with no more practice than the others had
                chest.setItem(0, materials.get(i).get(0).copy());
                chest.setItem(1, materials.get(i).get(1).copy());
                chest.setItem(2, new ItemStack(Items.STICK));
                apprentice.getRandom().setSeed(seed * 0x9E3779B97F4A7C15L); // seeds in a row would all roll alike
                helper.assertTrue(apprentice.forgeOne(0.99) == ApprenticeSmith.Status.WORKING && barrel.getItem(0).is(Items.WOODEN_SWORD) && chest.isEmpty(), "one sword");
                total[i] += barrel.getItem(0).get(ModDataComponents.ITEM_RATING).ordinal();
                barrel.setItem(0, ItemStack.EMPTY);
            }
        }
        helper.assertValueEqual(total[1], total[0], "a mix is worth the same as ordinary planks");
        helper.assertValueEqual(total[3], total[2], "Masterwork with Select is worth the same as Select");
        helper.assertTrue(total[2] > total[0], "Select planks come out better: " + total[2] + " against " + total[0]);
        apprentice.discard();
        helper.succeed();
    }

    /**
     * He says what he lacks (the Wolfram sword's stick, found in the playtest), takes the materials when he starts a piece,
     * and gives an unfinished piece's materials back when the order is cancelled.
     */
    @GameTest(template = TestSupport.EMPTY)
    public static void heSaysWhatHeLacksAndReturnsAnUnfinishedPiece(GameTestHelper helper) {
        helper.setBlock(ANVIL, ModBlocks.SMITHING_ANVIL.get());
        helper.setBlock(CHEST, Blocks.CHEST);
        ServerPlayer player = smithOfLevel(helper, 50);
        ApprenticeSmith apprentice = ApprenticeContractItem.hire(player, helper.absolutePos(STAND)).orElseThrow();
        apprentice.takeOrder(player, ModItems.WOLFRAM_SWORD.get());
        Container chest = helper.getBlockEntity(CHEST);
        chest.setItem(0, new ItemStack(ModItems.WOLFRAM_INGOT.get(), 2));

        helper.assertTrue(apprentice.startPiece() == ApprenticeSmith.Status.NO_OUTPUT, "no barrel: nowhere for the piece");
        helper.setBlock(BARREL, Blocks.BARREL);
        helper.assertTrue(apprentice.startPiece() == ApprenticeSmith.Status.NO_MATERIALS, "the ingots alone are not enough");
        ItemStack missing = apprentice.shownMissing();
        helper.assertTrue(missing.is(Items.STICK) && missing.getCount() == 1, "he lacks one stick: " + missing);
        helper.assertTrue(chest.getItem(0).getCount() == 2, "nothing taken while something is missing");

        chest.setItem(1, new ItemStack(Items.STICK));
        helper.assertTrue(apprentice.startPiece() == ApprenticeSmith.Status.WORKING, "now he starts");
        helper.assertTrue(apprentice.shownMissing().isEmpty(), "and lacks nothing");
        helper.assertTrue(chest.getItem(0).isEmpty() && chest.getItem(1).isEmpty(), "the materials leave the chest at the start");

        apprentice.cancelOrder(player);
        helper.assertTrue(player.getInventory().countItem(ModItems.WOLFRAM_INGOT.get()) == 2
                && player.getInventory().countItem(Items.STICK) == 1, "cancelling gives the unfinished piece's materials back");
        apprentice.discard();
        helper.succeed();
    }

    /** Assigned containers (not touching the anvil) replace the anvil's; once one is broken he goes back to the anvil's. */
    @GameTest(template = TestSupport.EMPTY)
    public static void heUsesTheContainersHisMasterAssigns(GameTestHelper helper) {
        BlockPos store = new BlockPos(0, 1, 2);
        BlockPos crate = new BlockPos(2, 1, 2);
        helper.setBlock(ANVIL, ModBlocks.SMITHING_ANVIL.get());
        helper.setBlock(CHEST, Blocks.CHEST);
        helper.setBlock(BARREL, Blocks.BARREL);
        helper.setBlock(store, Blocks.CHEST);
        helper.setBlock(crate, Blocks.BARREL);
        ServerPlayer player = smithOfLevel(helper, 50);
        ApprenticeSmith apprentice = ApprenticeContractItem.hire(player, helper.absolutePos(STAND)).orElseThrow();
        apprentice.takeOrder(player, ModItems.WOLFRAM_SWORD.get());
        Container chest = helper.getBlockEntity(CHEST);
        Container barrel = helper.getBlockEntity(BARREL);
        Container storeChest = helper.getBlockEntity(store);
        Container crateBarrel = helper.getBlockEntity(crate);
        chest.setItem(0, new ItemStack(ModItems.WOLFRAM_INGOT.get(), 2));
        chest.setItem(1, new ItemStack(Items.STICK, 1));
        storeChest.setItem(0, new ItemStack(ModItems.WOLFRAM_INGOT.get(), 2));
        storeChest.setItem(1, new ItemStack(Items.STICK, 1));

        helper.assertTrue(apprentice.assign(player, ApprenticeSmith.Slot.MATERIALS, helper.absolutePos(store)), "a chest near the anvil");
        ApprenticeAssignments.start(player, apprentice, ApprenticeSmith.Slot.OUTPUT);
        helper.assertTrue(ApprenticeAssignments.click(player, helper.absolutePos(crate)), "the armed click picks the barrel");
        helper.assertTrue(apprentice.assigned(ApprenticeSmith.Slot.OUTPUT).equals(Optional.of(helper.absolutePos(crate))), "assigned");
        helper.assertFalse(ApprenticeAssignments.click(player, helper.absolutePos(crate)), "one click per Assign");

        helper.assertTrue(apprentice.forgeOne(0.99) == ApprenticeSmith.Status.WORKING, "a piece");
        helper.assertTrue(storeChest.getItem(0).isEmpty() && chest.getItem(0).getCount() == 2, "from the assigned chest only");
        helper.assertTrue(crateBarrel.getItem(0).is(ModItems.WOLFRAM_SWORD.get()) && barrel.getItem(0).isEmpty(), "into the assigned barrel only");

        helper.setBlock(store, Blocks.AIR);
        helper.assertTrue(apprentice.forgeOne(0.99) == ApprenticeSmith.Status.WORKING, "the broken chest is forgotten");
        helper.assertTrue(apprentice.assigned(ApprenticeSmith.Slot.MATERIALS).isEmpty() && chest.getItem(0).isEmpty(), "and the anvil's is used");

        apprentice.clearAssignments(player);
        helper.assertTrue(apprentice.assigned(ApprenticeSmith.Slot.OUTPUT).isEmpty(), "cleared");
        apprentice.discard();
        helper.succeed();
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void onlyNearbyContainersCanBeAssigned(GameTestHelper helper) {
        helper.setBlock(CHEST, Blocks.CHEST);
        ServerPlayer player = smithOfLevel(helper, 50);
        ApprenticeSmith apprentice = ApprenticeContractItem.hire(player, helper.absolutePos(STAND)).orElseThrow();
        helper.assertFalse(apprentice.assign(player, ApprenticeSmith.Slot.MATERIALS, helper.absolutePos(ANVIL)), "air holds nothing");
        BlockPos far = helper.absolutePos(STAND).south(ApprenticeSmith.ASSIGN_REACH + 4);
        apprentice.setPos(far.getX() + 0.5, far.getY(), far.getZ() + 0.5); // no anvil: measured from himself
        helper.assertFalse(apprentice.assign(player, ApprenticeSmith.Slot.MATERIALS, helper.absolutePos(CHEST)), "too far");
        helper.assertTrue(apprentice.assigned(ApprenticeSmith.Slot.MATERIALS).isEmpty(), "nothing assigned");
        apprentice.discard();
        helper.succeed();
    }

    /** Gold, diamond and the master metals wait for the right stage; iron and wolfram are a beginner's. */
    @GameTest(template = TestSupport.EMPTY)
    public static void materialsNeedTheirMastery(GameTestHelper helper) {
        helper.assertTrue(ApprenticeMaterials.requiredStage(Ingredient.of(Items.IRON_INGOT)) == MasteryStage.BEGINNER, "iron");
        helper.assertTrue(ApprenticeMaterials.requiredStage(Ingredient.of(ModItems.WOLFRAM_INGOT.get())) == MasteryStage.BEGINNER, "wolfram");
        helper.assertTrue(ApprenticeMaterials.requiredStage(Ingredient.of(Items.GOLD_INGOT)) == MasteryStage.INTERMEDIATE, "gold");
        helper.assertTrue(ApprenticeMaterials.requiredStage(Ingredient.of(Items.DIAMOND)) == MasteryStage.ADVANCED, "diamond");
        helper.assertTrue(ApprenticeMaterials.requiredStage(Ingredient.of(ModItems.MITHRIL_INGOT.get(), Items.IRON_INGOT)) == MasteryStage.MASTER,
                "the hardest item in the ingredient decides");
        helper.succeed();
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void hisGradeDecidesHowFarHeGrows(GameTestHelper helper) {
        ServerPlayer player = smithOfLevel(helper, 80);
        ApprenticeSmith apprentice = ApprenticeContractItem.hire(player, helper.absolutePos(STAND)).orElseThrow();
        apprentice.setGrade(NpcGrade.NORMAL);
        apprentice.setSmithingXp(65 * 65 * 10);
        helper.assertTrue(apprentice.smithingLevel() == 40 && apprentice.stage() == MasteryStage.ADVANCED, "a normal NPC stops at 40");
        apprentice.setGrade(NpcGrade.NAMED);
        helper.assertTrue(apprentice.smithingLevel() == 65 && apprentice.stage() == MasteryStage.MASTER, "a named one goes on");
        helper.assertTrue(apprentice.shownLevel() == 65 && apprentice.shownStage() == MasteryStage.MASTER, "synced to the window");
        helper.assertTrue(apprentice.getCustomName().getStyle().getColor() == TextColor.fromLegacyFormat(ChatFormatting.GOLD), "with a gold name");
        apprentice.discard();
        helper.succeed();
    }

    /** Only a Master: by his own Unique piece, or by watching his master forge a Legendary nearby (illumination). */
    @GameTest(template = TestSupport.EMPTY)
    public static void aMasterBecomesACraftsman(GameTestHelper helper) {
        ServerPlayer player = smithOfLevel(helper, 80);
        player.moveTo(helper.absoluteVec(Vec3.atBottomCenterOf(STAND)));
        ApprenticeSmith master = ApprenticeContractItem.hire(player, helper.absolutePos(STAND)).orElseThrow();
        ApprenticeSmith advanced = ApprenticeContractItem.hire(player, helper.absolutePos(STAND)).orElseThrow();
        ApprenticeSmith proud = ApprenticeContractItem.hire(player, helper.absolutePos(STAND)).orElseThrow();
        for (ApprenticeSmith apprentice : new ApprenticeSmith[]{master, advanced, proud}) {
            apprentice.setGrade(NpcGrade.SEMI_NAMED);
            apprentice.setSmithingXp(65 * 65 * 10);
        }
        advanced.setSmithingXp(50 * 50 * 10);

        helper.assertTrue(Illumination.enlighten(player, ItemRating.EPIC) == 0, "an Epic enlightens nobody");
        helper.assertTrue(Illumination.enlighten(player, ItemRating.LEGENDARY) == 2, "a Legendary enlightens both Masters");
        helper.assertTrue(master.isCraftsman() && !advanced.isCraftsman(), "not the Advanced one");
        helper.assertTrue(master.getCustomName().getString().endsWith(Component.translatable("entity.mitofus.apprentice_smith.craftsman_suffix").getString()),
                "his name says it");

        advanced.setSmithingXp(65 * 65 * 10);
        helper.assertFalse(advanced.judgePiece(ItemRating.EPIC, true), "his own Epic is not a masterpiece");
        helper.assertTrue(advanced.judgePiece(ItemRating.UNIQUE, true), "his own Unique is");
        master.discard();
        advanced.discard();
        proud.discard();
        helper.succeed();
    }

    /** The Workshop tab's entry appears at hiring, follows his order and goes away when he is dismissed. */
    @GameTest(template = TestSupport.EMPTY)
    public static void theWorkshopFollowsHisApprentices(GameTestHelper helper) {
        ServerPlayer player = smithOfLevel(helper, 50);
        ApprenticeSmith apprentice = ApprenticeContractItem.hire(player, helper.absolutePos(STAND)).orElseThrow();
        List<WorkshopEntry> entries = Workshop.entries(player);
        helper.assertTrue(entries.size() == 1 && entries.get(0).name().equals(apprentice.baseName())
                && entries.get(0).statusValue() == ApprenticeSmith.Status.NO_ORDER && entries.get(0).daysPaid() == 1, "listed at hiring");
        apprentice.takeOrder(player, ModItems.WOLFRAM_SWORD.get());
        Workshop.report(player, apprentice);
        helper.assertTrue(Workshop.entries(player).get(0).order().equals(Optional.of(BuiltInRegistries.ITEM.getKey(ModItems.WOLFRAM_SWORD.get()))),
                "with his order");
        helper.assertTrue(Workshop.entries(player).get(0).progress() == 0 && Workshop.entries(player).get(0).missing().isEmpty(),
                "nothing on the anvil and nothing missing yet");
        helper.assertTrue(!Workshop.entries(player).get(0).isStale(helper.getLevel().getGameTime())
                        && Workshop.entries(player).get(0).isStale(helper.getLevel().getGameTime() + WorkshopEntry.STALE_TICKS + 1),
                "fresh now, stale if he stops reporting");
        apprentice.dismiss(player);
        helper.assertTrue(Workshop.entries(player).isEmpty(), "gone when dismissed");
        helper.succeed();
    }

    /** A wage that was paid stays paid across a save and reload of the apprentice, and the master is charged only once. */
    @GameTest(template = TestSupport.EMPTY)
    public static void aPaidWageSurvivesSavingAndReloading(GameTestHelper helper) {
        ServerPlayer player = smithOfLevel(helper, 50);
        ApprenticeSmith apprentice = ApprenticeContractItem.hire(player, helper.absolutePos(STAND)).orElseThrow();
        player.getInventory().add(new ItemStack(ModItems.GOLD_COIN.get(), 5));
        helper.assertTrue(apprentice.payDay(player), "a day is paid");
        long balance = com.orijua.mitofus.feature.economy.Wallet.balance(player);
        CompoundTag saved = new CompoundTag();
        apprentice.addAdditionalSaveData(saved);
        apprentice.readAdditionalSaveData(saved);
        helper.assertTrue(apprentice.daysPaid() == 2, "the paid day is still there after a reload: " + apprentice.daysPaid());
        helper.assertTrue(com.orijua.mitofus.feature.economy.Wallet.balance(player) == balance, "and nothing more was charged");
        apprentice.discard();
        helper.succeed();
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void hisWindowPaysADayFromTheInventory(GameTestHelper helper) {
        ServerPlayer player = smithOfLevel(helper, 50);
        ApprenticeSmith apprentice = ApprenticeContractItem.hire(player, helper.absolutePos(STAND)).orElseThrow();
        helper.assertFalse(apprentice.payDay(player), "no gold");
        player.getInventory().add(new ItemStack(Items.EMERALD, 5));
        helper.assertFalse(apprentice.payDay(player), "vanilla emeralds do not pay");
        helper.assertTrue(player.getInventory().countItem(Items.EMERALD) == 5, "and are not spent");
        player.getInventory().clearContent();
        player.getInventory().add(new ItemStack(ModItems.GOLD_COIN.get(), 5));
        helper.assertTrue(apprentice.payDay(player), "one gold from the inventory");
        helper.assertTrue(apprentice.daysPaid() == 2 && apprentice.shownDaysPaid() == 2, "two days, synced to the window");
        helper.assertTrue(com.orijua.mitofus.feature.economy.Wallet.balance(player) == 400, "four gold left in the purse");
        apprentice.takeOrder(player, ModItems.WOLFRAM_SWORD.get());
        helper.assertTrue(apprentice.shownOrder().is(ModItems.WOLFRAM_SWORD.get()), "the order is synced");
        apprentice.cancelOrder(player);
        helper.assertTrue(apprentice.order().isEmpty() && apprentice.shownOrder().isEmpty(), "cancelled");
        apprentice.discard();
        helper.succeed();
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void hisWageIsTakenFromTheOffhandButNotFromArmorOrTheCraftingGrid(GameTestHelper helper) {
        ServerPlayer player = smithOfLevel(helper, 50);
        ApprenticeSmith apprentice = ApprenticeContractItem.hire(player, helper.absolutePos(STAND)).orElseThrow();
        player.getInventory().clearContent();
        player.getInventory().setItem(40, new ItemStack(ModItems.GOLD_COIN.get(), 1)); // the offhand
        helper.assertTrue(apprentice.payDay(player), "the only gold is in the offhand and it pays");
        helper.assertTrue(player.getInventory().getItem(40).isEmpty(), "and the offhand is empty: " + player.getInventory().getItem(40));

        player.getInventory().clearContent();
        player.getInventory().setItem(36, new ItemStack(ModItems.GOLD_COIN.get(), 3)); // an armor slot
        player.inventoryMenu.getCraftSlots().setItem(0, new ItemStack(ModItems.GOLD_COIN.get(), 3));
        int paid = apprentice.daysPaid();
        helper.assertFalse(apprentice.payDay(player), "gold in armor or in the crafting grid does not pay");
        helper.assertTrue(player.getInventory().getItem(36).getCount() == 3 && player.inventoryMenu.getCraftSlots().getItem(0).getCount() == 3,
                "and is not touched");
        helper.assertTrue(apprentice.daysPaid() == paid, "no day was added");
        player.inventoryMenu.getCraftSlots().clearContent();
        apprentice.discard();
        helper.succeed();
    }

    /** Hires {@code count} apprentices for a player of smithing level 50 + 10 per extra one. */
    private static ServerPlayer masterWith(GameTestHelper helper, int allowed) {
        return smithOfLevel(helper, 40 + 10 * allowed);
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void aKilledApprenticeFreesHisSlot(GameTestHelper helper) {
        ServerPlayer player = masterWith(helper, 2);
        BlockPos at = helper.absolutePos(STAND);
        ApprenticeSmith first = ApprenticeContractItem.hire(player, at).orElseThrow();
        ApprenticeSmith second = ApprenticeContractItem.hire(player, at).orElseThrow();
        Workshop.report(player, first);
        helper.assertTrue(Workshop.entries(player).stream().anyMatch(e -> e.apprentice().equals(first.getUUID())), "he is in the Workshop tab");
        helper.assertTrue(ApprenticeContractItem.hire(player, at).isEmpty(), "full: no third");

        first.remove(Entity.RemovalReason.KILLED);
        ApprenticeSmith third = ApprenticeContractItem.hire(player, at).orElse(null);
        helper.assertTrue(third != null, "the dead one's place is free again");
        helper.assertFalse(player.getData(ModAttachments.APPRENTICES).contains(first.getUUID()), "he is off the list");
        helper.assertTrue(player.getData(ModAttachments.APPRENTICES).size() == 2, "two on the list");
        helper.assertTrue(Workshop.entries(player).stream().noneMatch(e -> e.apprentice().equals(first.getUUID())), "and out of the Workshop tab");
        second.discard();
        third.discard();
        ApprenticeRoster.apply(player);
        helper.succeed();
    }

    /** The master is not around (a fake player is not in the level's player list): the loss waits for his login. */
    @GameTest(template = TestSupport.EMPTY)
    public static void aKilledApprenticeOfAnOfflineMasterIsFreedAtLogin(GameTestHelper helper) {
        ServerPlayer player = masterWith(helper, 1);
        ApprenticeSmith apprentice = ApprenticeContractItem.hire(player, helper.absolutePos(STAND)).orElseThrow();
        Workshop.report(player, apprentice);
        apprentice.remove(Entity.RemovalReason.KILLED);
        helper.assertTrue(player.getData(ModAttachments.APPRENTICES).contains(apprentice.getUUID()), "still listed while he is away");
        helper.assertTrue(ApprenticeRoster.apply(player) == 1, "the login frees one");
        helper.assertTrue(player.getData(ModAttachments.APPRENTICES).isEmpty(), "the list is empty");
        helper.assertTrue(Workshop.entries(player).isEmpty(), "and so is the Workshop tab");
        helper.assertTrue(ApprenticeRoster.apply(player) == 0, "it is applied once");
        helper.succeed();
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void unloadingTheChunkIsNotADeath(GameTestHelper helper) {
        ServerPlayer player = masterWith(helper, 1);
        ApprenticeSmith apprentice = ApprenticeContractItem.hire(player, helper.absolutePos(STAND)).orElseThrow();
        apprentice.remove(Entity.RemovalReason.UNLOADED_TO_CHUNK);
        helper.assertTrue(ApprenticeRoster.apply(player) == 0, "nothing to free");
        helper.assertTrue(player.getData(ModAttachments.APPRENTICES).contains(apprentice.getUUID()), "he stays on the list");
        helper.succeed();
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void aDismissedApprenticeIsNotReportedAsLost(GameTestHelper helper) {
        ServerPlayer player = masterWith(helper, 1);
        ApprenticeSmith apprentice = ApprenticeContractItem.hire(player, helper.absolutePos(STAND)).orElseThrow();
        apprentice.dismiss(player);
        helper.assertTrue(player.getData(ModAttachments.APPRENTICES).isEmpty(), "off the list");
        helper.assertTrue(ApprenticeRoster.apply(player) == 0, "and not pending either");
        helper.succeed();
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void aDeadApprenticeDropsHisHammer(GameTestHelper helper) {
        ServerPlayer player = masterWith(helper, 1);
        ApprenticeSmith apprentice = ApprenticeContractItem.hire(player, helper.absolutePos(STAND)).orElseThrow();
        apprentice.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.DIAMOND));
        Vec3 where = apprentice.position();
        apprentice.remove(Entity.RemovalReason.KILLED);
        List<ItemEntity> dropped = helper.getLevel().getEntitiesOfClass(ItemEntity.class, new AABB(where, where).inflate(3),
                item -> item.getItem().is(Items.DIAMOND));
        helper.assertTrue(dropped.size() == 1, "his hammer falls where he died, got " + dropped.size());
        dropped.forEach(ItemEntity::discard);
        ApprenticeRoster.apply(player);
        helper.succeed();
    }
}
