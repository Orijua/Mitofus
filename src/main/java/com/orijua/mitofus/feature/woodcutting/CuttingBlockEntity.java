package com.orijua.mitofus.feature.woodcutting;

import com.orijua.mitofus.core.config.JobXpBalance;
import com.orijua.mitofus.core.config.WoodcuttingBalance;
import com.orijua.mitofus.core.registry.ModBlockEntities;
import com.orijua.mitofus.core.registry.ModItems;
import com.orijua.mitofus.feature.equipment.EquipmentRules;
import com.orijua.mitofus.feature.progression.ProfessionLevel;
import com.orijua.mitofus.feature.progression.ProfessionService;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.network.Connection;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.Clearable;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.items.ItemHandlerHelper;
import net.neoforged.neoforge.items.wrapper.PlayerMainInvWrapper;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import javax.annotation.Nullable;

/**
 * The cutting block's state: the one log on it, whose it is and, on the server, the cut in progress ({@link Cut}).
 * <p>
 * The log is a real item kept here until the cut is finished: only then is it used up, and the four planks, the XP and the wear of the
 * axe follow in the same step. Anything that stops the cut before (a missed strike, putting the axe away, walking off, leaving, the chunk
 * unloading, a restart) leaves the log as it was. Only the player who put the log can cut it or take it back; breaking the block gives it
 * out, as with any container. It has no slots for hoppers or machines. If the world takes neither the planks nor the log it gives (a full
 * inventory, and another mod that refuses the drop), what is left waits here for its owner in the place of the log.
 */
public class CuttingBlockEntity extends BlockEntity implements Clearable {
    /** After a log is put or cut, a hand still pressing does nothing more until it has rested this long. */
    private static final int REST_TICKS = 10;

    /** How often a running cut tells the clients its time, so that a server running slow does not leave their mark ahead of it. */
    private static final int SYNC_TICKS = 5;

    private ItemStack log = ItemStack.EMPTY;
    @Nullable
    private UUID owner;
    private long touched = -REST_TICKS - 1;

    /** Server only. */
    @Nullable
    private Cut cut;
    @Nullable
    private ServerPlayer cutter;

    /** Client only: the cut as the server last told it, and its ticks, counted here between one message and the next. */
    @Nullable
    private View view;
    private int viewTicks;
    private int lastSent;

    /** What a client knows of a cut, with the rhythm it started with: the data may change before it ends. */
    public record View(int round, UUID cutter, int strikesDone, double lastScore, WoodcuttingBalance.Cutting rhythm) {
    }

    public CuttingBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.CUTTING_BLOCK.get(), pos, state);
    }

    public ItemStack log() {
        return log;
    }

    @Nullable
    public Cut cut() {
        return cut;
    }

    /**
     * The planks {@code log} gives here, or empty if the block does not take it. The list of woods is only believed when it says what the
     * crafting grid does, so a mistake in it can neither make something else nor use up a log for nothing.
     */
    public static Optional<Item> planksOf(Level level, ItemStack log) {
        if (!log.is(ItemTags.LOGS)) {
            return Optional.empty();
        }
        CraftingInput grid = CraftingInput.of(1, 1, List.of(log.copyWithCount(1)));
        return Optional.ofNullable(WoodcuttingBalance.current().woods().get(BuiltInRegistries.ITEM.getKey(log.getItem())))
                .flatMap(BuiltInRegistries.ITEM::getOptional)
                .filter(item -> item instanceof BlockItem && new ItemStack(item).is(ItemTags.PLANKS))
                .filter(planks -> level.getRecipeManager().getRecipesFor(RecipeType.CRAFTING, grid, level).stream()
                        .map(recipe -> recipe.value().assemble(grid, level.registryAccess()))
                        .anyMatch(made -> made.is(planks) && made.getCount() == WoodcuttingBalance.PLANKS_PER_LOG));
    }

    private static boolean isAxe(ItemStack stack) {
        return stack.is(ItemTags.AXES);
    }

    // ---- Using it ----

    /**
     * A click with something in {@code hand}, on either side; anything that is not a log or an axe is none of its business.
     * A log goes on from either hand, so an axe in the main hand and logs in the other are enough to work; only the main
     * hand's axe cuts.
     */
    ItemInteractionResult use(Player player, ItemStack stack, InteractionHand hand) {
        boolean axe = isAxe(stack);
        boolean offHand = hand == InteractionHand.OFF_HAND;
        if (axe ? offHand || log.isEmpty() && player.getOffhandItem().is(ItemTags.LOGS) : !stack.is(ItemTags.LOGS)) {
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION; // an axe with nothing to cut leaves the click to the other hand's log
        }
        if (!(player instanceof ServerPlayer worker)) {
            return axe ? strikeFromHere(player) : log.isEmpty() && planksOf(level, stack).isPresent() ? ItemInteractionResult.SUCCESS : ItemInteractionResult.CONSUME;
        }
        if (axe) {
            if (cut == null) {
                start(worker);
            }
        } else if (!offHand || log.isEmpty() && restedFromThisClick()) {
            put(worker, stack);
        }
        return ItemInteractionResult.CONSUME;
    }

    /** Puts one log of {@code stack} on the empty block. Machines cannot: nobody could take it back. */
    public boolean put(ServerPlayer player, ItemStack stack) {
        if (!log.isEmpty() || player instanceof FakePlayer) {
            return false;
        }
        if (planksOf(level, stack).isEmpty()) {
            tell(player, "cutting_wrong_log");
            return false;
        }
        log = stack.copyWithCount(1);
        owner = player.getUUID();
        stack.consume(1, player);
        touch();
        sound(SoundEvents.WOOD_PLACE, 1.0f);
        changed();
        return true;
    }

    /** Gives the whole log back to its owner, unless it is being cut. */
    public boolean takeBack(Player player) {
        // Only who may take it gets as far as the rest: someone else's clicks cannot keep the owner waiting.
        if (!(player instanceof ServerPlayer taker) || taker instanceof FakePlayer || log.isEmpty() || cut != null || !allows(taker)) {
            return false;
        }
        return restedFromThisClick() && handOver(taker, removeLog());
    }

    /** Whether the hands had rested before this click, which starts the wait again: a button held down does one thing only. */
    private boolean restedFromThisClick() {
        boolean rested = rested();
        touch();
        return rested;
    }

    private void touch() {
        touched = level.getGameTime();
    }

    private boolean rested() {
        return level.getGameTime() - touched > REST_TICKS;
    }

    private boolean allows(ServerPlayer player) {
        if (owner == null || owner.equals(player.getUUID())) {
            return true;
        }
        tell(player, "cutting_not_yours");
        return false;
    }

    /** Takes the log off, ending any cut: the one way out for an uncut log. */
    ItemStack removeLog() {
        stop();
        ItemStack out = log;
        log = ItemStack.EMPTY;
        owner = null;
        changed();
        return out;
    }

    /** The commands that move or replace blocks empty it first, as any container. */
    @Override
    public void clearContent() {
        removeLog();
    }

    // ---- Cutting ----

    /** Starts cutting the log. Machines cannot, and a player has one cut at a time. */
    public boolean start(ServerPlayer player) {
        if (cut != null || player instanceof FakePlayer) {
            return false;
        }
        if (log.isEmpty() && !rested()) {
            return false; // the click of the last strike, or a hand still pressing: the result stays on the screen
        }
        if (planksOf(level, log).isEmpty()) {
            tell(player, log.isEmpty() ? "cutting_no_log" : "cutting_wrong_log");
            return false;
        }
        if (!allows(player) || !canGoOn(player)) {
            return false;
        }
        WoodcuttingBalance.Cutting rhythm = WoodcuttingBalance.current().cutting();
        if (!ActiveCuts.begin(player, this, rhythm.maxActiveCuts())) {
            tell(player, "cutting_busy");
            return false;
        }
        cut = new Cut(ActiveCuts.nextRound(), rhythm, Math.round(player.connection.latency() / 50f));
        cutter = player;
        sound(SoundEvents.WOOD_HIT, 0.8f);
        changed();
        return true;
    }

    /** What must stay true from the start to the last strike. */
    private boolean canGoOn(ServerPlayer player) {
        return !isRemoved() && player.isAlive() && !player.isRemoved() && !player.hasDisconnected() && !player.isSpectator() && player.level() == level
                && isAxe(player.getMainHandItem()) && player.canInteractWithBlock(worldPosition, 1.0);
    }

    /** A strike of {@code player} arrived. The last one finishes the cut. */
    boolean strike(ServerPlayer player, int round, int strike) {
        if (cut == null || player != cutter) {
            return false;
        }
        if (!canGoOn(player)) {
            interrupt();
            return false;
        }
        if (!cut.strike(round, strike)) {
            return false;
        }
        chips(cut.finished() ? 24 : 10);
        if (cut.finished()) {
            finish(player, cut.precision());
        } else {
            sound(SoundEvents.AXE_STRIP, 0.8f + 0.3f * (float) cut.lastScore());
            changed();
        }
        return true;
    }

    /** One game tick, on either side. */
    public void tick() {
        if (level.isClientSide) {
            viewTicks++;
        } else if (cut != null) {
            cut.tick();
            if (cut.missed() || !canGoOn(cutter)) {
                interrupt();
            } else if (cut.ticks() % SYNC_TICKS == 0) {
                changed();
            }
        }
    }

    /** The cutter is leaving the game. */
    void leave() {
        stop();
        changed();
    }

    /** Stops a cut whose player is gone or can no longer make it, in case this block is not ticking to notice. */
    void checkCutter() {
        if (cut != null && !canGoOn(cutter)) {
            interrupt();
        }
    }

    /** The cut stops halfway: the log is whole and can be cut again. */
    private void interrupt() {
        ServerPlayer player = cutter;
        stop();
        changed();
        if (!player.hasDisconnected()) {
            tell(player, "cutting_stopped");
        }
    }

    private void stop() {
        if (cut != null) {
            ActiveCuts.end(cutter, this);
            cut = null;
            cutter = null;
        }
    }

    /** The log is used up first, then everything it gives, all in one step: there is no moment to get both, or either twice. */
    private void finish(ServerPlayer player, double precision) {
        ItemStack done = log;
        Optional<Item> planks = planksOf(level, done);
        if (planks.isEmpty()) {
            interrupt(); // a reload took this wood out of the list, or its recipe
            return;
        }
        sound(SoundEvents.WOOD_BREAK, 1.0f);
        removeLog();
        touch();
        // Creative and machines get ordinary wood and no XP, like someone who has not learned the job.
        int level = ProfessionService.earnsXp(player) ? ProfessionService.level(player, ActiveCuts.WOODCUTTER).map(ProfessionLevel::level).orElse(0) : 0;
        Item product = WoodcuttingBalance.current().quality().rank(level, precision, player.getRandom().nextDouble())
                .<Item>map(rank -> ModItems.RANKED_PLANKS.get(rank).get()).orElse(planks.get());
        ItemStack cutPlanks = new ItemStack(product, WoodcuttingBalance.PLANKS_PER_LOG);
        Component name = cutPlanks.getHoverName();
        boolean all = handOver(player, cutPlanks);
        int before = xp(player);
        ProfessionService.worked(player, JobXpBalance.Activity.LOG_CUT, reward -> reward.counts(done));
        player.getMainHandItem().hurtAndBreak(1, player, EquipmentSlot.MAINHAND);

        MutableComponent message = Component.translatable("message.mitofus.cutting_done", WoodcuttingBalance.PLANKS_PER_LOG, name,
                EquipmentRules.formatPercent(precision));
        int gained = xp(player) - before;
        if (gained > 0) {
            message = Component.translatable("message.mitofus.cutting_done_xp", message, gained);
        } else if (!ProfessionService.get(player).learned(ActiveCuts.WOODCUTTER)) {
            message = Component.translatable("message.mitofus.cutting_done_unlearned", message);
        }
        if (all) {
            player.displayClientMessage(message, true);
        }
    }

    private static int xp(ServerPlayer player) {
        return ProfessionService.get(player).xp().getOrDefault(ActiveCuts.WOODCUTTER, 0);
    }

    /**
     * Into the inventory, and what does not fit falls at the player's feet. If the world refuses that drop, it stays on the block, still
     * theirs, to be taken later.
     *
     * @return whether nothing stayed on the block
     */
    private boolean handOver(ServerPlayer player, ItemStack stack) {
        ItemStack left = ItemHandlerHelper.insertItemStacked(new PlayerMainInvWrapper(player.getInventory()), stack.copy(), false);
        if (left.getCount() < stack.getCount()) {
            level.playSound(null, player.blockPosition(), SoundEvents.ITEM_PICKUP, SoundSource.PLAYERS, 0.2f, 1.6f);
        }
        if (left.isEmpty()) {
            return true;
        }
        ItemEntity drop = new ItemEntity(level, player.getX(), player.getY() + 0.5, player.getZ(), left.copy());
        drop.setPickUpDelay(40);
        drop.setDeltaMovement(Vec3.ZERO);
        if (level.addFreshEntity(drop)) {
            return true;
        }
        log = left;
        owner = player.getUUID();
        changed();
        tell(player, "cutting_left");
        return false;
    }

    private static void tell(ServerPlayer player, String message) {
        player.displayClientMessage(Component.translatable("message.mitofus." + message), true);
    }

    private void sound(SoundEvent sound, float pitch) {
        level.playSound(null, worldPosition, sound, SoundSource.BLOCKS, 0.9f, pitch);
    }

    private void chips(int count) {
        if (level instanceof ServerLevel server && log.getItem() instanceof BlockItem item) {
            server.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, item.getBlock().defaultBlockState()),
                    worldPosition.getX() + 0.5, worldPosition.getY() + 0.85, worldPosition.getZ() + 0.5, count, 0.15, 0.15, 0.15, 0.05);
        }
    }

    /** The chunk is unloading or the block is gone: the cut ends, and the log stays wherever it was. */
    @Override
    public void setRemoved() {
        stop();
        super.setRemoved();
    }

    // ---- The client's side of a cut ----

    /** The cut {@code player} is making here, as this client sees it. */
    public Optional<View> viewOf(Player player) {
        return Optional.ofNullable(view).filter(seen -> seen.cutter().equals(player.getUUID()));
    }

    /** The cut anyone is making here, as this client sees it. */
    public Optional<View> view() {
        return Optional.ofNullable(view);
    }

    /** The ticks this client has seen of the cut. */
    public int viewTicks() {
        return viewTicks;
    }

    /** Client only: the axe clicked. In a cut of theirs it is a strike, once per turn; a hand that keeps pressing strikes as soon as it can, badly. */
    private ItemInteractionResult strikeFromHere(Player player) {
        Optional<View> mine = viewOf(player);
        if (mine.isEmpty()) {
            return ItemInteractionResult.CONSUME;
        }
        WoodcuttingBalance.Cutting rhythm = mine.get().rhythm();
        int turn = viewTicks / rhythm.strikeTicks();
        if (turn >= rhythm.strikes() || turn <= lastSent || viewTicks % rhythm.strikeTicks() < rhythm.opensAt()) {
            return ItemInteractionResult.CONSUME;
        }
        lastSent = turn;
        PacketDistributor.sendToServer(new CutStrikePayload(mine.get().round(), turn));
        return ItemInteractionResult.SUCCESS;
    }

    // ---- Saving and sending ----

    private void changed() {
        setChanged();
        if (level != null && !isRemoved()) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_ALL);
        }
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        if (!log.isEmpty()) {
            tag.put("log", log.save(registries));
        }
        if (owner != null) {
            tag.putUUID("owner", owner);
        }
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        log = ItemStack.parseOptional(registries, tag.getCompound("log"));
        owner = tag.hasUUID("owner") ? tag.getUUID("owner") : null;
    }

    /** What the clients get: the log, and the cut that is never saved. */
    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = new CompoundTag();
        if (!log.isEmpty()) {
            tag.put("log", log.save(registries));
        }
        if (cut != null) {
            CompoundTag seen = new CompoundTag();
            seen.putInt("round", cut.round());
            seen.putUUID("cutter", cutter.getUUID());
            seen.putInt("ticks", cut.ticks());
            seen.putInt("strikes", cut.strikesDone());
            seen.putDouble("score", cut.lastScore());
            seen.put("rhythm", WoodcuttingBalance.Cutting.CODEC.encodeStart(NbtOps.INSTANCE, cut.rhythm()).getOrThrow());
            tag.put("cut", seen);
        }
        return tag;
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    public void handleUpdateTag(CompoundTag tag, HolderLookup.Provider registries) {
        super.handleUpdateTag(tag, registries);
        see(tag);
    }

    @Override
    public void onDataPacket(Connection connection, ClientboundBlockEntityDataPacket packet, HolderLookup.Provider registries) {
        CompoundTag tag = packet.getTag();
        // An empty tag is a real state here (no log), and the default handler skips it.
        loadWithComponents(tag == null ? new CompoundTag() : tag, registries);
        see(tag == null ? new CompoundTag() : tag);
    }

    /** Takes in the cut the server told. Its time travels as long as a strike's start did, so on a steady connection the count does not move. */
    private void see(CompoundTag tag) {
        CompoundTag seen = tag.getCompound("cut");
        Optional<WoodcuttingBalance.Cutting> rhythm = WoodcuttingBalance.Cutting.CODEC.parse(NbtOps.INSTANCE, seen.getCompound("rhythm")).result();
        if (rhythm.isEmpty()) {
            view = null; // no cut
            return;
        }
        int round = seen.getInt("round");
        // Also in the same cut: if the server did not take a strike (this client was ahead of it), another press can still make it.
        lastSent = seen.getInt("strikes") - 1;
        viewTicks = seen.getInt("ticks");
        view = new View(round, seen.getUUID("cutter"), seen.getInt("strikes"), seen.getDouble("score"), rhythm.get());
    }
}
