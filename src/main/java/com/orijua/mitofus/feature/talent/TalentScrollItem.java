package com.orijua.mitofus.feature.talent;

import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Right-click to choose one equipped branch and get its bought talents back as free points. The scroll is consumed only when a
 * confirmed choice refunds points; cancelling, or a branch with nothing bought, costs nothing. Dormant branches are not offered,
 * and attribute points are not touched (see the respec scroll).
 */
public class TalentScrollItem extends Item {
    /** The open chooser of each player: the token it was opened with and the hand holding the scroll. One use, then it is gone. */
    private record Pending(int token, InteractionHand hand) {
    }

    private static final Map<UUID, Pending> PENDING = new ConcurrentHashMap<>();
    private static int nextToken = 1;

    public TalentScrollItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (player instanceof ServerPlayer serverPlayer) {
            if (open(serverPlayer, hand).isEmpty()) {
                return InteractionResultHolder.fail(stack);
            }
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }

    /**
     * Opens the chooser for the scroll in {@code hand}: a new token replaces any earlier one. @return the token, or empty (and the
     * player is told) when no equipped branch has anything to refund.
     */
    public static Optional<Integer> open(ServerPlayer player, InteractionHand hand) {
        List<TalentService.BranchRefund> branches = TalentService.branchRefunds(player);
        if (branches.stream().noneMatch(branch -> branch.points() > 0)) {
            PENDING.remove(player.getUUID());
            player.displayClientMessage(Component.translatable("message.mitofus.talent_scroll_nothing"), true);
            return Optional.empty();
        }
        int token = newToken();
        PENDING.put(player.getUUID(), new Pending(token, hand));
        PacketDistributor.sendToPlayer(player, new TalentScrollChoicesPayload(token,
                branches.stream().map(TalentService.BranchRefund::branch).toList(),
                branches.stream().map(TalentService.BranchRefund::points).toList()));
        return Optional.of(token);
    }

    private static synchronized int newToken() {
        return nextToken++;
    }

    /**
     * The confirmed choice of the chooser opened with {@code token}. Checked again here, whatever the window showed: the token must be
     * the player's latest one (it works once), the same hand must still hold a Talent Scroll, and {@code branch} must still be
     * equipped with points to refund. Only then is that branch refunded and one scroll consumed (not in Creative).
     * @return the talent points refunded; 0 means nothing changed and nothing was spent
     */
    public static int confirm(ServerPlayer player, int token, ResourceLocation branch) {
        Pending pending = PENDING.get(player.getUUID());
        if (pending == null || pending.token() != token || !PENDING.remove(player.getUUID(), pending)) {
            return 0;
        }
        ItemStack stack = player.getItemInHand(pending.hand());
        if (!(stack.getItem() instanceof TalentScrollItem)) {
            player.displayClientMessage(Component.translatable("message.mitofus.talent_scroll_missing"), true);
            return 0;
        }
        int refunded = TalentService.refundBranch(player, branch);
        if (refunded <= 0) {
            player.displayClientMessage(Component.translatable("message.mitofus.talent_scroll_branch_nothing"), true);
            return 0;
        }
        stack.consume(1, player);
        player.displayClientMessage(Component.translatable("message.mitofus.talent_scroll_done", refunded), true);
        player.level().playSound(null, player.blockPosition(), SoundEvents.BOOK_PAGE_TURN, SoundSource.PLAYERS, 1.0f, 1.0f);
        return refunded;
    }
}
