package com.orijua.mitofus.feature.world;

import com.orijua.mitofus.Mitofus;
import com.orijua.mitofus.core.config.CovadongaBalance;
import com.orijua.mitofus.core.registry.ModEntities;
import com.orijua.mitofus.feature.mob.CampMobs;
import com.orijua.mitofus.feature.npc.ExplorerNpc;
import com.orijua.mitofus.feature.quest.QuestService;
import com.orijua.mitofus.feature.quest.goal.GoalTracker;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.Wolf;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.level.saveddata.SavedData;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * The wolf-pack trail beyond Covadonga's smoke camp (#563, design #559): a clearing where four den wolves hold an explorer on a
 * rock ledge. Its place and blocks are {@link ExplorerTrailSite}'s.
 * <p>
 * Like the camp ({@link CovadongaCamp}) it is put up at run time, in every world, new or older, once: the first time a player in
 * Mitofus comes near the camp (or near the camp's first site, in a world with no camp). A spot not loaded yet makes it wait; when
 * every spot is blocked, the world has no trail.
 * <p>
 * The pack: each wolf keeps to its spot and notices a player only within the notice radius. A wolf that notices a player, or is
 * hit by one, howls and calls the pack wolves within the call radius; walking into the middle brings all four, coming in from an
 * edge one or two. A wolf whose prey gets too far from its spot lets go and goes back. The trail is clear when no pack wolf has
 * been in the clearing for the clear time, by killing or luring them: the wolves still alive scatter, the explorer climbs down,
 * and every player who had the quest active then, took part (hit a pack wolf or was its prey) and is in the clearing, or comes
 * into it before the next pack, completes the quest's goal. A new pack (and the explorer back on the ledge) comes only after
 * nobody has been in the clearing for the quiet time.
 */
public final class ExplorerTrail extends SavedData {
    private static final String NAME = Mitofus.MODID + "_explorer_trail";
    /** The quest the explorer gives, and the goal's milestone that clearing the trail reaches. */
    public static final ResourceLocation QUEST = Mitofus.id("explorer_trail");
    public static final ResourceLocation CLEARED = Mitofus.id("explorer_trail_cleared");
    /** A player in Mitofus this close to the camp makes the trail be put up. */
    static final double PLACE_RADIUS = 96.0;
    /** The occasional howl is played only while a player is this close to the clearing. */
    static final double HEARING = 64.0;
    /** A wolf with no prey farther than this from its spot walks back to it. */
    static final double HOME_SLACK = 2.5;
    private static final int PLACE_CHECK_TICKS = 20;
    private static final int TICKS = 5;
    /** The explorer is called back when missing for this many checks with the clearing loaded (not just loading). */
    private static final int MISSING_CHECKS = 8;
    /** No clear to count from: a pack holds the trail. */
    public static final long NONE = Long.MIN_VALUE;

    /** Whether the trail was put up, given up, or not tried yet. */
    public enum Status { PENDING, PLACED, SKIPPED }

    private Status status = Status.PENDING;
    private BlockPos centre;
    private Rotation rotation = Rotation.NONE;
    private UUID explorer;
    /** The pack: each wolf's id and the index of its spot in {@link ExplorerTrailSite#WOLF_SPOTS}. */
    private final Map<UUID, Integer> wolves = new LinkedHashMap<>();
    /** Game time of the last clear; {@link #NONE} while a pack holds the trail. */
    private long clearedAt = NONE;
    private long lastOccupied = -1;
    /** Players who hit a wolf of this pack or were its prey. */
    private final Set<UUID> participants = new LinkedHashSet<>();
    /** At the last clear: players with the quest active who took part and were not in the clearing yet. */
    private final Set<UUID> pending = new LinkedHashSet<>();
    /** In memory only: since when the clearing has had no pack wolf, and how long the explorer has been missing. */
    private long emptySince = NONE;
    private int explorerMissing;

    /** For game tests: fake players, which are not in the level's player list; null outside a test. */
    private static volatile Collection<ServerPlayer> testPlayers;

    private ExplorerTrail() {
    }

    public static void register(IEventBus gameBus) {
        gameBus.addListener(ExplorerTrail::onPlayerTick);
        gameBus.addListener(ExplorerTrail::onLevelTick);
        gameBus.addListener(ExplorerTrail::onIncomingDamage);
        gameBus.addListener(ExplorerTrail::onChangeTarget);
        gameBus.addListener(ExplorerTrail::onDeath);
        gameBus.addListener(ExplorerTrail::onJoin);
    }

    public static ExplorerTrail get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(new SavedData.Factory<>(ExplorerTrail::new, ExplorerTrail::load), NAME);
    }

    public Status status() {
        return status;
    }

    public Optional<BlockPos> centre() {
        return Optional.ofNullable(centre);
    }

    public boolean cleared() {
        return clearedAt != NONE;
    }

    public Set<UUID> participants() {
        return Set.copyOf(participants);
    }

    /** Where {@code local} (see {@link ExplorerTrailSite}) is in the world; the trail must be placed. */
    public BlockPos world(BlockPos local) {
        return centre.offset(local.rotate(rotation));
    }

    /** For game tests: the trail forgotten, as in a world that never had one. */
    public static void forget(MinecraftServer server) {
        ExplorerTrail data = get(server);
        data.status = Status.PENDING;
        data.centre = null;
        data.rotation = Rotation.NONE;
        data.explorer = null;
        data.wolves.clear();
        data.clearedAt = NONE;
        data.lastOccupied = -1;
        data.participants.clear();
        data.pending.clear();
        data.emptySince = NONE;
        data.explorerMissing = 0;
        data.setDirty();
    }

    /** Once a second per player, until the trail is put up or given up: a player in Mitofus near the camp tries it. */
    private static void onPlayerTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || player.tickCount % PLACE_CHECK_TICKS != 0 || !MitofusWorld.is(player.level())
                || get(player.server).status != Status.PENDING) {
            return;
        }
        ServerLevel level = player.serverLevel();
        Optional<BlockPos> landing = WorldSites.landingFor(level.getSeed());
        if (landing.isEmpty()) {
            return;
        }
        Optional<StructureStart> village = CovadongaFixtures.village(level, landing.get());
        Optional<BlockPos> camp = village.flatMap(start -> anchor(level, start));
        if (camp.isEmpty() || player.blockPosition().distSqr(camp.get()) > PLACE_RADIUS * PLACE_RADIUS) {
            return;
        }
        putUp(level, ExplorerTrailSite.find(level, village.get(), landing.get(), camp.get()), camp.get());
    }

    /** Where the trail starts from: the camp's fire; in a world that has no camp, the camp's first site; none while undecided. */
    static Optional<BlockPos> anchor(ServerLevel level, StructureStart village) {
        CovadongaCamp camp = CovadongaCamp.get(level.getServer());
        return switch (camp.status()) {
            case PLACED -> camp.fire();
            case SKIPPED -> CovadongaCampSite.sites(village).stream().findFirst();
            case PENDING -> Optional.empty();
        };
    }

    /** For game tests: tries {@code spots} beyond {@code camp} with no village around them; true once decided. */
    public static boolean putUp(ServerLevel level, BlockPos camp, List<BlockPos> spots) {
        return putUp(level, ExplorerTrailSite.find(level, camp, spots), camp);
    }

    private static boolean putUp(ServerLevel level, ExplorerTrailSite.Search found, BlockPos camp) {
        ExplorerTrail data = get(level.getServer());
        if (data.status != Status.PENDING) {
            return true;
        }
        if (found.waiting()) {
            return false;
        }
        if (found.placement().isEmpty()) {
            data.status = Status.SKIPPED;
            data.setDirty();
            Mitofus.LOGGER.info("Covadonga: no free spot for the explorer's trail; this world has none");
            return true;
        }
        ExplorerTrailSite.Placement placement = found.placement().get();
        ExplorerTrailSite.build(level, camp, placement);
        data.status = Status.PLACED;
        data.centre = placement.centre().immutable();
        data.rotation = placement.rotation();
        data.setDirty();
        Mitofus.LOGGER.info("Covadonga: the explorer's trail was put up at {}", data.centre);
        data.spawnExplorer(level);
        data.spawnPack(level);
        return true;
    }

    private static void onLevelTick(LevelTickEvent.Post event) {
        if (event.getLevel() instanceof ServerLevel level && MitofusWorld.is(level) && level.getGameTime() % TICKS == 0) {
            tick(level);
        }
    }

    /**
     * Four times a second while the clearing is loaded: the pack notices, chases and lets go; the clearing is watched for the
     * clear and for visitors; after a clear, late participants are credited and a new pack comes after the quiet time.
     */
    public static void tick(ServerLevel level) {
        ExplorerTrail data = get(level.getServer());
        if (data.status != Status.PLACED || data.centre == null || !data.loaded(level)) {
            return;
        }
        CovadongaBalance.Explorer rules = CovadongaBalance.current().explorer();
        long now = level.getGameTime();
        data.keepExplorer(level);
        List<Wolf> pack = data.livePack(level);
        if (!data.cleared()) {
            for (Wolf wolf : pack) {
                data.steer(level, wolf, rules);
            }
            if (pack.stream().anyMatch(wolf -> data.inClearing(wolf, rules))) {
                data.emptySince = NONE;
            } else if (data.emptySince == NONE) {
                data.emptySince = now;
            } else if (now - data.emptySince >= rules.clearTicks()) {
                data.clear(level, pack, rules);
            }
            if (!pack.isEmpty() && now % (rules.howlIntervalSeconds() * 20L) == 0 && data.anyoneNear(level, HEARING)) {
                howl(level, pack.get(level.random.nextInt(pack.size())), rules);
            }
        }
        boolean occupied = false;
        for (ServerPlayer player : players(level)) {
            if (data.inClearing(player, rules)) {
                occupied = true;
                if (data.pending.remove(player.getUUID())) {
                    credit(player);
                }
            }
        }
        if (occupied) {
            data.lastOccupied = now;
            data.setDirty();
        } else if (CovadongaCamp.returnsNow(data.clearedAt, data.lastOccupied, now, rules.respawnQuietTicks(), false)) {
            data.spawnPack(level);
        }
    }

    /** Whether the clearing and the ledge are loaded with their entities. */
    private boolean loaded(ServerLevel level) {
        for (int dx : new int[]{-12, 12}) {
            for (int dz : new int[]{-12, 12}) {
                if (!level.isPositionEntityTicking(centre.offset(dx, 0, dz))) {
                    return false;
                }
            }
        }
        return true;
    }

    /** One wolf: it lets go of prey that is gone or too far, or picks prey within notice, or walks back to its spot. */
    private void steer(ServerLevel level, Wolf wolf, CovadongaBalance.Explorer rules) {
        BlockPos spot = spot(level, wolves.get(wolf.getUUID()));
        LivingEntity prey = wolf.getTarget();
        if (prey != null) {
            boolean gone = !prey.isAlive() || prey instanceof Player player && (player.isSpectator() || player.isCreative());
            double leash = rules.leashBlocks() * rules.leashBlocks();
            if (gone || prey.distanceToSqr(spot.getCenter()) > leash || wolf.distanceToSqr(spot.getCenter()) > leash) {
                letGo(wolf, spot);
            }
            return;
        }
        ServerPlayer nearest = null;
        double best = rules.noticeRadiusBlocks() * rules.noticeRadiusBlocks();
        for (ServerPlayer player : players(level)) {
            double distance = player.distanceToSqr(wolf);
            if (prey(player) && distance <= best) {
                best = distance;
                nearest = player;
            }
        }
        if (nearest != null) {
            engage(level, wolf, nearest, rules);
        } else if (wolf.distanceToSqr(spot.getBottomCenter()) > HOME_SLACK * HOME_SLACK && wolf.getNavigation().isDone()) {
            wolf.getNavigation().moveTo(spot.getX() + 0.5, spot.getY(), spot.getZ() + 0.5, 1.0);
        }
    }

    private static boolean prey(Player player) {
        return player.isAlive() && !player.isSpectator() && !player.isCreative();
    }

    /** {@code wolf} goes for {@code player}, howls and calls the pack wolves near it that have no prey yet. */
    private void engage(ServerLevel level, Wolf wolf, ServerPlayer player, CovadongaBalance.Explorer rules) {
        wolf.setTarget(player);
        howl(level, wolf, rules);
        double call = rules.callRadiusBlocks() * rules.callRadiusBlocks();
        for (Wolf other : livePack(level)) {
            if (other != wolf && other.getTarget() == null && other.distanceToSqr(wolf) <= call) {
                other.setTarget(player);
            }
        }
    }

    private static void letGo(Wolf wolf, BlockPos spot) {
        wolf.stopBeingAngry();
        wolf.setTarget(null);
        wolf.getNavigation().moveTo(spot.getX() + 0.5, spot.getY(), spot.getZ() + 0.5, 1.0);
    }

    private static void howl(ServerLevel level, Wolf wolf, CovadongaBalance.Explorer rules) {
        SoundEvent sound = BuiltInRegistries.SOUND_EVENT.getOptional(rules.howlSound())
                .orElseGet(() -> SoundEvent.createVariableRangeEvent(rules.howlSound()));
        level.playSound(null, wolf.blockPosition(), sound, SoundSource.HOSTILE, 3.0f, 0.9f + level.random.nextFloat() * 0.2f);
    }

    /** The trail is clear: the wolves left scatter, the explorer climbs down and the participants with the quest are credited. */
    private void clear(ServerLevel level, List<Wolf> pack, CovadongaBalance.Explorer rules) {
        long now = level.getGameTime();
        clearedAt = now;
        lastOccupied = now;
        emptySince = NONE;
        pack.forEach(Entity::discard);
        wolves.clear();
        liveExplorer(level).ifPresent(npc -> place(level, npc, false));
        pending.clear();
        for (UUID id : participants) {
            ServerPlayer player = player(level, id);
            if (player == null || !QuestService.get(player).isActive(QUEST)) {
                continue;
            }
            if (player.level() == level && inClearing(player, rules)) {
                credit(player);
            } else {
                pending.add(id);
            }
        }
        participants.clear();
        for (ServerPlayer player : players(level)) {
            if (player.distanceToSqr(centre.getCenter()) <= HEARING * HEARING) {
                player.displayClientMessage(Component.translatable("message.mitofus.explorer_trail.clear"), false);
            }
        }
        setDirty();
    }

    /** The trail's goal for one player, if they still have the quest. */
    private static void credit(ServerPlayer player) {
        if (QuestService.get(player).isActive(QUEST)) {
            GoalTracker.milestone(player, CLEARED);
            player.displayClientMessage(Component.translatable("message.mitofus.explorer_trail.credit"), false);
        }
    }

    /** A new pack on its spots, the explorer back on the ledge, and the count of participants starting over. */
    private void spawnPack(ServerLevel level) {
        for (Wolf old : livePack(level)) {
            old.discard();
        }
        wolves.clear();
        participants.clear();
        pending.clear();
        clearedAt = NONE;
        emptySince = NONE;
        for (int i = 0; i < ExplorerTrailSite.WOLF_SPOTS.size(); i++) {
            Wolf wolf = EntityType.WOLF.create(level);
            if (wolf == null) {
                continue;
            }
            BlockPos spot = spot(level, i);
            wolf.moveTo(spot.getX() + 0.5, spot.getY(), spot.getZ() + 0.5, level.random.nextFloat() * 360.0f, 0.0f);
            wolf.addTag(CampMobs.CAMP);
            wolf.addTag(CampMobs.TRAIL_WOLF);
            wolf.setPersistenceRequired();
            wolves.put(wolf.getUUID(), i);
            if (!level.addFreshEntity(wolf)) {
                wolves.remove(wolf.getUUID());
            }
        }
        liveExplorer(level).ifPresent(npc -> place(level, npc, true));
        setDirty();
    }

    private void spawnExplorer(ServerLevel level) {
        ExplorerNpc npc = ModEntities.EXPLORER.get().create(level);
        if (npc == null) {
            return;
        }
        npc.setPersistenceRequired();
        place(level, npc, !cleared());
        if (level.addFreshEntity(npc)) {
            explorer = npc.getUUID();
            explorerMissing = 0;
            setDirty();
        }
    }

    /** The explorer stays: one missing while the clearing is loaded (removed with /kill) is called back where they should be. */
    private void keepExplorer(ServerLevel level) {
        if (liveExplorer(level).isPresent()) {
            explorerMissing = 0;
        } else if (++explorerMissing >= MISSING_CHECKS) {
            spawnExplorer(level);
        }
    }

    /** Puts the explorer on the ledge or, once the trail is clear, down in the clearing. */
    private void place(ServerLevel level, ExplorerNpc npc, boolean onLedge) {
        BlockPos at = onLedge ? world(ExplorerTrailSite.EXPLORER_LEDGE) : ground(level, ExplorerTrailSite.EXPLORER_GROUND);
        BlockPos facing = world(ExplorerTrailSite.EXPLORER_GROUND.offset(0, 0, -8));
        float yaw = (float) Math.toDegrees(Math.atan2(-(facing.getX() - at.getX()), facing.getZ() - at.getZ()));
        npc.getNavigation().stop();
        npc.moveTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, yaw, 0.0f);
        npc.setYHeadRot(yaw);
        npc.setDeltaMovement(net.minecraft.world.phys.Vec3.ZERO);
    }

    /** A wolf's spot on the ground (the clearing may be a block higher or lower there). */
    private BlockPos spot(ServerLevel level, Integer index) {
        return ground(level, ExplorerTrailSite.WOLF_SPOTS.get(index == null ? 0 : index));
    }

    private BlockPos ground(ServerLevel level, BlockPos local) {
        BlockPos column = world(local);
        return new BlockPos(column.getX(), level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, column.getX(), column.getZ()),
                column.getZ());
    }

    private boolean inClearing(Entity entity, CovadongaBalance.Explorer rules) {
        double dx = entity.getX() - (centre.getX() + 0.5);
        double dz = entity.getZ() - (centre.getZ() + 0.5);
        return dx * dx + dz * dz <= rules.clearingRadiusBlocks() * rules.clearingRadiusBlocks()
                && Math.abs(entity.getY() - centre.getY()) <= rules.clearingRadiusBlocks();
    }

    private boolean anyoneNear(ServerLevel level, double radius) {
        return players(level).stream().anyMatch(player -> !player.isSpectator() && player.distanceToSqr(centre.getCenter()) <= radius * radius);
    }

    /** The pack's wolves that are alive and loaded. */
    public List<Wolf> livePack(ServerLevel level) {
        List<Wolf> pack = new ArrayList<>();
        for (UUID id : wolves.keySet()) {
            if (level.getEntity(id) instanceof Wolf wolf && wolf.isAlive()) {
                pack.add(wolf);
            }
        }
        return pack;
    }

    /** The explorer, if loaded. */
    public Optional<ExplorerNpc> liveExplorer(ServerLevel level) {
        return explorer != null && level.getEntity(explorer) instanceof ExplorerNpc npc && npc.isAlive() ? Optional.of(npc) : Optional.empty();
    }

    private static List<ServerPlayer> players(ServerLevel level) {
        Collection<ServerPlayer> fake = testPlayers;
        if (fake == null) {
            return level.players();
        }
        List<ServerPlayer> all = new ArrayList<>(level.players());
        fake.stream().filter(player -> player.level() == level).forEach(all::add);
        return all;
    }

    private static ServerPlayer player(ServerLevel level, UUID id) {
        ServerPlayer player = level.getServer().getPlayerList().getPlayer(id);
        if (player == null && testPlayers != null) {
            player = testPlayers.stream().filter(fake -> fake.getUUID().equals(id)).findFirst().orElse(null);
        }
        return player;
    }

    private static boolean packWolf(Entity entity) {
        return entity instanceof Wolf && entity.getTags().contains(CampMobs.TRAIL_WOLF) && entity.level() instanceof ServerLevel;
    }

    /** A player's hit on a pack wolf: they take part, and the wolf goes for them and calls the wolves near it. */
    private static void onIncomingDamage(LivingIncomingDamageEvent event) {
        if (!packWolf(event.getEntity()) || !(event.getSource().getEntity() instanceof ServerPlayer player)) {
            return;
        }
        ServerLevel level = (ServerLevel) event.getEntity().level();
        ExplorerTrail data = get(level.getServer());
        Wolf wolf = (Wolf) event.getEntity();
        if (!data.wolves.containsKey(wolf.getUUID())) {
            return;
        }
        data.participants.add(player.getUUID());
        data.setDirty();
        if (wolf.getTarget() != player && prey(player)) {
            data.engage(level, wolf, player, CovadongaBalance.current().explorer());
        }
    }

    /** A pack wolf that goes for a player makes them a participant. */
    private static void onChangeTarget(LivingChangeTargetEvent event) {
        if (packWolf(event.getEntity()) && event.getNewAboutToBeSetTarget() instanceof ServerPlayer player) {
            ExplorerTrail data = get(player.server);
            if (data.wolves.containsKey(event.getEntity().getUUID())) {
                data.participants.add(player.getUUID());
                data.setDirty();
            }
        }
    }

    /** A player who kills a wolf of the pack without the explorer's quest starts it there and then. */
    private static void onDeath(LivingDeathEvent event) {
        if (packWolf(event.getEntity())) {
            ExplorerTrail data = get(((ServerLevel) event.getEntity().level()).getServer());
            if (data.wolves.remove(event.getEntity().getUUID()) != null) {
                data.setDirty();
                if (event.getSource().getEntity() instanceof ServerPlayer player) {
                    QuestService.startByDeed(player, QUEST);
                }
            }
        }
    }

    /**
     * A pack wolf of an earlier pack that was not loaded when its pack scattered or a new one came (it was lured far away) leaves
     * when it is loaded again, instead of standing there for good.
     */
    private static void onJoin(EntityJoinLevelEvent event) {
        if (event.getLevel() instanceof ServerLevel level && packWolf(event.getEntity())
                && !get(level.getServer()).wolves.containsKey(event.getEntity().getUUID())) {
            event.setCanceled(true);
        }
    }

    static ExplorerTrail load(CompoundTag tag, HolderLookup.Provider registries) {
        ExplorerTrail data = new ExplorerTrail();
        try {
            data.status = Status.valueOf(tag.getString("status").toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            data.status = Status.PENDING;
        }
        data.centre = NbtUtils.readBlockPos(tag, "centre").orElse(null);
        try {
            data.rotation = Rotation.valueOf(tag.getString("rotation").toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            data.rotation = Rotation.NONE;
        }
        data.explorer = tag.hasUUID("explorer") ? tag.getUUID("explorer") : null;
        for (Tag entry : tag.getList("wolves", Tag.TAG_COMPOUND)) {
            CompoundTag wolf = (CompoundTag) entry;
            if (wolf.hasUUID("id")) {
                data.wolves.put(wolf.getUUID("id"), Math.floorMod(wolf.getInt("spot"), ExplorerTrailSite.WOLF_SPOTS.size()));
            }
        }
        data.clearedAt = tag.contains("cleared_at") ? tag.getLong("cleared_at") : NONE;
        data.lastOccupied = tag.contains("last_occupied") ? tag.getLong("last_occupied") : -1;
        for (Tag id : tag.getList("participants", Tag.TAG_INT_ARRAY)) {
            data.participants.add(NbtUtils.loadUUID(id));
        }
        for (Tag id : tag.getList("pending", Tag.TAG_INT_ARRAY)) {
            data.pending.add(NbtUtils.loadUUID(id));
        }
        if (data.status == Status.PLACED && data.centre == null) {
            data.status = Status.PENDING;
        }
        return data;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        tag.putString("status", status.name().toLowerCase(Locale.ROOT));
        if (centre != null) {
            tag.put("centre", NbtUtils.writeBlockPos(centre));
        }
        tag.putString("rotation", rotation.name().toLowerCase(Locale.ROOT));
        if (explorer != null) {
            tag.putUUID("explorer", explorer);
        }
        ListTag pack = new ListTag();
        wolves.forEach((id, spot) -> {
            CompoundTag wolf = new CompoundTag();
            wolf.putUUID("id", id);
            wolf.putInt("spot", spot);
            pack.add(wolf);
        });
        tag.put("wolves", pack);
        tag.putLong("cleared_at", clearedAt);
        tag.putLong("last_occupied", lastOccupied);
        ListTag took = new ListTag();
        participants.forEach(id -> took.add(NbtUtils.createUUID(id)));
        tag.put("participants", took);
        ListTag waiting = new ListTag();
        pending.forEach(id -> waiting.add(NbtUtils.createUUID(id)));
        tag.put("pending", waiting);
        return tag;
    }

    /** For game tests: lets the trail see these fake players (null to stop). */
    public static void testPlayers(Collection<ServerPlayer> players) {
        testPlayers = players;
    }

    /** For game tests: a copy of the saved state read back, as after a restart. */
    public static ExplorerTrail roundTrip(MinecraftServer server) {
        return load(get(server).save(new CompoundTag(), server.registryAccess()), server.registryAccess());
    }

    /** For game tests: the state in words, for a failure message. */
    public String describe(ServerLevel level) {
        return "status " + status + ", loaded " + (centre != null && loaded(level)) + ", wolves " + wolves.size() + ", cleared at " + clearedAt
                + ", empty since " + emptySince + ", now " + level.getGameTime();
    }

    /** For game tests: pretends the last clear and the last visit were {@code ticks} ago. */
    public static void agePast(ServerLevel level, long ticks) {
        ExplorerTrail data = get(level.getServer());
        data.clearedAt = level.getGameTime() - ticks;
        data.lastOccupied = Math.min(data.lastOccupied, data.clearedAt);
        data.setDirty();
    }
}
