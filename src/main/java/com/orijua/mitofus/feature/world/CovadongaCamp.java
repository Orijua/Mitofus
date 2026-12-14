package com.orijua.mitofus.feature.world;

import com.orijua.mitofus.Mitofus;
import com.orijua.mitofus.core.config.CovadongaBalance;
import com.orijua.mitofus.core.registry.ModEntities;
import com.orijua.mitofus.feature.equipment.EquipmentService;
import com.orijua.mitofus.feature.equipment.ItemRating;
import com.orijua.mitofus.feature.mob.CovadongaBandit;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.level.saveddata.SavedData;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * Covadonga's smoke camp encounter (#437): one axe bandit ({@link CovadongaBandit}) at a small, optional camp whose look and
 * place are {@link CovadongaCampSite}'s (provisional; a later site can replace it without touching this class).
 * <p>
 * It is not in the templates: like the board and signs ({@link CovadongaFixtures}) it is put up at run time, in every world,
 * new or older than this change, once, the first time a player in Mitofus comes near. A site not loaded yet makes it wait;
 * when every site is blocked, the world has no camp (logged, and recorded so it is not tried again).
 * <p>
 * The camp keeps one bandit: the same one through a retreat, a player's death or a restart. When he is defeated, every
 * player who hit him or blocked his strike, still in the clearing and not yet rewarded, gets a Rare iron chestplate of their
 * own (never from a chest), once per character. A new bandit comes back only after nobody has been in the clearing for the
 * quiet time in the JSON.
 */
public final class CovadongaCamp extends SavedData {
    private static final String NAME = Mitofus.MODID + "_covadonga_camp";
    /** A player in Mitofus this close to the landing spot makes the camp be put up. */
    static final double PLACE_RADIUS = 160.0;
    private static final int CHECK_TICKS = 20;
    /** No defeat to count from: a bandit stands (or none has come yet). */
    public static final long NONE = Long.MIN_VALUE;

    /** Whether the camp was put up, given up, or not tried yet. */
    public enum Status { PENDING, PLACED, SKIPPED }

    private Status status = Status.PENDING;
    private BlockPos fire;
    private UUID bandit;
    /** Game time of the last defeat; {@link #NONE} while a bandit stands. */
    private long defeatedAt = NONE;
    /** Game time a player was last seen in the clearing. */
    private long lastOccupied = -1;
    private final Set<UUID> rewarded = new LinkedHashSet<>();

    /** For game tests: fake players, which are not in the player list, by their ids; null outside a test. */
    private static volatile Map<UUID, ServerPlayer> testPlayers;

    private CovadongaCamp() {
    }

    public static void register(IEventBus gameBus) {
        gameBus.addListener(CovadongaCamp::onPlayerTick);
        gameBus.addListener(CovadongaCamp::onLevelTick);
    }

    public static CovadongaCamp get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(new SavedData.Factory<>(CovadongaCamp::new, CovadongaCamp::load), NAME);
    }

    public Status status() {
        return status;
    }

    public Optional<BlockPos> fire() {
        return Optional.ofNullable(fire);
    }

    public Optional<UUID> bandit() {
        return Optional.ofNullable(bandit);
    }

    public boolean rewarded(UUID player) {
        return rewarded.contains(player);
    }

    /** For game tests: the camp forgotten, as in a world that never had one. */
    public static void forget(MinecraftServer server) {
        CovadongaCamp data = get(server);
        data.status = Status.PENDING;
        data.fire = null;
        data.bandit = null;
        data.defeatedAt = NONE;
        data.lastOccupied = -1;
        data.rewarded.clear();
        data.setDirty();
    }

    /** Once a second per player, until the camp is put up or given up: a player in Mitofus near the landing spot tries it. */
    private static void onPlayerTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || player.tickCount % CHECK_TICKS != 0 || !MitofusWorld.is(player.level())
                || get(player.server).status != Status.PENDING) {
            return;
        }
        ServerLevel level = player.serverLevel();
        Optional<BlockPos> landing = WorldSites.landingFor(level.getSeed());
        if (landing.isEmpty() || player.blockPosition().distSqr(landing.get()) > PLACE_RADIUS * PLACE_RADIUS) {
            return;
        }
        CovadongaFixtures.village(level, landing.get()).ifPresent(start -> putUp(level, start));
    }

    private static void onLevelTick(LevelTickEvent.Post event) {
        if (event.getLevel() instanceof ServerLevel level && MitofusWorld.is(level) && level.getGameTime() % CHECK_TICKS == 0) {
            tick(level);
        }
    }


    /**
     * Tries the sites of {@code start} in order and puts the camp on the first that fits: true once it is decided (put up or
     * given up), false while the next site to try is not loaded yet.
     */
    public static boolean putUp(ServerLevel level, StructureStart start) {
        return putUp(level, CovadongaCampSite.find(level, start));
    }

    /** For game tests: the same over {@code sites}, with no village around them. */
    public static boolean putUp(ServerLevel level, List<BlockPos> sites) {
        return putUp(level, CovadongaCampSite.find(level, sites));
    }

    private static boolean putUp(ServerLevel level, CovadongaCampSite.Search found) {
        CovadongaCamp data = get(level.getServer());
        if (data.status != Status.PENDING) {
            return true;
        }
        if (found.waiting()) {
            return false;
        }
        if (found.fire().isPresent()) {
            place(level, found.fire().get());
            return true;
        }
        data.status = Status.SKIPPED;
        data.setDirty();
        Mitofus.LOGGER.info("Covadonga: no free site for the smoke camp; this world has none");
        return true;
    }



    private static void spawnBandit(ServerLevel level, CovadongaCamp data) {
        CovadongaBandit bandit = ModEntities.COVADONGA_BANDIT.get().create(level);
        if (bandit == null) {
            return;
        }
        BlockPos at = data.fire.offset(CovadongaCampSite.BANDIT);
        bandit.moveTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, level.random.nextFloat() * 360.0f, 0.0f);
        bandit.prepare(data.fire);
        if (level.addFreshEntity(bandit)) {
            data.bandit = bandit.getUUID();
            data.defeatedAt = NONE;
            data.setDirty();
        }
    }

    /**
     * Once a second while the camp is loaded: a player in the clearing is noted; after a defeat, a new bandit comes when
     * nobody has been there for the quiet time and nobody is there now.
     */
    public static void tick(ServerLevel level) {
        CovadongaCamp data = get(level.getServer());
        if (data.status != Status.PLACED || data.fire == null || !level.isLoaded(data.fire)) {
            return;
        }
        CovadongaBalance.Camp camp = CovadongaBalance.current().camp();
        long now = level.getGameTime();
        if (anyoneInClearing(level, data.fire, camp.clearingRadiusBlocks())) {
            data.lastOccupied = now;
            data.setDirty();
            return;
        }
        if (returnsNow(data.defeatedAt, data.lastOccupied, now, camp.respawnQuietTicks(), false)) {
            spawnBandit(level, data);
        }
    }

    /**
     * Whether a new bandit comes now: only after a defeat ({@code defeatedAt} is {@link #NONE} while one stands), with nobody in the
     * clearing, once {@code quietTicks} have passed since both the defeat and the last time someone was there.
     */
    public static boolean returnsNow(long defeatedAt, long lastOccupied, long now, long quietTicks, boolean occupied) {
        return defeatedAt != NONE && !occupied && now - Math.max(defeatedAt, lastOccupied) >= quietTicks;
    }

    private static boolean anyoneInClearing(ServerLevel level, BlockPos fire, double radius) {
        for (Player player : level.players()) {
            if (!player.isSpectator() && player.distanceToSqr(fire.getX() + 0.5, fire.getY(), fire.getZ() + 0.5) <= radius * radius) {
                return true;
            }
        }
        return false;
    }

    /**
     * The camp's bandit fell: the camp rests, and every participant still in the clearing, alive and not yet rewarded gets
     * their own Rare iron chestplate. A bandit of no camp (or of an older one) changes nothing.
     */
    public static void defeated(ServerLevel level, CovadongaBandit bandit) {
        CovadongaCamp data = get(level.getServer());
        if (data.bandit == null || !data.bandit.equals(bandit.getUUID())) {
            return;
        }
        long now = level.getGameTime();
        data.bandit = null;
        data.defeatedAt = now;
        data.lastOccupied = now;
        double radius = CovadongaBalance.current().camp().clearingRadiusBlocks();
        for (UUID id : bandit.participants()) {
            ServerPlayer player = level.getServer().getPlayerList().getPlayer(id);
            if (player == null && testPlayers != null) {
                player = testPlayers.get(id);
            }
            if (player == null || player.level() != level || !player.isAlive() || player.isSpectator()
                    || player.distanceToSqr(bandit) > radius * radius || data.rewarded.contains(id)) {
                continue;
            }
            data.rewarded.add(id);
            reward(level, player);
        }
        data.setDirty();
    }

    /** The chestplate, rated Rare, into the player's inventory (or at their feet when it is full). */
    static void reward(ServerLevel level, ServerPlayer player) {
        ItemStack chestplate = new ItemStack(Items.IRON_CHESTPLATE);
        EquipmentService.rateAs(level, chestplate, ItemRating.RARE, level.random);
        player.displayClientMessage(Component.translatable("message.mitofus.covadonga_camp.reward", chestplate.getHoverName()), false);
        if (!player.getInventory().add(chestplate)) {
            player.drop(chestplate, false);
        }
    }

    /** The live bandit of the camp, if he is loaded. */
    public static Optional<CovadongaBandit> liveBandit(ServerLevel level) {
        CovadongaCamp data = get(level.getServer());
        if (data.bandit == null) {
            return Optional.empty();
        }
        Entity entity = level.getEntity(data.bandit);
        return entity instanceof CovadongaBandit bandit && bandit.isAlive() ? Optional.of(bandit) : Optional.empty();
    }

    static CovadongaCamp load(CompoundTag tag, HolderLookup.Provider registries) {
        CovadongaCamp data = new CovadongaCamp();
        try {
            data.status = Status.valueOf(tag.getString("status").toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            data.status = Status.PENDING;
        }
        data.fire = NbtUtils.readBlockPos(tag, "fire").orElse(null);
        data.bandit = tag.hasUUID("bandit") ? tag.getUUID("bandit") : null;
        data.defeatedAt = tag.contains("defeated_at") ? tag.getLong("defeated_at") : NONE;
        data.lastOccupied = tag.contains("last_occupied") ? tag.getLong("last_occupied") : -1;
        for (Tag id : tag.getList("rewarded", Tag.TAG_INT_ARRAY)) {
            data.rewarded.add(NbtUtils.loadUUID(id));
        }
        if (data.status == Status.PLACED && data.fire == null) {
            data.status = Status.PENDING;
        }
        return data;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        tag.putString("status", status.name().toLowerCase(Locale.ROOT));
        if (fire != null) {
            tag.put("fire", NbtUtils.writeBlockPos(fire));
        }
        if (bandit != null) {
            tag.putUUID("bandit", bandit);
        }
        tag.putLong("defeated_at", defeatedAt);
        tag.putLong("last_occupied", lastOccupied);
        ListTag list = new ListTag();
        rewarded.forEach(id -> list.add(NbtUtils.createUUID(id)));
        tag.put("rewarded", list);
        return tag;
    }

    /** Puts the camp up with its fire at {@code fire} and calls its bandit. */
    public static void place(ServerLevel level, BlockPos fire) {
        CovadongaCampSite.build(level, fire);
        CovadongaCamp data = get(level.getServer());
        data.status = Status.PLACED;
        data.fire = fire.immutable();
        data.setDirty();
        Mitofus.LOGGER.info("Covadonga: the smoke camp was put up at {}", fire);
        spawnBandit(level, data);
    }

    /** For game tests: lets {@link #defeated} find these fake players (null to stop). */
    public static void testPlayers(Map<UUID, ServerPlayer> players) {
        testPlayers = players;
    }

    /** For game tests: a copy of the saved state read back, as after a restart. */
    public static CovadongaCamp roundTrip(MinecraftServer server) {
        return load(get(server).save(new CompoundTag(), server.registryAccess()), server.registryAccess());
    }

    /** For game tests: whether a new bandit could come now (the camp rests after a defeat). */
    public boolean resting() {
        return defeatedAt != NONE;
    }

    /** For game tests: pretends the last defeat and the last visit were {@code ticks} ago. */
    public static void agePast(ServerLevel level, long ticks) {
        CovadongaCamp data = get(level.getServer());
        data.defeatedAt = level.getGameTime() - ticks;
        data.lastOccupied = Math.min(data.lastOccupied, data.defeatedAt);
        data.setDirty();
    }
}
