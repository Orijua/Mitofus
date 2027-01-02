package com.orijua.mitofus.feature.bag;

import net.minecraft.world.item.DyeColor;

import java.util.List;
import java.util.UUID;

/** What a bag's preview was read from. The tooltip is made again every frame, and the items are only read again when this changes. */
public record BagPreviewKey(UUID owner, DyeColor color, int rows, List<MaterialsBag.Entry> entries) {
    /** The entries are compared as an object: every change and every sync from the server brings a new list. */
    public boolean matches(UUID owner, DyeColor color, int rows, List<MaterialsBag.Entry> entries) {
        return this.owner.equals(owner) && this.color == color && this.rows == rows && this.entries == entries;
    }
}
