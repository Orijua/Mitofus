package com.orijua.mitofus.feature.portal;

import com.orijua.mitofus.core.config.PortalBalance;
import com.orijua.mitofus.core.registry.ModBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

import java.util.Optional;
import java.util.Set;

/** Lets the light be drawn as one sheet: each block knows its place in the opening. Nothing is saved. */
public class PortalBlockEntity extends BlockEntity {
    /** The opening's bounds around this block, in blocks from it: across the arch and up. */
    public record Sheet(int left, int right, int bottom, int top) {
        public int width() {
            return right - left + 1;
        }

        public int height() {
            return top - bottom + 1;
        }
    }

    private static final int REFRESH_TICKS = 20;
    private Sheet sheet = new Sheet(0, 0, 0, 0);
    private long refreshAt = Long.MIN_VALUE;

    public PortalBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.PORTAL.get(), pos, state);
    }

    /** For the renderer; looked up again once a second, as the arch may have grown or be half loaded. */
    public Sheet sheet() {
        if (level != null && level.getGameTime() >= refreshAt) {
            refreshAt = level.getGameTime() + REFRESH_TICKS;
            Direction.Axis axis = getBlockState().getValue(PortalBlock.AXIS);
            Optional<Set<ArchShape.Cell>> cells = ArchShape.opening(new ArchShape.Cell(0, 0), PortalBalance.MAX_OPENING,
                    cell -> level.getBlockState(PortalService.at(worldPosition, axis, cell)).is(getBlockState().getBlock()), cell -> true);
            cells.ifPresent(found -> sheet = new Sheet(
                    found.stream().mapToInt(ArchShape.Cell::across).min().orElse(0), found.stream().mapToInt(ArchShape.Cell::across).max().orElse(0),
                    found.stream().mapToInt(ArchShape.Cell::up).min().orElse(0), found.stream().mapToInt(ArchShape.Cell::up).max().orElse(0)));
        }
        return sheet;
    }
}
