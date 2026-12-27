package com.orijua.mitofus.feature.world;

import com.orijua.mitofus.Mitofus;
import com.orijua.mitofus.core.config.CovadongaBalance;
import com.orijua.mitofus.feature.board.CommissionBoardBlock;
import com.orijua.mitofus.feature.board.CommissionBoards;
import net.minecraft.commands.arguments.blocks.BlockStateParser;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.decoration.ItemFrame;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.SignBlockEntity;
import net.minecraft.world.level.block.entity.SignText;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.level.levelgen.structure.PoolElementStructurePiece;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;

/**
 * What Covadonga's square and buildings get for the welcome (#426): the commission board, a sign at each workshop and one on
 * the square, the tailor's corner by the market stall and the fisher's rack by the well. They are not in the templates:
 * the same code puts them up in every world, new or created before this change, once, the first time a player in Mitofus
 * comes near the landing spot ({@link CovadongaBalance#fixtureRadiusBlocks}). That is recorded with the board
 * ({@link CommissionBoards#settled}).
 * <p>
 * Nothing is ever overwritten: a thing goes up only where every block it needs is air with ground under it (a sign on a
 * wall: air with the wall behind it). The board tries
 * its spots on the square in order; a sign or a corner that has no room is skipped and logged. With no board at all, the
 * board's commissions stay with the chief.
 */
public final class CovadongaFixtures {
    /** One block of a fixture, in its piece's template coordinates; {@code sign} is a translation key for a sign's text. */
    public record Part(BlockPos local, String block, Optional<String> sign) {
        static Part of(int x, int y, int z, String block) {
            return of(new BlockPos(x, y, z), block);
        }

        static Part of(BlockPos local, String block) {
            return new Part(local, block, Optional.empty());
        }

        static Part sign(int x, int z, int rotation, String key) {
            return new Part(new BlockPos(x, 1, z), "minecraft:spruce_sign[rotation=" + rotation + "]", Optional.of(key));
        }

        /** A sign hung on the south face of the block at (x, y, z - 1): the front wall of a building that looks south. */
        static Part wallSign(int x, int y, int z, String key) {
            return new Part(new BlockPos(x, y, z), WALL_SIGN, Optional.of(key));
        }

        /** Hangs on a wall instead of standing on the ground. */
        boolean onWall() {
            return block.equals(WALL_SIGN);
        }
    }

    /** An item frame hung once its fixture is up, on the side {@code facing} of the block next to {@code local}. */
    public record Frame(BlockPos local, Direction facing, String item) {
    }

    /** Something to put up on a piece: the ways it can stand, tried in order, and the frames that go with it. */
    public record Fixture(String name, String template, List<List<Part>> candidates, List<Frame> frames) {
        static Fixture of(String name, String template, List<Part> parts) {
            return new Fixture(name, template, List.of(parts), List.of());
        }
    }

    public static final String BOARD = "board";
    /** The board stands on the square's east side near the landing spot, looking west; then the other free corners. */
    private static final String BOARD_BLOCK = Mitofus.MODID + ":commission_board";

    private static final String WALL_SIGN = "minecraft:spruce_wall_sign[facing=south]";

    /** Sign text keys, one line each. */
    private static final String SIGN = "sign.mitofus.covadonga.";

    /**
     * Every fixture. The square's sign stands on the ground, facing out (south in the template: rotation 8); a workshop's sign
     * hangs on the building's own front wall beside its door (the mine's on a prop of its mouth, the stall's on a front post).
     */
    public static List<Fixture> all() {
        return List.of(
                new Fixture(BOARD, Covadonga.PLAZA, List.of(
                        board(13, 4, Direction.WEST),
                        board(13, 10, Direction.WEST),
                        board(9, 12, Direction.NORTH),
                        board(5, 2, Direction.SOUTH)), List.of()),
                // The square's sign, by the street's mouth, pointing the way to every workshop.
                new Fixture("square_sign", Covadonga.PLAZA, List.of(List.of(Part.sign(9, 13, 8, SIGN + "square")),
                        List.of(Part.sign(5, 13, 8, SIGN + "square"))), List.of()),
                wallSigns("smithy_sign", Covadonga.SMITHY, 3, 7, 1, "smithy"),
                wallSigns("tavern_sign", Covadonga.TAVERN, 4, 9, 1, "tavern"),
                wallSigns("mine_sign", Covadonga.MINE, 5, 9, 2, "mine"),
                wallSigns("stall_sign", Covadonga.STALL, 2, 3, 2, "stall"),
                wallSigns("hermitage_sign", Covadonga.HERMITAGE, 4, 10, 1, "hermitage"),
                // The tailor's corner under the stall's awning: a loom, a dye barrel and a bolt of wool.
                Fixture.of("tailor_corner", Covadonga.STALL, List.of(
                        Part.of(3, 1, 1, "minecraft:loom[facing=south]"),
                        Part.of(1, 1, 1, "minecraft:barrel[facing=up]"),
                        Part.of(1, 1, 2, "minecraft:white_wool"))),
                // The fisher's rack in the square's north-west corner: a barrel, a drying rack, a rod and the day's catch.
                new Fixture("fisher_rack", Covadonga.PLAZA, List.of(List.of(
                        Part.of(1, 1, 4, "minecraft:barrel[facing=up]"),
                        Part.of(2, 1, 4, "minecraft:spruce_fence"),
                        Part.of(2, 2, 4, "minecraft:spruce_trapdoor[half=top,facing=south]"),
                        Part.of(2, 1, 3, "minecraft:dried_kelp_block"))),
                        List.of(new Frame(new BlockPos(1, 1, 4), Direction.NORTH, "minecraft:fishing_rod"),
                                new Frame(new BlockPos(1, 1, 4), Direction.WEST, "minecraft:cod"))));
    }

    /**
     * The six blocks of the 3x2 board standing on the square with its lower centre block at ({@code x}, 1, {@code z}),
     * facing {@code facing}; the lower centre block first (the board's own place).
     */
    private static List<Part> board(int x, int z, Direction facing) {
        BlockPos anchor = new BlockPos(x, 1, z);
        List<Part> parts = new ArrayList<>();
        for (DoubleBlockHalf half : new DoubleBlockHalf[]{DoubleBlockHalf.LOWER, DoubleBlockHalf.UPPER}) {
            for (CommissionBoardBlock.Column column : new CommissionBoardBlock.Column[]{CommissionBoardBlock.Column.CENTER,
                    CommissionBoardBlock.Column.LEFT, CommissionBoardBlock.Column.RIGHT}) {
                parts.add(Part.of(column.at(anchor, facing, half), BOARD_BLOCK + "[facing="
                        + facing.getSerializedName() + ",column=" + column.getSerializedName() + ",half=" + half.getSerializedName() + "]"));
            }
        }
        return parts;
    }

    /**
     * A sign on the front wall (at {@code wallZ}) {@code side} blocks left of the door at {@code doorX}, else right of it; at eye
     * height, else one lower.
     */
    private static Fixture wallSigns(String name, String template, int doorX, int wallZ, int side, String key) {
        List<List<Part>> candidates = new ArrayList<>();
        for (int y : new int[]{2, 1}) {
            for (int dx : new int[]{-side, side}) {
                candidates.add(List.of(Part.wallSign(doorX + dx, y, wallZ + 1, SIGN + key)));
            }
        }
        return new Fixture(name, template, candidates, List.of());
    }

    private CovadongaFixtures() {
    }

    public static void register(IEventBus gameBus) {
        gameBus.addListener(CovadongaFixtures::onPlayerTick);
    }

    /** Once a second per player, until it has run: a player in Mitofus near the landing spot puts the fixtures up. */
    private static void onPlayerTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || player.tickCount % 20 != 0 || !MitofusWorld.is(player.level())) {
            return;
        }
        ServerLevel level = player.serverLevel();
        Optional<BlockPos> landing = WorldSites.landingFor(level.getSeed());
        double radius = CovadongaBalance.current().fixtureRadiusBlocks();
        if (landing.isEmpty() || player.blockPosition().distSqr(landing.get()) > radius * radius) {
            return;
        }
        boolean settled = CommissionBoards.settled(level.getServer());
        village(level, landing.get()).ifPresent(start -> {
            if (settled) {
                upgradeOldBoard(level, start);
            } else if (putUp(level, start)) {
                CommissionBoards.markSettled(level.getServer());
            }
        });
    }

    /** Covadonga's structure around {@code pos}, if it is there. */
    public static Optional<StructureStart> village(ServerLevel level, BlockPos pos) {
        Structure structure = level.registryAccess().registryOrThrow(Registries.STRUCTURE).get(Covadonga.STRUCTURE);
        if (structure == null) {
            return Optional.empty();
        }
        StructureStart start = level.structureManager().getStructureAt(pos, structure);
        return start.isValid() ? Optional.of(start) : Optional.empty();
    }

    /**
     * Puts every fixture up on its piece of {@code start}; false (and nothing done) while a piece it needs is not loaded yet.
     * The first piece of each template takes the fixture (there is one square, one stall and so on).
     */
    public static boolean putUp(ServerLevel level, StructureStart start) {
        for (StructurePiece piece : start.getPieces()) {
            if (!level.isLoaded(piece.getBoundingBox().getCenter())) {
                return false;
            }
        }
        List<String> done = new ArrayList<>();
        for (StructurePiece piece : start.getPieces()) {
            if (!(piece instanceof PoolElementStructurePiece pool)) {
                continue;
            }
            Optional<String> template = PoolPieces.templateOf(piece).map(ResourceLocation::getPath);
            if (template.isEmpty() || done.contains(template.get())) {
                continue;
            }
            done.add(template.get());
            putUp(level, template.get(), pool.getPosition(), pool.getRotation());
        }
        return true;
    }

    /** Puts up the fixtures of {@code template} on a piece placed at {@code origin} with {@code rotation}. */
    public static void putUp(ServerLevel level, String template, BlockPos origin, Rotation rotation) {
        for (Fixture fixture : all()) {
            if (fixture.template().equals(template)) {
                Optional<BlockPos> at = putUp(level, fixture, origin, rotation);
                if (at.isEmpty()) {
                    Mitofus.LOGGER.info("Covadonga: no free room for the {} on the {}; skipped", fixture.name(), template);
                } else if (fixture.name().equals(BOARD)) {
                    CommissionBoards.record(level, at.get());
                }
            }
        }
    }

    /** Puts up the first way of {@code fixture} that fits; where its first block went, or empty if none fits. */
    public static Optional<BlockPos> putUp(ServerLevel level, Fixture fixture, BlockPos origin, Rotation rotation) {
        // Already up (from an earlier run): leave it as it is.
        for (List<Part> parts : fixture.candidates()) {
            BlockPos first = world(parts.getFirst().local(), origin, rotation);
            if (level.getBlockState(first).is(state(level, parts.getFirst().block()).getBlock())) {
                return Optional.of(first);
            }
        }
        return firstFit(level, fixture, origin, rotation, null).map(parts -> place(level, fixture, parts, origin, rotation));
    }

    /** The first way of {@code fixture} that fits, taking {@code freed} as air. */
    private static Optional<List<Part>> firstFit(ServerLevel level, Fixture fixture, BlockPos origin, Rotation rotation, BlockPos freed) {
        return fixture.candidates().stream().filter(parts -> fits(level, parts, origin, rotation, freed)).findFirst();
    }

    /** Puts {@code parts} of {@code fixture} up, with its frames; where its first block went. */
    private static BlockPos place(ServerLevel level, Fixture fixture, List<Part> parts, BlockPos origin, Rotation rotation) {
        for (Part part : parts) {
            BlockPos pos = world(part.local(), origin, rotation);
            level.setBlock(pos, state(level, part.block()).rotate(rotation), Block.UPDATE_ALL);
            part.sign().ifPresent(key -> writeSign(level, pos, key));
        }
        for (Frame frame : fixture.frames()) {
            hang(level, frame, origin, rotation);
        }
        return world(parts.getFirst().local(), origin, rotation);
    }

    /**
     * A board of the first batches (one block) is replaced by the 3x2 board the next time a player comes near: the new board
     * goes on the first free spot of the square, taking the old block's place as free, and the old block is removed only then.
     * With no room, the old block is removed and the board is recorded as gone, so the chief keeps the commissions until a
     * board is placed by hand. Nothing else is ever overwritten.
     */
    static void upgradeOldBoard(ServerLevel level, StructureStart start) {
        Fixture board = all().getFirst();
        for (StructurePiece piece : start.getPieces()) {
            if (piece instanceof PoolElementStructurePiece pool
                    && PoolPieces.templateOf(piece).map(ResourceLocation::getPath).filter(board.template()::equals).isPresent()) {
                if (level.isLoaded(piece.getBoundingBox().getCenter())) {
                    upgradeOldBoard(level, pool.getPosition(), pool.getRotation());
                }
                return;
            }
        }
    }

    /** The same, on a square placed at {@code origin} with {@code rotation}. */
    public static void upgradeOldBoard(ServerLevel level, BlockPos origin, Rotation rotation) {
        Optional<BlockPos> recorded = CommissionBoards.board(level.getServer())
                .filter(at -> at.dimension() == level.dimension()).map(GlobalPos::pos);
        if (recorded.isEmpty() || !level.isLoaded(recorded.get()) || CommissionBoardBlock.whole(level, recorded.get())) {
            return;
        }
        BlockPos old = recorded.get();
        Fixture board = all().getFirst();
        Optional<List<Part>> parts = firstFit(level, board, origin, rotation, old);
        level.setBlock(old, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL | Block.UPDATE_SUPPRESS_DROPS);
        if (parts.isPresent()) {
            CommissionBoards.record(level, place(level, board, parts.get(), origin, rotation));
            Mitofus.LOGGER.info("Covadonga: the commission board was replaced by the 3x2 board");
        } else {
            Mitofus.LOGGER.info("Covadonga: no free room for the 3x2 commission board; the old board was taken down");
        }
    }

    /**
     * Every block is air; a wall sign has a wall to hang on; every other block with no other part under it stands on
     * {@link #ground}.
     */
    static boolean fits(ServerLevel level, List<Part> parts, BlockPos origin, Rotation rotation) {
        return fits(level, parts, origin, rotation, null);
    }

    /** As {@link #fits(ServerLevel, List, BlockPos, Rotation)}, taking {@code freed} (a block about to go) as air. */
    static boolean fits(ServerLevel level, List<Part> parts, BlockPos origin, Rotation rotation, BlockPos freed) {
        for (Part part : parts) {
            BlockPos pos = world(part.local(), origin, rotation);
            if (!pos.equals(freed) && !level.getBlockState(pos).isAir()) {
                return false;
            }
            if (part.onWall()) {
                if (!state(level, part.block()).rotate(rotation).canSurvive(level, pos)) {
                    return false;
                }
                continue;
            }
            boolean onPart = parts.stream().anyMatch(other -> other.local().equals(part.local().below()));
            if (!onPart && !ground(level, pos.below())) {
                return false;
            }
        }
        return true;
    }

    /** Something to stand on: a block with a body and no water, so a path or a slab counts and grass or a pool does not. */
    private static boolean ground(ServerLevel level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        return !state.getCollisionShape(level, pos).isEmpty() && state.getFluidState().isEmpty();
    }

    /** A template position on a piece placed at {@code origin} with {@code rotation}, as jigsaw pieces are placed. */
    public static BlockPos world(BlockPos local, BlockPos origin, Rotation rotation) {
        return StructureTemplate.transform(local, Mirror.NONE, rotation, BlockPos.ZERO).offset(origin);
    }

    private static BlockState state(ServerLevel level, String block) {
        try {
            return BlockStateParser.parseForBlock(level.holderLookup(Registries.BLOCK), block, false).blockState();
        } catch (com.mojang.brigadier.exceptions.CommandSyntaxException e) {
            throw new IllegalStateException("bad fixture block " + block, e);
        }
    }

    private static void writeSign(ServerLevel level, BlockPos pos, String key) {
        if (level.getBlockEntity(pos) instanceof SignBlockEntity sign) {
            SignText text = new SignText().setMessage(1, Component.translatable(key)).setMessage(2, Component.translatable(key + ".line2"));
            sign.setText(text, true);
            sign.setWaxed(true);
            sign.setChanged();
            level.sendBlockUpdated(pos, sign.getBlockState(), sign.getBlockState(), Block.UPDATE_ALL);
        }
    }

    private static void hang(ServerLevel level, Frame frame, BlockPos origin, Rotation rotation) {
        Direction facing = rotation.rotate(frame.facing());
        BlockPos pos = world(frame.local(), origin, rotation).relative(facing);
        if (!level.getBlockState(pos).isAir()) {
            return;
        }
        ItemFrame entity = new ItemFrame(level, pos, facing);
        entity.setItem(new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.parse(frame.item()))), false);
        if (entity.survives()) {
            level.addFreshEntity(entity);
        }
    }

    /** The stops of the chief's walk (see npc.ChiefWalk): a job and where to stand, in walking order. */
    public record Stop(String key, BlockPos pos) {
    }

    /** Where each stop stands in its piece's template: the job, the template and the spot in front of its workplace. */
    private record StopSpot(String key, String template, BlockPos local) {
    }

    private static final List<StopSpot> STOPS = List.of(
            new StopSpot("blacksmith", Covadonga.SMITHY, new BlockPos(3, 1, 8)),
            new StopSpot("woodcutter", Covadonga.PLAZA, new BlockPos(3, 1, 12)),
            new StopSpot("fisher", Covadonga.PLAZA, new BlockPos(3, 1, 5)),
            new StopSpot("tailor", Covadonga.STALL, new BlockPos(2, 1, 5)),
            new StopSpot("farmer", Covadonga.VEGETABLE_GARDEN, new BlockPos(3, 1, 8)));

    /** The stops of the five jobs with a workplace here, in walking order. */
    public static final List<String> JOB_STOPS = STOPS.stream().map(StopSpot::key).toList();

    /**
     * The walk through {@code start}: the board first (where it stands, if it does), then a stop for each of the five
     * jobs, at the piece of its template nearest the square. A job whose piece is missing is left out.
     */
    public static List<Stop> route(StructureStart start, Optional<BlockPos> board) {
        List<Stop> stops = new ArrayList<>();
        board.ifPresent(pos -> stops.add(new Stop(BOARD, pos)));
        BlockPos square = start.getPieces().getFirst().getBoundingBox().getCenter();
        for (StopSpot spot : STOPS) {
            start.getPieces().stream()
                    .filter(piece -> piece instanceof PoolElementStructurePiece)
                    .filter(piece -> PoolPieces.templateOf(piece).map(ResourceLocation::getPath).filter(spot.template()::equals).isPresent())
                    .min(Comparator.comparingDouble(piece -> piece.getBoundingBox().getCenter().distSqr(square)))
                    .map(piece -> (PoolElementStructurePiece) piece)
                    .ifPresent(piece -> stops.add(new Stop(spot.key(), world(spot.local(), piece.getPosition(), piece.getRotation()))));
        }
        return stops;
    }
}
