package com.orijua.mitofus.feature.npc;

import com.orijua.mitofus.core.config.CovadongaBalance;
import com.orijua.mitofus.feature.board.BoardState;
import com.orijua.mitofus.feature.board.BoardVillages;
import com.orijua.mitofus.feature.board.CommissionBoards;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;

import java.util.Optional;

/**
 * The chief brings the commissions to a board put back up (#426): while no board stood he held them; now he walks to the
 * new board, stands at it with his arm raised for {@link CovadongaBalance.Posting#animationSeconds}, the players near it
 * hear one line, and the board offers the commissions. It uses the walk's stuck recovery; if he would skip the board he gives
 * up on that board generation and goes home, and the board's fallback ({@link CommissionBoards#postIfOverdue}) posts them in
 * time anyway. It never starts during a welcome walk, and stops if the board is destroyed or replaced (a new generation) or
 * the fallback has already posted them.
 */
public final class ChiefPosting {
    private static final double REACHED = 2.0;
    /** Players this close to the board hear that the commissions are up. */
    private static final double HEARD = 16.0;
    private static final int SWING_EVERY = 8;

    private final BlockPos board;
    /** The board generation he posts for: a board destroyed or replaced since then ends this posting. */
    private final int generation;
    private final ChiefWalk.Progress progress = new ChiefWalk.Progress();
    private BlockPos alternative;
    private int pathCooldown;
    private int postingLeft = -1;

    private ChiefPosting(BlockPos board, int generation) {
        this.board = board;
        this.generation = generation;
    }

    /**
     * The board of the chief's own village waiting for its commissions, unless it is the generation he gave up on. His village
     * is found with the same rule as the board's ({@link BoardVillages}).
     */
    static Optional<ChiefPosting> wanted(VillageChiefNpc chief, int gaveUpGeneration) {
        ServerLevel level = (ServerLevel) chief.level();
        if (CommissionBoards.state(level.getServer()) != BoardState.WAITING) {
            return Optional.empty();
        }
        int generation = CommissionBoards.generation(level.getServer());
        if (generation == gaveUpGeneration || !BoardVillages.inside(level, BoardVillages.COVADONGA, chief.home())) {
            return Optional.empty();
        }
        return CommissionBoards.board(level.getServer())
                .filter(at -> at.dimension() == level.dimension())
                .map(at -> new ChiefPosting(at.pos(), generation));
    }

    /**
     * Sends {@code chief} to post at {@code board} now (tests, whose boards are not in a village); false while he is on a walk
     * or already posting.
     */
    public static boolean start(VillageChiefNpc chief, BlockPos board) {
        if (chief.walk() != null || chief.isPosting()) {
            return false;
        }
        chief.setPosting(new ChiefPosting(board.immutable(), CommissionBoards.generation(chief.level().getServer())));
        return true;
    }

    BlockPos board() {
        return board;
    }

    int generation() {
        return generation;
    }

    /** One tick; false when it is over (posted, given up, or the board no longer waits). */
    boolean tick(VillageChiefNpc chief) {
        ServerLevel level = (ServerLevel) chief.level();
        if (CommissionBoards.state(level.getServer()) != BoardState.WAITING || CommissionBoards.generation(level.getServer()) != generation
                || !CommissionBoards.board(level.getServer()).map(GlobalPos::pos).filter(board::equals).isPresent()) {
            chief.getNavigation().stop();
            return false;
        }
        CovadongaBalance balance = CovadongaBalance.current();
        if (postingLeft >= 0) {
            chief.getLookControl().setLookAt(board.getX() + 0.5, board.getY() + 1.0, board.getZ() + 0.5);
            if (postingLeft % SWING_EVERY == 0) {
                chief.swing(InteractionHand.MAIN_HAND);
            }
            if (postingLeft-- == 0) {
                CommissionBoards.post(level.getServer());
                for (ServerPlayer player : level.players()) {
                    if (player.blockPosition().closerThan(board, HEARD)) {
                        player.sendSystemMessage(Component.translatable("message.mitofus.chief_walk.line", chief.getDisplayName(),
                                Component.translatable("message.mitofus.chief_walk.posted")));
                    }
                }
                return false;
            }
            return true;
        }
        BlockPos target = alternative != null ? alternative : board;
        if (chief.blockPosition().closerToCenterThan(target.getCenter(), REACHED)
                || chief.blockPosition().closerToCenterThan(board.getCenter(), REACHED)) {
            chief.getNavigation().stop();
            postingLeft = balance.posting().animationTicks();
            return true;
        }
        switch (balance.stuck().step(progress.tick(chief, board))) {
            case RECALCULATE -> {
                chief.getNavigation().stop();
                ChiefWalk.moveTo(chief, target, balance);
            }
            case ALTERNATIVE -> {
                alternative = ChiefWalk.nearby(chief, board);
                if (alternative != null) {
                    ChiefWalk.moveTo(chief, alternative, balance);
                }
            }
            case SKIP -> {
                // He cannot reach the board: he goes home and the fallback posts the commissions.
                chief.getNavigation().stop();
                return false;
            }
            case NONE -> {
            }
        }
        if (pathCooldown > 0) {
            pathCooldown--;
        } else if (chief.getNavigation().isDone()) {
            pathCooldown = 20;
            ChiefWalk.moveTo(chief, target, balance);
        }
        return true;
    }

    /** Whether he got to the board and is posting. */
    boolean posting() {
        return postingLeft >= 0;
    }
}
