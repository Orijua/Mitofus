package com.orijua.mitofus.feature.cooking;

import com.orijua.mitofus.Mitofus;
import com.orijua.mitofus.core.config.CookingBalance;
import com.orijua.mitofus.core.config.JobXpBalance;
import com.orijua.mitofus.core.config.MaterialRank;
import com.orijua.mitofus.core.registry.ModBlockEntities;
import com.orijua.mitofus.core.registry.ModBlocks;
import com.orijua.mitofus.core.registry.ModItems;
import com.orijua.mitofus.core.registry.ModMenus;
import com.orijua.mitofus.feature.progression.ProfessionService;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Cooking at the pot. <b>Automatic:</b> the pot takes the ingredients and goes on alone ({@link CookingPotBlockEntity}), with the window open
 * or not; the stew is given, and the XP paid, once its cook has the window open. <b>By hand:</b> the cook keeps the heat and takes the pot
 * off in time; the server owns the clock, the heat and the score ({@link Cooking}) and only takes button presses. The ingredients stay in
 * the cook's own inventory until the dish is done: then, in one step, the server checks them again, takes them, gives the stew and pays the
 * XP. Until that step nothing was taken, so closing the window, walking away, dying, leaving the game or losing the pot simply ends it.
 */
public class CookingMenu extends AbstractContainerMenu {
    public static final ResourceLocation COOK = Mitofus.id("cook");

    public static final int AUTOMATIC_BUTTON = 0;
    public static final int BY_HAND_BUTTON = 1;
    public static final int MORE_FIRE_BUTTON = 2;
    public static final int LESS_FIRE_BUTTON = 3;
    public static final int TAKE_OFF_BUTTON = 4;
    /** Uses the kind of potato on the cursor, and puts it back in the inventory, where it stays until the stew is made. */
    public static final int POTATO_IN_HAND_BUTTON = 5;
    /** This one and up: uses that kind of potato, 0 for an ordinary one and 1 up for each rank. */
    public static final int POTATO_BUTTONS = 10;
    public static final int POTATO_KINDS = MaterialRank.values().length + 1;

    /** Where the player's slots are in the window. */
    public static final int INVENTORY_X = 20;
    public static final int INVENTORY_Y = 148;
    private static final int MAIN_SLOTS = 27;
    private static final int SLOTS = 36;

    /**
     * What the screen is told. A potato or a stew is 0 for an ordinary one and 1 up for each rank. Of the last dish of this window: the stew
     * and the precision as a percentage plus 1, 0 for none, and the XP it paid; after them, how many this window has given.
     */
    private static final int DATA_MODE = 0;
    private static final int DATA_TICKS = 1;
    private static final int DATA_HEAT = 2;
    private static final int DATA_FIRE = 3;
    private static final int DATA_POTATO = 4;
    private static final int DATA_LAST_STEW = 5;
    private static final int DATA_LAST_PRECISION = 6;
    private static final int DATA_LAST_XP = 7;
    private static final int DATA_GIVEN = 8;
    private static final int IDLE = 0;
    private static final int AUTOMATIC = 1;
    private static final int BY_HAND = 2;
    private static final int WAITING = 3;

    private final ContainerLevelAccess access;
    private final Player player;
    private final ContainerData data = new SimpleContainerData(9);
    /** Server only: what is being cooked by hand, or null, and the game time up to which it has been run. */
    private @Nullable Cooking cooking;
    private long ranUntil;

    /** Client-side constructor, called by the MenuType when the server opens the menu. */
    public CookingMenu(int containerId, Inventory inventory) {
        this(containerId, inventory, ContainerLevelAccess.NULL);
    }

    public CookingMenu(int containerId, Inventory inventory, ContainerLevelAccess access) {
        super(ModMenus.COOKING_POT.get(), containerId);
        this.access = access;
        this.player = inventory.player;
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                addSlot(new Slot(inventory, col + row * 9 + 9, INVENTORY_X + col * 18, INVENTORY_Y + row * 18));
            }
        }
        for (int col = 0; col < 9; col++) {
            addSlot(new Slot(inventory, col, INVENTORY_X + col * 18, INVENTORY_Y + 58));
        }
        addDataSlots(data);
        // The first kind the player carries, from the ordinary one up, so a good potato is used only when it is chosen or there is no other.
        for (int kind = POTATO_KINDS - 1; kind >= 0; kind--) {
            if (carried(potato(kind)) > 0) {
                data.set(DATA_POTATO, kind);
            }
        }
    }

    // ---- What both sides read ----

    /** Whether the pot has a dish of this player, so another cannot be started. */
    public boolean cooking() {
        return data.get(DATA_MODE) != IDLE;
    }

    public boolean cookingByHand() {
        return data.get(DATA_MODE) == BY_HAND;
    }

    /** The stew is done and there is no room for it: it stays in the pot. */
    public boolean stewWaiting() {
        return data.get(DATA_MODE) == WAITING;
    }

    public int ticks() {
        return data.get(DATA_TICKS);
    }

    /** 0-100. */
    public int heat() {
        return data.get(DATA_HEAT);
    }

    public int fire() {
        return data.get(DATA_FIRE);
    }

    /** How many stews this window has given; the last one is what follows. */
    public int given() {
        return data.get(DATA_GIVEN);
    }

    /** Its rank, null for an ordinary one. */
    public @Nullable MaterialRank lastRank() {
        return rank(data.get(DATA_LAST_STEW));
    }

    public int lastXp() {
        return data.get(DATA_LAST_XP);
    }

    /** How well it was cooked, in percent, or empty if the pot did it alone. */
    public Optional<Integer> lastPrecision() {
        int last = data.get(DATA_LAST_PRECISION);
        return last == 0 ? Optional.empty() : Optional.of(last - 1);
    }

    /** The rank of the chosen potato, null for an ordinary one. */
    public @Nullable MaterialRank potatoRank() {
        return rank(data.get(DATA_POTATO));
    }

    public static @Nullable MaterialRank rank(int kind) {
        return kind == 0 ? null : MaterialRank.values()[kind - 1];
    }

    public static ItemStack stew(Optional<MaterialRank> rank) {
        return new ItemStack(rank.map(ModItems.RANKED_FISH_AND_VEGETABLE_STEWS::get).orElse(ModItems.FISH_AND_VEGETABLE_STEW).get());
    }

    /** Which kind of potato that is, or -1. */
    public static int potatoKind(ItemStack stack) {
        for (int kind = 0; kind < POTATO_KINDS; kind++) {
            if (stack.is(potato(kind))) {
                return kind;
            }
        }
        return -1;
    }

    public int potatoKind() {
        return data.get(DATA_POTATO);
    }

    public Item potato() {
        return potato(potatoKind());
    }

    public static Item potato(int kind) {
        return kind == 0 ? Items.POTATO : ModItems.RANKED_POTATOES.get(MaterialRank.values()[kind - 1]).get();
    }

    /** How many of {@code item} the player has in the slots of this window. */
    public int carried(Item item) {
        return player.getInventory().items.stream().filter(stack -> stack.is(item)).mapToInt(ItemStack::getCount).sum();
    }

    /** What one stew takes, the chosen potato too; empty if the data names an item that does not exist. */
    public Map<Item, Integer> ingredients() {
        Map<Item, Integer> needed = new HashMap<>();
        for (Map.Entry<ResourceLocation, Integer> entry : CookingBalance.current().fishAndVegetableStew().ingredients().entrySet()) {
            Optional<Item> item = BuiltInRegistries.ITEM.getOptional(entry.getKey());
            if (item.isEmpty() || item.get() == Items.AIR) {
                return Map.of();
            }
            needed.put(item.get(), entry.getValue());
        }
        needed.merge(potato(), 1, Integer::sum);
        return needed;
    }

    public boolean hasIngredients() {
        return !taking().isEmpty();
    }

    /** How many to take from each inventory slot for one stew; empty if something is missing. */
    private Map<Integer, Integer> taking() {
        Map<Integer, Integer> taking = new HashMap<>();
        List<ItemStack> items = player.getInventory().items;
        for (Map.Entry<Item, Integer> ingredient : ingredients().entrySet()) {
            int left = ingredient.getValue();
            for (int slot = 0; slot < items.size() && left > 0; slot++) {
                if (items.get(slot).is(ingredient.getKey())) {
                    int taken = Math.min(left, items.get(slot).getCount());
                    taking.put(slot, taken);
                    left -= taken;
                }
            }
            if (left > 0) {
                return Map.of();
            }
        }
        return taking;
    }

    /** Whether the stew has a slot: an empty one, or one that its own ingredients leave empty. */
    private boolean hasRoom(Map<Integer, Integer> taking) {
        List<ItemStack> items = player.getInventory().items;
        return items.stream().anyMatch(ItemStack::isEmpty)
                || taking.entrySet().stream().anyMatch(taken -> items.get(taken.getKey()).getCount() == taken.getValue());
    }

    // ---- The buttons ----

    /** The screen's buttons arrive through vanilla's container-button packet; runs on the server. */
    @Override
    public boolean clickMenuButton(Player player, int id) {
        if (!(player instanceof ServerPlayer cook)) {
            return false;
        }
        run(cook); // up to now, so a press counts in its own tick
        return switch (id) {
            case AUTOMATIC_BUTTON -> startAutomatic(cook);
            case BY_HAND_BUTTON -> startByHand(cook);
            case MORE_FIRE_BUTTON -> turnFire(1);
            case LESS_FIRE_BUTTON -> turnFire(-1);
            case TAKE_OFF_BUTTON -> takeOff(cook);
            case POTATO_IN_HAND_BUTTON -> putPotato(cook);
            default -> choosePotato(id - POTATO_BUTTONS);
        };
    }

    /** What a new dish would take, or empty, telling the cook why if it is for want of something. */
    private Map<Integer, Integer> takingToStart(ServerPlayer cook) {
        if (cooking() || !canGoOn(cook)) {
            return Map.of();
        }
        Map<Integer, Integer> taking = taking();
        if (taking.isEmpty()) {
            tell(cook, "cooking_missing");
        }
        return taking;
    }

    /** The pot takes the ingredients and does the rest. */
    private boolean startAutomatic(ServerPlayer cook) {
        Map<Integer, Integer> taking = takingToStart(cook);
        Optional<CookingPotBlockEntity> pot = pot();
        if (taking.isEmpty() || pot.isEmpty()) {
            return false;
        }
        pot.get().cook(cook, take(cook, taking), potatoRank(), level(cook));
        cook.getInventory().setChanged();
        started();
        return true;
    }

    private boolean startByHand(ServerPlayer cook) {
        Map<Integer, Integer> taking = takingToStart(cook);
        if (taking.isEmpty()) {
            return false;
        }
        if (!hasRoom(taking)) {
            tell(cook, "cooking_no_room");
            return false;
        }
        cooking = new Cooking(CookingBalance.current(), Math.round(cook.connection.latency() / 50f));
        ranUntil = now();
        started();
        return true;
    }

    private void started() {
        show();
        sound(SoundEvents.FLINTANDSTEEL_USE, 0.6f, 1.0f);
    }

    private static List<ItemStack> take(ServerPlayer cook, Map<Integer, Integer> taking) {
        return taking.entrySet().stream().map(taken -> cook.getInventory().items.get(taken.getKey()).split(taken.getValue())).toList();
    }

    /** Creative and machines get an ordinary stew and no XP, like a beginner. */
    private static int level(ServerPlayer cook) {
        return ProfessionService.earnsXp(cook) ? ProfessionService.workingLevel(cook, COOK) : 0;
    }

    private Optional<CookingPotBlockEntity> pot() {
        return access.evaluate((level, pos) -> level.getBlockEntity(pos, ModBlockEntities.COOKING_POT.get())).flatMap(pot -> pot);
    }

    private boolean turnFire(int change) {
        if (cooking == null || !cooking.turnFire(change)) {
            return false;
        }
        show();
        sound(change > 0 ? SoundEvents.FIRECHARGE_USE : SoundEvents.FIRE_EXTINGUISH, 0.25f, change > 0 ? 1.4f : 1.6f);
        return true;
    }

    private boolean takeOff(ServerPlayer cook) {
        if (cooking == null || !cooking.takeOff()) {
            return false;
        }
        finish(cook);
        return true;
    }

    /** Uses that kind of potato, if the player carries it. What is on the fire was decided when it started. */
    private boolean choosePotato(int kind) {
        if (cooking() || kind < 0 || kind >= POTATO_KINDS || carried(potato(kind)) == 0) {
            return false;
        }
        data.set(DATA_POTATO, kind);
        return true;
    }

    private boolean putPotato(ServerPlayer cook) {
        ItemStack hand = getCarried();
        int kind = potatoKind(hand);
        if (cooking() || kind < 0) {
            return false;
        }
        cook.getInventory().add(hand);
        setCarried(hand);
        return choosePotato(kind);
    }

    // ---- The cooking ----

    /** Every server tick while the window is open (ServerPlayer.tick), and also whenever something changes. */
    @Override
    public void broadcastChanges() {
        if (player instanceof ServerPlayer cook) {
            run(cook);
        }
        super.broadcastChanges();
    }

    /** Gives what the pot finished alone, and runs the cooking by hand up to now by the game's clock, however many times it is called in a tick. */
    private void run(ServerPlayer cook) {
        if (cooking == null) {
            if (canGoOn(cook) && cook.getInventory().getFreeSlot() >= 0) {
                ItemStack stew = pot().map(pot -> pot.collect(cook)).orElse(ItemStack.EMPTY);
                if (!stew.isEmpty()) {
                    give(cook, stew, null);
                }
            }
            show();
            return;
        }
        // A changed file ends it too: the screen already shows the new numbers.
        if (!canGoOn(cook) || !cooking.balance().equals(CookingBalance.current())) {
            stop(cook, "cooking_stopped");
            return;
        }
        if (!hasIngredients()) {
            stop(cook, "cooking_missing");
            return;
        }
        long now = now();
        while (ranUntil < now && !cooking.done()) {
            ranUntil++;
            cooking.tick();
            signs();
        }
        pot().ifPresent(CookingPotBlockEntity::keepLit);
        if (cooking.done()) {
            finish(cook);
        } else {
            show();
        }
    }

    /** The game's clock. Tests replace it to cook without waiting. */
    protected long now() {
        return player.level().getGameTime();
    }

    /** The window of a dead player stays open for a moment, so being alive has a check of its own. */
    private boolean canGoOn(ServerPlayer cook) {
        return cook.isAlive() && !cook.isSpectator() && stillValid(cook);
    }

    private void stop(ServerPlayer cook, String why) {
        cooking = null;
        show();
        if (!cook.hasDisconnected()) {
            tell(cook, why);
        }
    }

    /** The only step by hand that takes anything. It is over before the ingredients go, because a changed slot can call back into this menu. */
    private void finish(ServerPlayer cook) {
        Cooking done = cooking;
        cooking = null;
        show();
        Map<Integer, Integer> taking = taking();
        if (!canGoOn(cook) || taking.isEmpty()) {
            tell(cook, "cooking_missing");
            return;
        }
        if (!hasRoom(taking)) {
            tell(cook, "cooking_no_room");
            return;
        }
        ItemStack stew = stew(done.balance().quality().rank(level(cook), potatoRank(), done.precision(), cook.getRandom().nextDouble()));
        take(cook, taking);
        give(cook, stew, done);
    }

    /** One stew and its XP, and what the window says of it. @param byHand how it was cooked, null if the pot did it alone */
    private void give(ServerPlayer cook, ItemStack stew, @Nullable Cooking byHand) {
        ItemStack given = stew.copy();
        if (!cook.getInventory().add(given)) {
            cook.drop(given, false);
        }
        cook.getInventory().setChanged();
        int before = ProfessionService.get(cook).xp(COOK);
        ProfessionService.worked(cook, byHand == null ? JobXpBalance.Activity.MEAL_COOKED_AUTOMATICALLY : JobXpBalance.Activity.MEAL_COOKED_BY_HAND,
                reward -> reward.counts(stew));
        data.set(DATA_LAST_STEW, kind(stew));
        data.set(DATA_LAST_PRECISION, byHand == null ? 0 : (int) Math.round(byHand.precision() * 100) + 1);
        data.set(DATA_LAST_XP, ProfessionService.get(cook).xp(COOK) - before);
        data.set(DATA_GIVEN, given() + 1);
        sound(SoundEvents.BOTTLE_FILL, 1.0f, 0.8f);
    }

    private static int kind(ItemStack stew) {
        for (MaterialRank rank : MaterialRank.values()) {
            if (stew.is(ModItems.RANKED_FISH_AND_VEGETABLE_STEWS.get(rank).get())) {
                return rank.ordinal() + 1;
            }
        }
        return 0;
    }

    /** Tells the screen how it goes. */
    private void show() {
        CookingPotBlockEntity.Dish dish = cooking != null ? null : pot().map(pot -> pot.dish(player)).orElse(null);
        data.set(DATA_MODE, cooking != null ? BY_HAND : dish == null ? IDLE : dish.done() ? WAITING : AUTOMATIC);
        data.set(DATA_TICKS, cooking != null ? cooking.ticks() : dish == null ? 0 : dish.ticks());
        data.set(DATA_HEAT, cooking == null ? 0 : (int) Math.round(cooking.heat()));
        data.set(DATA_FIRE, cooking == null ? 0 : cooking.fire());
    }

    /** A chime for the moment to take it off. The fire itself is the pot's. */
    private void signs() {
        if (cooking.ticks() == cooking.balance().byHand().readyFrom()) {
            sound(SoundEvents.NOTE_BLOCK_CHIME.value(), 0.8f, 1.2f);
        }
    }

    private void sound(SoundEvent sound, float volume, float pitch) {
        access.execute((level, pos) -> level.playSound(null, pos, sound, SoundSource.BLOCKS, volume, pitch));
    }

    private static void tell(ServerPlayer cook, String message) {
        cook.displayClientMessage(Component.translatable("message.mitofus." + message), true);
    }

    // ---- Shared container plumbing ----

    /** A potato of another kind is chosen, and stays where it is. The rest goes between the main slots and the hotbar: the pot has no slots. */
    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        Slot slot = slots.get(index);
        if (!slot.hasItem()) {
            return ItemStack.EMPTY;
        }
        ItemStack stack = slot.getItem();
        ItemStack original = stack.copy();
        int kind = potatoKind(stack);
        if (kind >= 0 && kind != potatoKind() && choosePotato(kind)) {
            return ItemStack.EMPTY;
        }
        if (!(index < MAIN_SLOTS ? moveItemStackTo(stack, MAIN_SLOTS, SLOTS, false) : moveItemStackTo(stack, 0, MAIN_SLOTS, false))) {
            return ItemStack.EMPTY;
        }
        if (stack.isEmpty()) {
            slot.setByPlayer(ItemStack.EMPTY);
        } else {
            slot.setChanged();
        }
        return original;
    }

    @Override
    public void removed(Player player) {
        if (cooking != null && player instanceof ServerPlayer cook) {
            stop(cook, "cooking_stopped");
        }
        super.removed(player);
    }

    @Override
    public boolean stillValid(Player player) {
        return stillValid(access, player, ModBlocks.COOKING_POT.get());
    }
}
