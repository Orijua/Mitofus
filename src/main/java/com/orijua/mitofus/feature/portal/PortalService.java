package com.orijua.mitofus.feature.portal;

import com.orijua.mitofus.Mitofus;
import com.orijua.mitofus.core.config.PortalBalance;
import com.orijua.mitofus.core.registry.ModBlocks;
import com.orijua.mitofus.feature.guide.RouteSteps;
import com.orijua.mitofus.feature.vrhelmet.VrHelmetService;
import com.orijua.mitofus.feature.world.MitofusWorld;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

import java.util.Collection;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;

/**
 * The portal to Mitofus (Mitofus-docs#1000): a closed arch of {@link #FRAME} blocks lit with a blaze rod, in the overworld or in
 * Mitofus. From the overworld it leads to Covadonga's own arch ({@link CovadongaArch}); from Mitofus, back to where the
 * player came in.
 */
public final class PortalService {
    /** What an arch may be built with. */
    public static final TagKey<Block> FRAME = TagKey.create(Registries.BLOCK, Mitofus.id("portal_frame"));

    private PortalService() {
    }

    public static void register(IEventBus gameBus) {
        gameBus.addListener(PortalService::onUseBlock);
    }

    private static void onUseBlock(PlayerInteractEvent.RightClickBlock event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || !event.getItemStack().is(Items.BLAZE_ROD)
                || !event.getLevel().getBlockState(event.getPos()).is(FRAME) || event.getFace() == null) {
            return;
        }
        Use used = use(player, event.getPos().relative(event.getFace()));
        used.message().ifPresent(key -> player.displayClientMessage(Component.translatable(key), true));
        if (used == Use.LIT) {
            event.getItemStack().consume(1, player);
            event.setCancellationResult(InteractionResult.SUCCESS);
            event.setCanceled(true);
        }
    }

    /** What using a blaze rod on an arch did. */
    public enum Use {
        LIT, NOT_CLOSED, WRONG_WORLD;

        Optional<String> message() {
            return this == LIT ? Optional.empty() : Optional.of("message.mitofus.portal." + name().toLowerCase(Locale.ROOT));
        }
    }

    /** Lights the arch whose opening has {@code inside}, if it is one and this world has a way to Mitofus. */
    public static Use use(ServerPlayer player, BlockPos inside) {
        ServerLevel level = player.serverLevel();
        if (level.dimension() != Level.OVERWORLD && !MitofusWorld.is(level)) {
            return Use.WRONG_WORLD;
        }
        if (!light(level, inside)) {
            return Use.NOT_CLOSED;
        }
        RouteSteps.done(player, RouteSteps.PORTAL);
        return Use.LIT;
    }

    /** Fills the opening around {@code inside} with light, whichever way the arch stands; false if it is not closed. */
    public static boolean light(ServerLevel level, BlockPos inside) {
        for (Direction.Axis axis : new Direction.Axis[]{Direction.Axis.X, Direction.Axis.Z}) {
            Optional<Set<ArchShape.Cell>> opening = ArchShape.opening(new ArchShape.Cell(0, 0), PortalBalance.current().maxOpeningBlocks(),
                    cell -> open(level.getBlockState(at(inside, axis, cell))), cell -> level.getBlockState(at(inside, axis, cell)).is(FRAME));
            if (opening.isPresent()) {
                fill(level, opening.get().stream().map(cell -> at(inside, axis, cell)).toList(), axis);
                level.playSound(null, inside, SoundEvents.FIRECHARGE_USE, SoundSource.BLOCKS, 0.8f, 0.7f);
                level.playSound(null, inside, SoundEvents.BEACON_ACTIVATE, SoundSource.BLOCKS, 1.0f, 0.8f);
                return true;
            }
        }
        return false;
    }

    /** The light goes in without telling its neighbours until all of it is there: half an opening would put itself out. */
    static void fill(ServerLevel level, Collection<BlockPos> opening, Direction.Axis axis) {
        BlockState light = ModBlocks.PORTAL.get().defaultBlockState().setValue(PortalBlock.AXIS, axis);
        opening.forEach(pos -> level.setBlock(pos, light, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE));
    }

    private static boolean open(BlockState state) {
        return state.isAir() || state.is(BlockTags.FIRE);
    }

    static BlockPos at(BlockPos origin, Direction.Axis axis, ArchShape.Cell cell) {
        return axis == Direction.Axis.X ? origin.offset(cell.across(), cell.up(), 0) : origin.offset(0, cell.up(), cell.across());
    }

    /** The player stood in the light long enough. */
    static void cross(ServerPlayer player) {
        boolean crossed = MitofusWorld.is(player.level()) ? VrHelmetService.disconnect(player, VrHelmetService.Reason.PORTAL)
                : player.level().dimension() == Level.OVERWORLD && VrHelmetService.connectByPortal(player);
        if (!crossed) {
            player.displayClientMessage(Component.translatable("message.mitofus.portal.nowhere"), true);
        }
    }
}
