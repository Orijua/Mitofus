package com.orijua.mitofus.feature.smithing;

import java.util.List;

/**
 * The anvil recipe book's counting, without Minecraft classes: how much of a recipe is in the anvil, how much the player
 * carries and how much is missing. Every unit counts once, for the material or for the handle, never for both.
 */
public final class AnvilBookRules {
    private AnvilBookRules() {
    }

    /**
     * All the units of one item that can share a stack (same item, same components), wherever they are.
     *
     * @param material whether the recipe takes it as its material
     * @param handle   whether the recipe takes it as its handle
     * @param maxStack how many fit in one slot
     * @param top      units in the anvil's upper slot
     * @param bottom   units in the anvil's lower slot
     * @param carried  units in the inventory and the hotbar
     */
    public record Variant(boolean material, boolean handle, int maxStack, int top, int bottom, int carried) {
    }

    /**
     * What one slot of the anvil needs and has.
     *
     * @param variant index of the variant it is counted with, -1 when there is none
     * @param placed  units in that slot
     * @param carried units of it anywhere else the book counts
     */
    public record Amount(int variant, int needed, int placed, int carried, int missing) {
    }

    public record Amounts(Amount material, Amount handle) {
        public boolean complete() {
            return missing() == 0;
        }

        private int missing() {
            return material.missing() + handle.missing();
        }

        private int placed() {
            return Math.min(material.placed(), material.needed()) + Math.min(handle.placed(), handle.needed());
        }
    }

    /** Whether a recipe suits a player: the lowest level its result may ask for is within theirs. */
    public static boolean suits(int playerLevel, int lowestLevel) {
        return lowestLevel <= playerLevel;
    }

    /**
     * The best way to make one piece: the one that misses the fewest units and, among those, the one with the most already
     * in the anvil. The material must be a single stack, so different variants are never added up.
     */
    public static Amounts allocate(List<Variant> variants, int materialCount, boolean needsHandle) {
        Amounts best = amounts(variants, -1, -1, materialCount, needsHandle);
        for (int material = -1; material < variants.size(); material++) {
            if (material >= 0 && !variants.get(material).material()) {
                continue;
            }
            for (int handle = -1; handle < (needsHandle ? variants.size() : 0); handle++) {
                if (handle >= 0 && !variants.get(handle).handle()) {
                    continue;
                }
                Amounts option = amounts(variants, material, handle, materialCount, needsHandle);
                if (option.missing() < best.missing() || option.missing() == best.missing() && option.placed() > best.placed()) {
                    best = option;
                }
            }
        }
        return best;
    }

    private static Amounts amounts(List<Variant> variants, int material, int handle, int materialCount, boolean needsHandle) {
        int handleCount = needsHandle ? 1 : 0;
        if (material >= 0 && material == handle) {
            return shared(variants.get(material), material, materialCount);
        }
        Amount forMaterial = new Amount(-1, materialCount, 0, 0, materialCount);
        if (material >= 0) {
            Variant units = variants.get(material);
            forMaterial = amount(material, materialCount, units.maxStack(), units.top(), units.bottom() + units.carried());
        }
        Amount forHandle = new Amount(-1, handleCount, 0, 0, handleCount);
        if (handle >= 0) {
            Variant units = variants.get(handle);
            forHandle = amount(handle, handleCount, units.maxStack(), units.bottom(), units.top() + units.carried());
        }
        return new Amounts(forMaterial, forHandle);
    }

    /** The same item is material and handle: one unit is set apart for the handle, once the material has enough. */
    private static Amounts shared(Variant units, int variant, int materialCount) {
        int handlePlaced = Math.min(1, units.bottom());
        int handleCarried = 0;
        int materialPlaced = units.top();
        int loose = units.carried() + units.bottom() - handlePlaced;
        if (handlePlaced == 0 && materialPlaced + loose > Math.min(materialCount, units.maxStack())) {
            handleCarried = 1;
            if (loose > 0) {
                loose--;
            } else {
                materialPlaced--;
            }
        }
        return new Amounts(amount(variant, materialCount, units.maxStack(), materialPlaced, loose),
                amount(variant, 1, units.maxStack(), handlePlaced, handleCarried));
    }

    private static Amount amount(int variant, int needed, int maxStack, int placed, int carried) {
        return new Amount(variant, needed, placed, carried, Math.max(0, needed - Math.min(placed + carried, maxStack)));
    }
}
