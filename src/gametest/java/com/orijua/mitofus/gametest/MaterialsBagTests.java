package com.orijua.mitofus.gametest;

import com.google.gson.JsonElement;
import com.orijua.mitofus.Mitofus;
import com.orijua.mitofus.core.config.MaterialsBagBalance;
import com.orijua.mitofus.core.registry.DefinitionOverlay;
import com.orijua.mitofus.core.registry.ModAttachments;
import com.orijua.mitofus.core.registry.ModDatapackRegistries;
import com.orijua.mitofus.core.registry.ModItems;
import com.orijua.mitofus.feature.bag.BagContents;
import com.orijua.mitofus.feature.bag.BagMenu;
import com.orijua.mitofus.feature.bag.BagOccupancy;
import com.orijua.mitofus.feature.bag.MaterialsBag;
import com.orijua.mitofus.feature.bag.MaterialsBagItem;
import com.orijua.mitofus.feature.progression.ProfessionService;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.Connection;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.protocol.common.ClientboundCustomPayloadPacket;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.stats.Stats;
import net.minecraft.tags.TagKey;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.CraftingMenu;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.DyeItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.neoforged.neoforge.attachment.AttachmentHolder;
import net.neoforged.neoforge.attachment.AttachmentSync;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.TriState;
import net.neoforged.neoforge.event.entity.player.ItemEntityPickupEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.network.payload.SyncAttachmentsPayload;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.stream.IntStream;

/** The materials bag: whose the contents are, what goes in and by which way, and that nothing is ever lost or doubled. */
@GameTestHolder(Mitofus.MODID)
@PrefixGameTestTemplate(false)
public final class MaterialsBagTests {
    private static final TagKey<Item> MATERIALS = TagKey.create(Registries.ITEM, Mitofus.id("bag_materials"));
    private static final ResourceLocation TAILOR = Mitofus.id("tailor");
    /** The shipped size. */
    private static final int SLOTS = 18;
    /** Never in the tag: stands for a material that has left it. */
    private static final Item FORBIDDEN = Items.STICK;

    private MaterialsBagTests() {
    }

    private static ServerPlayer player(GameTestHelper helper) {
        ServerPlayer player = TestSupport.realPlayer(helper.getLevel(), GameType.SURVIVAL);
        player.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(ModItems.MATERIALS_BAG.get()));
        return player;
    }

    /** Uses the bag in the off hand, as a right click does. */
    private static BagMenu open(GameTestHelper helper, ServerPlayer player) {
        player.getOffhandItem().use(player.level(), player, InteractionHand.OFF_HAND);
        helper.assertTrue(player.containerMenu instanceof BagMenu, "the bag opens");
        return (BagMenu) player.containerMenu;
    }

    private static void store(ServerPlayer player, int slot, ItemStack stack) {
        List<MaterialsBag.Entry> entries = new java.util.ArrayList<>(saved(player).of(MaterialsBag.DEFAULT));
        entries.add(new MaterialsBag.Entry(slot, (CompoundTag) stack.save(player.registryAccess())));
        player.setData(ModAttachments.MATERIALS_BAG.get(), MaterialsBag.EMPTY.with(MaterialsBag.DEFAULT, entries));
    }

    private static MaterialsBag saved(ServerPlayer player) {
        return player.getData(ModAttachments.MATERIALS_BAG.get());
    }

    private static int inBag(ServerPlayer player, Item item) {
        return saved(player).of(MaterialsBag.DEFAULT).stream().map(entry -> ItemStack.parseOptional(player.registryAccess(), entry.item()))
                .filter(stack -> stack.is(item)).mapToInt(ItemStack::getCount).sum();
    }

    private static int carried(ServerPlayer player, Item item) {
        return player.getInventory().countItem(item) + (player.containerMenu.getCarried().is(item) ? player.containerMenu.getCarried().getCount() : 0);
    }

    /** The window's slot of an inventory slot: the main rows come first and the hotbar last. */
    private static int slotOf(AbstractContainerMenu menu, int inventorySlot) {
        int bag = menu.slots.size() - 36;
        return inventorySlot < 9 ? bag + 27 + inventorySlot : bag + inventorySlot - 9;
    }

    private static ItemEntity dropped(ServerPlayer player, ItemStack stack) {
        ItemEntity entity = new ItemEntity(player.level(), player.getX(), player.getY(), player.getZ(), stack);
        entity.setNoPickUpDelay();
        return entity;
    }

    /** Walks over {@code stack}; returns how many are left on the ground. */
    private static int pickUp(ServerPlayer player, ItemStack stack) {
        ItemEntity entity = dropped(player, stack);
        entity.playerTouch(player);
        return entity.isRemoved() ? 0 : entity.getItem().getCount();
    }

    private static void counts(GameTestHelper helper, ServerPlayer player, Item item, int bag, int inventory, String when) {
        helper.assertValueEqual(inBag(player, item), bag, "in the bag, " + when);
        helper.assertValueEqual(carried(player, item), inventory, "on the player, " + when);
    }

    private static void withRows(GameTestHelper helper, int rows, Runnable action) {
        Map<ResourceKey<?>, Map<ResourceLocation, JsonElement>> files = BalanceReloadTests.shipped(helper);
        BalanceReloadTests.edit(files, ModDatapackRegistries.MATERIALS_BAG, json -> json.addProperty("rows", rows));
        try {
            BalanceReloadTests.reload(helper, files);
            action.run();
        } finally {
            DefinitionOverlay.clearServer();
            DefinitionOverlay.clearClient();
        }
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void everyBagOpensTheSameContentsAlsoAfterLosingIt(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        BagMenu first = open(helper, player);
        helper.assertValueEqual(first.getContainer().getContainerSize(), SLOTS, "two rows");
        player.getInventory().setItem(0, new ItemStack(Items.OAK_LOG, 40));
        first.clicked(slotOf(first, 0), 0, ClickType.QUICK_MOVE, player);
        counts(helper, player, Items.OAK_LOG, 40, 0, "after storing");
        player.closeContainer();
        player.getInventory().clearContent();
        player.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(ModItems.MATERIALS_BAG.get()));
        BagMenu second = open(helper, player);
        helper.assertTrue(second.getSlot(0).getItem().is(Items.OAK_LOG) && second.getSlot(0).getItem().getCount() == 40, "a new bag shows them");
        ServerPlayer other = player(helper);
        helper.assertTrue(open(helper, other).getContainer().isEmpty(), "another character's bag is their own");
        helper.succeed();
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void deathAndLeavingTheGameKeepTheContents(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        store(player, 5, new ItemStack(ModItems.RANKED_POTATOES.values().iterator().next().get(), 7));
        MaterialsBag before = saved(player);
        ServerPlayer again = TestSupport.realPlayer(helper.getLevel(), GameType.SURVIVAL);
        again.load(player.saveWithoutId(new CompoundTag()));
        helper.assertTrue(saved(again).equals(before), "saved with the character");

        BagMenu open = open(helper, player);
        player.setHealth(0);
        helper.assertFalse(open.stillValid(player), "the window of a dead player takes no more clicks");
        ServerPlayer respawned = TestSupport.realPlayer(helper.getLevel(), GameType.SURVIVAL);
        respawned.restoreFrom(player, false);
        helper.assertTrue(saved(respawned).equals(before), "kept on death");
        helper.succeed();
    }

    /** Every click that could put something in, with an item the bag does not take: into an empty slot and on top of its equal. */
    @GameTest(template = TestSupport.EMPTY)
    public static void whatIsNotAMaterialNeverGoesIn(GameTestHelper helper) {
        for (Item item : List.of(FORBIDDEN, Items.IRON_SWORD, ModItems.MATERIALS_BAG.get())) {
            for (boolean equalInside : new boolean[]{false, true}) {
                ServerPlayer player = player(helper);
                if (equalInside) {
                    store(player, 0, new ItemStack(item));
                }
                int stored = equalInside ? 1 : 0;
                BagMenu menu = open(helper, player);
                player.getInventory().setItem(0, new ItemStack(item));
                int own = carried(player, item);
                String what = item + (equalInside ? " on its equal" : "");

                menu.clicked(slotOf(menu, 0), 0, ClickType.QUICK_MOVE, player);
                counts(helper, player, item, stored, own, "shift-click, " + what);
                IntStream.range(0, 36).filter(i -> player.getInventory().getItem(i).is(item)).forEach(i -> player.getInventory().setItem(i, ItemStack.EMPTY));
                player.getInventory().setItem(0, new ItemStack(item));

                menu.clicked(1, 0, ClickType.SWAP, player);
                menu.clicked(0, 0, ClickType.SWAP, player);
                counts(helper, player, item, stored, own, "number key, " + what);

                menu.clicked(slotOf(menu, 0), 0, ClickType.PICKUP, player);
                menu.clicked(1, 0, ClickType.PICKUP, player);
                menu.clicked(1, 1, ClickType.PICKUP, player);
                counts(helper, player, item, stored, own, "clicks, " + what);

                menu.clicked(-999, AbstractContainerMenu.getQuickcraftMask(0, 0), ClickType.QUICK_CRAFT, player);
                for (int slot : new int[]{1, 2, 3}) {
                    menu.clicked(slot, AbstractContainerMenu.getQuickcraftMask(1, 0), ClickType.QUICK_CRAFT, player);
                }
                menu.clicked(-999, AbstractContainerMenu.getQuickcraftMask(2, 0), ClickType.QUICK_CRAFT, player);
                counts(helper, player, item, stored, own, "dragging, " + what);

                helper.assertValueEqual(pickUp(player, new ItemStack(item)), 0, "picked up");
                counts(helper, player, item, stored, own + 1, "pickup, " + what);
            }
        }
        ServerPlayer player = player(helper);
        BagMenu menu = open(helper, player);
        menu.clicked(0, 40, ClickType.SWAP, player);
        helper.assertTrue(saved(player).of(MaterialsBag.DEFAULT).isEmpty(), "nor the bag into itself with the off hand key");
        helper.succeed();
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void materialsGoInAndOutByEveryClickWithoutChangingTheirNumber(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        BagMenu menu = open(helper, player);
        player.getInventory().setItem(0, new ItemStack(Items.WHEAT, 64));
        Consumer<String> total = when -> helper.assertValueEqual(inBag(player, Items.WHEAT) + carried(player, Items.WHEAT), 64, "wheat after " + when);
        menu.clicked(slotOf(menu, 0), 1, ClickType.PICKUP, player);
        menu.clicked(3, 0, ClickType.PICKUP, player);
        counts(helper, player, Items.WHEAT, 32, 32, "half by hand");
        menu.clicked(slotOf(menu, 0), 0, ClickType.QUICK_MOVE, player);
        counts(helper, player, Items.WHEAT, 64, 0, "the rest by shift-click");
        helper.assertValueEqual(saved(player).of(MaterialsBag.DEFAULT).size(), 1, "in one stack");
        menu.clicked(3, 2, ClickType.SWAP, player);
        counts(helper, player, Items.WHEAT, 0, 64, "out by number key");
        menu.clicked(4, 2, ClickType.SWAP, player);
        counts(helper, player, Items.WHEAT, 64, 0, "in by number key");
        menu.clicked(4, 0, ClickType.PICKUP, player);
        menu.clicked(-999, AbstractContainerMenu.getQuickcraftMask(0, 0), ClickType.QUICK_CRAFT, player);
        for (int slot = 5; slot < 9; slot++) {
            menu.clicked(slot, AbstractContainerMenu.getQuickcraftMask(1, 0), ClickType.QUICK_CRAFT, player);
        }
        menu.clicked(-999, AbstractContainerMenu.getQuickcraftMask(2, 0), ClickType.QUICK_CRAFT, player);
        total.accept("dragging");
        helper.assertValueEqual(saved(player).of(MaterialsBag.DEFAULT).size(), 4, "dragged over four slots");
        menu.clicked(5, 0, ClickType.PICKUP, player);
        menu.clicked(5, 0, ClickType.PICKUP_ALL, player);
        counts(helper, player, Items.WHEAT, 0, 64, "a double click gathers them");
        player.closeContainer();
        total.accept("closing with them on the cursor");
        helper.succeed();
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void aPickedUpMaterialJoinsItsEquals(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        helper.assertValueEqual(pickUp(player, new ItemStack(Items.COD, 3)), 0, "taken");
        counts(helper, player, Items.COD, 0, 3, "the bag holds none yet");
        store(player, 0, new ItemStack(Items.COD, 60));
        int stat = player.getStats().getValue(Stats.ITEM_PICKED_UP.get(Items.COD));
        helper.assertValueEqual(pickUp(player, new ItemStack(Items.COD, 10)), 0, "taken");
        counts(helper, player, Items.COD, 70, 3, "it goes on top and then to a free slot");
        helper.assertValueEqual(player.getStats().getValue(Stats.ITEM_PICKED_UP.get(Items.COD)) - stat, 10, "in the statistics");
        pickUp(player, new ItemStack(Items.SALMON, 2));
        counts(helper, player, Items.SALMON, 0, 2, "another material");

        ItemEntity waiting = dropped(player, new ItemStack(Items.COD));
        waiting.setPickUpDelay(10);
        waiting.playerTouch(player);
        ItemEntity foreign = dropped(player, new ItemStack(Items.COD));
        foreign.setTarget(UUID.randomUUID());
        foreign.playerTouch(player);
        Consumer<ItemEntityPickupEvent.Pre> refuse = event -> {
            if (event.getPlayer() == player) {
                event.setCanPickup(TriState.FALSE);
            }
        };
        NeoForge.EVENT_BUS.addListener(ItemEntityPickupEvent.Pre.class, refuse);
        try {
            helper.assertValueEqual(pickUp(player, new ItemStack(Items.COD)), 1, "another mod refuses");
        } finally {
            NeoForge.EVENT_BUS.unregister(refuse);
        }
        helper.assertFalse(waiting.isRemoved() || foreign.isRemoved(), "what cannot be picked up stays");
        counts(helper, player, Items.COD, 70, 3, "and changes nothing");

        player.setItemInHand(InteractionHand.OFF_HAND, ItemStack.EMPTY);
        pickUp(player, new ItemStack(Items.COD, 5));
        counts(helper, player, Items.COD, 70, 8, "without a bag");
        helper.succeed();
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void aFullBagAndAFullInventoryLoseNothing(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        for (int slot = 0; slot < SLOTS; slot++) {
            store(player, slot, new ItemStack(Items.OAK_LOG, slot == 4 ? 60 : 64));
        }
        int full = 64 * SLOTS;
        helper.assertValueEqual(pickUp(player, new ItemStack(Items.OAK_LOG, 10)), 0, "taken");
        counts(helper, player, Items.OAK_LOG, full, 6, "what does not fit goes to the inventory");
        for (int slot = 0; slot < 36; slot++) {
            player.getInventory().setItem(slot, new ItemStack(Items.DIRT, 64));
        }
        helper.assertValueEqual(pickUp(player, new ItemStack(Items.OAK_LOG, 10)), 10, "no room anywhere: it stays on the ground");
        BagMenu menu = open(helper, player);
        menu.clicked(0, 0, ClickType.QUICK_MOVE, player);
        counts(helper, player, Items.OAK_LOG, full, 0, "nor does it leave for a full inventory");
        menu.clicked(0, 1, ClickType.PICKUP, player);
        counts(helper, player, Items.OAK_LOG, full - 32, 32, "half on the cursor");
        helper.assertValueEqual(pickUp(player, new ItemStack(Items.OAK_LOG, 40)), 8, "with the window open, the rest stays on the ground");
        counts(helper, player, Items.OAK_LOG, full, 32, "and the window has the 32 that fit");
        helper.assertValueEqual(menu.getSlot(0).getItem().getCount(), 64, "at once");
        helper.succeed();
    }

    /** A stack bigger than its item allows today, as after an update that lowers its limit. */
    @GameTest(template = TestSupport.EMPTY)
    public static void aStackThatIsTooBigNowLosesNothing(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        store(player, 0, new ItemStack(Items.OAK_LOG, 99));
        pickUp(player, new ItemStack(Items.OAK_LOG, 1));
        BagMenu menu = open(helper, player);
        counts(helper, player, Items.OAK_LOG, 100, 0, "after a pickup");
        menu.clicked(0, 1, ClickType.PICKUP, player);
        helper.assertValueEqual(inBag(player, Items.OAK_LOG) + carried(player, Items.OAK_LOG), 100, "logs after taking half");
        menu.clicked(1, 0, ClickType.PICKUP, player);
        menu.clicked(0, 0, ClickType.QUICK_MOVE, player);
        helper.assertValueEqual(inBag(player, Items.OAK_LOG) + carried(player, Items.OAK_LOG), 100, "logs after moving the rest");
        helper.succeed();
    }

    /** Whatever changes the saved bag behind an open window makes that window useless: it neither gives nor saves its old items. */
    @GameTest(template = TestSupport.EMPTY)
    public static void anOldWindowCannotDuplicate(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        store(player, 0, new ItemStack(Items.IRON_INGOT, 10));
        BagMenu old = open(helper, player);
        BagMenu current = open(helper, player);
        helper.assertTrue(old != current && player.containerMenu == current, "a second bag replaces the window");
        current.clicked(0, 0, ClickType.QUICK_MOVE, player);
        counts(helper, player, Items.IRON_INGOT, 0, 10, "taken out of the second");
        helper.assertFalse(old.stillValid(player), "the first is over");
        old.getContainer().setItem(1, new ItemStack(Items.IRON_INGOT, 10));
        counts(helper, player, Items.IRON_INGOT, 0, 10, "and saves nothing");
        helper.assertTrue(current.stillValid(player), "the second goes on");
        IntStream.range(0, 36).filter(i -> player.getInventory().getItem(i).is(Items.IRON_INGOT)).forEach(i -> current.clicked(slotOf(current, i), 0, ClickType.QUICK_MOVE, player));
        counts(helper, player, Items.IRON_INGOT, 10, 0, "put back");
        player.removeData(ModAttachments.MATERIALS_BAG.get());
        helper.assertFalse(current.stillValid(player), "until a reset empties the bag");
        helper.assertFalse(current.stillValid(player(helper)), "and it is never another player's");
        helper.succeed();
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void aSmallerBagOrAMaterialNoLongerTakenCanBeEmptied(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        withRows(helper, 3, () -> {
            BagMenu menu = open(helper, player);
            helper.assertValueEqual(menu.getRowCount(), 3, "the size follows the data");
            player.getInventory().setItem(0, new ItemStack(Items.COAL, 20));
            menu.clicked(20, 0, ClickType.SWAP, player);
            counts(helper, player, Items.COAL, 20, 0, "in the third row");
        });
        BagMenu wide = open(helper, player);
        withRows(helper, 1, () -> {
            wide.clicked(0, 0, ClickType.PICKUP, player);
            helper.assertTrue(wide.stillValid(player) && inBag(player, Items.COAL) == 20, "a reload with the window open loses nothing");
        });
        store(player, 0, new ItemStack(FORBIDDEN, 5));
        withRows(helper, 1, () -> {
            BagMenu menu = open(helper, player);
            helper.assertValueEqual(menu.getRowCount(), 3, "the rows still in use are shown");
            player.getInventory().setItem(0, new ItemStack(Items.COAL, 4));
            menu.clicked(19, 0, ClickType.SWAP, player);
            counts(helper, player, Items.COAL, 20, 4, "but take nothing more");
            menu.clicked(slotOf(menu, 0), 0, ClickType.QUICK_MOVE, player);
            helper.assertTrue(menu.getSlot(1).getItem().getCount() == 4 && menu.getSlot(20).getItem().getCount() == 20, "not even on an equal stack");
            menu.clicked(20, 0, ClickType.QUICK_MOVE, player);
            menu.clicked(0, 0, ClickType.QUICK_MOVE, player);
            counts(helper, player, Items.COAL, 4, 20, "taken out of the row that went");
            counts(helper, player, FORBIDDEN, 0, 5, "and what the bag no longer takes comes out");
            helper.assertValueEqual(open(helper, player).getRowCount(), 1, "then only the new size is left");
        });
        helper.succeed();
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void whatThisBuildCannotReadIsKept(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        CompoundTag gone = new CompoundTag();
        gone.putString("id", "othermod:gone");
        gone.putInt("count", 5);
        List<MaterialsBag.Entry> odd = List.of(new MaterialsBag.Entry(2, gone), new MaterialsBag.Entry(-1, gone), new MaterialsBag.Entry(400, gone));
        player.setData(ModAttachments.MATERIALS_BAG.get(), MaterialsBag.EMPTY.with(MaterialsBag.DEFAULT, odd));
        store(player, 3, new ItemStack(Items.COD, 1));
        store(player, 3, new ItemStack(Items.SALMON, 1));
        BagMenu menu = open(helper, player);
        player.getInventory().setItem(0, new ItemStack(Items.WHEAT, 9));
        menu.clicked(2, 0, ClickType.SWAP, player);
        menu.clicked(3, 1, ClickType.SWAP, player);
        helper.assertTrue(saved(player).of(MaterialsBag.DEFAULT).containsAll(odd), "unknown items are saved again as they were");
        counts(helper, player, Items.WHEAT, 9, 0, "their slot can be used");
        counts(helper, player, Items.COD, 0, 1, "the first of two in one slot comes out");
        helper.assertTrue(open(helper, player).getSlot(3).getItem().is(Items.SALMON), "and then the second is there");

        ServerPlayer half = player(helper);
        CompoundTag strange = (CompoundTag) new ItemStack(Items.IRON_INGOT, 5).save(half.registryAccess());
        CompoundTag components = new CompoundTag();
        components.putInt("othermod:gone", 1);
        strange.put("components", components);
        CompoundTag many = (CompoundTag) new ItemStack(Items.IRON_INGOT, 5).save(half.registryAccess());
        many.putInt("count", 500);
        List<MaterialsBag.Entry> partly = List.of(new MaterialsBag.Entry(0, strange), new MaterialsBag.Entry(1, many));
        half.setData(ModAttachments.MATERIALS_BAG.get(), MaterialsBag.EMPTY.with(MaterialsBag.DEFAULT, partly));
        store(half, 2, new ItemStack(Items.COD));
        pickUp(half, new ItemStack(Items.COD));
        open(helper, half).clicked(2, 0, ClickType.QUICK_MOVE, half);
        counts(helper, half, Items.COD, 0, 2, "picked up and taken out");
        helper.assertValueEqual(saved(half).of(MaterialsBag.DEFAULT), partly, "an item only partly known is saved again whole");

        ServerPlayer broken = player(helper);
        CompoundTag file = broken.saveWithoutId(new CompoundTag());
        CompoundTag attachments = new CompoundTag();
        attachments.put("mitofus:materials_bag", StringTag.valueOf("damaged"));
        file.put(AttachmentHolder.ATTACHMENTS_NBT_KEY, attachments);
        broken.load(file);
        broken.getOffhandItem().use(broken.level(), broken, InteractionHand.OFF_HAND);
        helper.assertTrue(broken.containerMenu == broken.inventoryMenu, "a damaged bag does not open");
        pickUp(broken, new ItemStack(Items.COD));
        counts(helper, broken, Items.COD, 0, 1, "nor takes anything in");
        CompoundTag kept = broken.saveWithoutId(new CompoundTag()).getCompound(AttachmentHolder.ATTACHMENTS_NBT_KEY);
        helper.assertValueEqual(kept.getCompound("mitofus:unreadable_attachments").getCompound("materials_bag").getString("raw"), "damaged", "the original");
        helper.succeed();
    }

    /** Keeps what is sent to {@code player} about their bags from now on. */
    private static List<SyncAttachmentsPayload> listen(ServerPlayer player) {
        List<SyncAttachmentsPayload> sent = new ArrayList<>();
        new ServerGamePacketListenerImpl(player.server, new Connection(PacketFlow.CLIENTBOUND), player,
                CommonListenerCookie.createInitial(player.getGameProfile(), false)) {
            @Override
            public void send(Packet<?> packet) {
                if (packet instanceof ClientboundCustomPayloadPacket custom && custom.payload() instanceof SyncAttachmentsPayload sync
                        && sync.types().contains(ModAttachments.MATERIALS_BAG.get())) {
                    sent.add(sync);
                }
            }
        };
        return sent;
    }

    /** What the tooltip of a bag says to an owner who has received {@code sent}: the text keys and their numbers. */
    private static List<String> tooltip(GameTestHelper helper, List<SyncAttachmentsPayload> sent, DyeColor color) {
        ServerPlayer client = TestSupport.realPlayer(helper.getLevel(), GameType.SURVIVAL);
        sent.forEach(sync -> AttachmentSync.receiveSyncedDataAttachments(client, client.registryAccess(), sync.types(), sync.syncPayload()));
        MaterialsBag received = client.getExistingDataOrNull(ModAttachments.MATERIALS_BAG.get());
        BagContents contents = received == null ? null : BagContents.read(client.registryAccess(), received.of(color));
        return BagOccupancy.lines(contents, MaterialsBagBalance.current().rows() * 9).stream().map(line -> {
            TranslatableContents text = (TranslatableContents) line.getContents();
            return text.getKey().substring("tooltip.mitofus.materials_bag.".length()) + Arrays.toString(text.getArgs());
        }).toList();
    }

    /** As the game does on a login: the saved attachments are read, sent, and then the login event comes. */
    private static List<SyncAttachmentsPayload> logIn(ServerPlayer player, CompoundTag attachments) {
        CompoundTag file = player.saveWithoutId(new CompoundTag());
        file.put(AttachmentHolder.ATTACHMENTS_NBT_KEY, attachments);
        player.load(file);
        List<SyncAttachmentsPayload> sent = listen(player);
        AttachmentSync.syncInitialPlayerAttachments(player);
        NeoForge.EVENT_BUS.post(new PlayerEvent.PlayerLoggedInEvent(player));
        return sent;
    }

    private static CompoundTag bagSave(Tag bag) {
        CompoundTag attachments = new CompoundTag();
        attachments.put("mitofus:materials_bag", bag);
        return attachments;
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void theTooltipCountsOnlyWhatTheServerConfirmed(GameTestHelper helper) {
        List<String> empty = List.of("slots[0, 18, 18]");
        List<String> unknown = List.of("slots_unknown[18]");
        helper.assertValueEqual(tooltip(helper, List.of(), DyeColor.BLUE), unknown, "before anything arrives");
        helper.assertValueEqual(tooltip(helper, logIn(player(helper), new CompoundTag()), DyeColor.BLUE), empty, "a bag never used");
        helper.assertValueEqual(tooltip(helper, logIn(player(helper), bagSave(new CompoundTag())), DyeColor.BLUE), empty, "a bag saved empty");

        ServerPlayer damaged = player(helper);
        helper.assertValueEqual(tooltip(helper, logIn(damaged, bagSave(StringTag.valueOf("damaged"))), DyeColor.BLUE), unknown, "a damaged save");
        helper.assertTrue(damaged.getExistingDataOrNull(ModAttachments.MATERIALS_BAG.get()) == null, "and no empty record takes its place");
        CompoundTag newer = new CompoundTag();
        newer.putInt("future_field", 7);
        ServerPlayer partly = player(helper);
        helper.assertValueEqual(tooltip(helper, logIn(partly, bagSave(newer)), DyeColor.BLUE), unknown, "a save read only in part");
        ServerPlayer respawned = player(helper);
        respawned.restoreFrom(partly, false);
        List<SyncAttachmentsPayload> after = listen(respawned);
        AttachmentSync.syncInitialPlayerAttachments(respawned);
        helper.assertValueEqual(tooltip(helper, after, DyeColor.BLUE), unknown, "and after a death");

        ServerPlayer source = player(helper);
        store(source, 4, new ItemStack(Items.COD, 3));
        CompoundTag good = source.saveWithoutId(new CompoundTag()).getCompound(AttachmentHolder.ATTACHMENTS_NBT_KEY).getCompound("mitofus:materials_bag");
        helper.assertValueEqual(tooltip(helper, logIn(player(helper), bagSave(good)), DyeColor.BLUE), List.of("slots[1, 18, 17]"), "a used bag");
        CompoundTag raw = new CompoundTag();
        raw.put("raw", good);
        CompoundTag kept = new CompoundTag();
        kept.put("materials_bag", raw);
        CompoundTag recovered = new CompoundTag();
        recovered.put("mitofus:unreadable_attachments", kept);
        helper.assertValueEqual(tooltip(helper, logIn(player(helper), recovered), DyeColor.BLUE), List.of("slots[1, 18, 17]"), "a save that can be read again");
        helper.succeed();
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void theTooltipFollowsTheBag(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        List<SyncAttachmentsPayload> sent = logIn(player, new CompoundTag());
        store(player, 0, new ItemStack(Items.COAL, 64));
        store(player, 17, new ItemStack(FORBIDDEN, 1));
        helper.assertValueEqual(tooltip(helper, sent, DyeColor.BLUE), List.of("slots[2, 18, 16]"), "a full stack and one the bag no longer takes");
        helper.assertValueEqual(tooltip(helper, sent, DyeColor.RED), List.of("slots[0, 18, 18]"), "another color");
        withRows(helper, 1, () -> helper.assertValueEqual(tooltip(helper, sent, DyeColor.BLUE),
                List.of("slots[1, 9, 8]", "take_out_only_one[]"), "the same contents in a smaller bag"));
        store(player, 17, new ItemStack(Items.COD));
        helper.assertValueEqual(tooltip(helper, sent, DyeColor.BLUE), List.of("slots_unknown[18]"), "two stacks in one slot");

        var source = player.createCommandSourceStack().withPermission(4);
        helper.getLevel().getServer().getCommands().performPrefixedCommand(source, "mitofus reset all");
        helper.assertValueEqual(tooltip(helper, sent, DyeColor.BLUE), List.of("slots[0, 18, 18]"), "after a reset");
        helper.succeed();
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void theTagHoldsMaterialsAndNoEquipment(GameTestHelper helper) {
        List<Item> expected = new java.util.ArrayList<>(List.of(Items.OAK_LOG, Items.OAK_PLANKS, Items.WHEAT, Items.POTATO, Items.BAKED_POTATO,
                Items.CARROT, Items.WHEAT_SEEDS, Items.COD, Items.WHITE_WOOL, Items.STRING, Items.RAW_IRON, Items.IRON_INGOT, Items.COAL,
                ModItems.SPOTTED_TROUT.get(), ModItems.MITHRIL_INGOT.get()));
        for (var ranked : List.of(ModItems.RANKED_PLANKS, ModItems.RANKED_POTATOES, ModItems.RANKED_BAKED_POTATOES)) {
            ranked.values().forEach(item -> expected.add(item.get()));
        }
        for (Item item : expected) {
            helper.assertTrue(new ItemStack(item).is(MATERIALS), item + " is a material");
        }
        BuiltInRegistries.ITEM.getTagOrEmpty(MATERIALS).forEach(item ->
                helper.assertTrue(new ItemStack(item).isStackable() && !new ItemStack(item).isDamageableItem(), item + " stacks, so it is no equipment"));
        helper.succeed();
    }

    private static int inBag(ServerPlayer player, DyeColor color, Item item) {
        return saved(player).of(color).stream().map(entry -> ItemStack.parseOptional(player.registryAccess(), entry.item()))
                .filter(stack -> stack.is(item)).mapToInt(ItemStack::getCount).sum();
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void eachColorIsABagOfItsOwn(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        store(player, 0, new ItemStack(Items.OAK_LOG, 20));
        player.setItemInHand(InteractionHand.OFF_HAND, MaterialsBagItem.of(DyeColor.RED));
        BagMenu red = open(helper, player);
        helper.assertTrue(red.getContainer().isEmpty(), "the red bag starts empty");
        player.getInventory().setItem(0, new ItemStack(Items.COAL, 9));
        red.clicked(slotOf(red, 0), 0, ClickType.QUICK_MOVE, player);
        helper.assertValueEqual(inBag(player, DyeColor.RED, Items.COAL), 9, "coal in the red bag");
        counts(helper, player, Items.OAK_LOG, 20, 0, "in the first bag, untouched");
        counts(helper, player, Items.COAL, 0, 0, "in the first bag");
        player.closeContainer();
        player.setItemInHand(InteractionHand.OFF_HAND, MaterialsBagItem.of(DyeColor.RED));
        helper.assertTrue(open(helper, player).getSlot(0).getItem().is(Items.COAL), "another red bag shows the same");
        player.setItemInHand(InteractionHand.OFF_HAND, MaterialsBagItem.of(MaterialsBag.DEFAULT));
        helper.assertTrue(open(helper, player).getSlot(0).getItem().is(Items.OAK_LOG), "blue is the bag as it is made");

        MaterialsBag before = saved(player);
        ServerPlayer again = TestSupport.realPlayer(helper.getLevel(), GameType.SURVIVAL);
        again.load(player.saveWithoutId(new CompoundTag()));
        helper.assertTrue(saved(again).equals(before), "every color is saved");
        ServerPlayer respawned = TestSupport.realPlayer(helper.getLevel(), GameType.SURVIVAL);
        respawned.restoreFrom(player, false);
        helper.assertTrue(saved(respawned).equals(before), "and kept on death");
        helper.succeed();
    }

    /** What is picked up goes to the carried bags that hold it, whichever window is open, and never to a color that is not carried. */
    @GameTest(template = TestSupport.EMPTY)
    public static void aPickupGoesToTheCarriedColorsThatHoldIt(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        store(player, 0, new ItemStack(Items.OAK_LOG, 60));
        for (int slot = 1; slot < SLOTS; slot++) {
            store(player, slot, new ItemStack(Items.DIRT, 64));
        }
        MaterialsBag red = saved(player).with(DyeColor.RED, List.of(new MaterialsBag.Entry(0, (CompoundTag) new ItemStack(Items.OAK_LOG).save(player.registryAccess())),
                new MaterialsBag.Entry(1, (CompoundTag) new ItemStack(Items.COAL).save(player.registryAccess()))));
        player.setData(ModAttachments.MATERIALS_BAG.get(), red);
        pickUp(player, new ItemStack(Items.COAL, 3));
        helper.assertTrue(inBag(player, DyeColor.RED, Items.COAL) == 1 && carried(player, Items.COAL) == 3, "no red bag is carried");

        player.getInventory().setItem(5, MaterialsBagItem.of(DyeColor.RED));
        BagMenu open = open(helper, player);
        pickUp(player, new ItemStack(Items.COAL, 3));
        helper.assertValueEqual(inBag(player, DyeColor.RED, Items.COAL), 4, "coal in the red bag");
        helper.assertTrue(open.stillValid(player), "the open window of the blue one goes on");
        player.getInventory().setItem(20, new ItemStack(Items.OAK_LOG, 3));
        open.clicked(slotOf(open, 20), 0, ClickType.QUICK_MOVE, player);
        counts(helper, player, Items.OAK_LOG, 63, 0, "and it saves its own");
        helper.assertValueEqual(inBag(player, DyeColor.RED, Items.COAL), 4, "without touching the red one");
        player.closeContainer();
        helper.assertValueEqual(pickUp(player, new ItemStack(Items.OAK_LOG, 10)), 0, "taken");
        helper.assertValueEqual(inBag(player, Items.OAK_LOG) + inBag(player, DyeColor.RED, Items.OAK_LOG), 63 + 1 + 10, "logs in both bags");
        helper.assertValueEqual(carried(player, Items.OAK_LOG), 0, "none in the inventory");
        helper.succeed();
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void theWoolGivesTheColorAndEveryColorPaysTheSame(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        int made = 0;
        for (DyeColor color : DyeColor.values()) {
            ItemStack bag = make(player, wool(color), wool(color));
            helper.assertTrue(ItemStack.matches(bag, MaterialsBagItem.of(color)), color + " wool makes a " + color + " bag, not " + bag.getComponentsPatch());
            helper.assertValueEqual(ProfessionService.get(player).xp(TAILOR), 55 * ++made, "tailor XP with the " + color + " one");
        }
        helper.assertTrue(make(player, wool(DyeColor.RED), wool(DyeColor.WHITE)).isEmpty(), "mixed wool makes nothing");
        helper.succeed();
    }

    /** A bag keeps the color it was made with, and one without a color of its own is the blue one. */
    @GameTest(template = TestSupport.EMPTY)
    public static void noDyeChangesABag(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        for (DyeColor color : DyeColor.values()) {
            CraftingMenu table = table(player);
            table.getSlot(1).set(MaterialsBagItem.of(DyeColor.RED));
            table.getSlot(2).set(new ItemStack(DyeItem.byColor(color)));
            helper.assertTrue(table.getSlot(0).getItem().isEmpty(), color + " dye makes nothing with a bag");
        }
        ItemStack plain = new ItemStack(ModItems.MATERIALS_BAG.get());
        helper.assertTrue(MaterialsBagItem.color(plain) == DyeColor.BLUE && ItemStack.matches(plain, MaterialsBagItem.of(DyeColor.BLUE)), "blue without a color");
        helper.succeed();
    }

    private static Item wool(DyeColor color) {
        return BuiltInRegistries.ITEM.get(ResourceLocation.withDefaultNamespace(color.getName() + "_wool"));
    }

    private static CraftingMenu table(ServerPlayer player) {
        return new CraftingMenu(1, player.getInventory(), ContainerLevelAccess.create(player.level(), player.blockPosition()));
    }

    /** Takes what a crafting table makes of the bag's pattern with those two wools in turn. */
    private static ItemStack make(ServerPlayer player, Item one, Item other) {
        CraftingMenu table = table(player);
        String pattern = "SWSW WWWW";
        for (int i = 0; i < pattern.length(); i++) {
            if (pattern.charAt(i) != ' ') {
                table.getSlot(1 + i).set(new ItemStack(pattern.charAt(i) == 'S' ? Items.STRING : i % 2 == 0 ? one : other));
            }
        }
        table.clicked(0, 0, ClickType.PICKUP, player);
        ItemStack made = table.getCarried();
        table.setCarried(ItemStack.EMPTY);
        return made;
    }
}
