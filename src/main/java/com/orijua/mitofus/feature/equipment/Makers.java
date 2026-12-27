package com.orijua.mitofus.feature.equipment;

import com.orijua.mitofus.Mitofus;
import com.orijua.mitofus.core.registry.Definitions;
import com.orijua.mitofus.core.registry.ModDataComponents;
import com.orijua.mitofus.core.registry.ModDatapackRegistries;
import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.event.GrindstoneEvent;

import java.util.List;
import java.util.Optional;

/**
 * The maker of an ordinary bow or iron sword (who, in {@link MakerDefinition}): independent of its rating and of how it was obtained.
 * The trait is written on the piece when it is signed, so it stays with that piece even if the maker's numbers change later.
 */
public final class Makers {
    public static final ResourceLocation FERRAN = Mitofus.id("ferran");
    /** Nobody known: a name for the tooltip and no trait. */
    public static final ResourceLocation COMMON_SMITH = Mitofus.id("common_smith");

    private Makers() {
    }

    /** The weapons a maker can sign. */
    static boolean canSign(ItemStack stack) {
        return BowRarity.appliesTo(stack) || SwordRarity.appliesTo(stack);
    }

    /**
     * Signs {@code stack} as made by {@code maker} and gives it the maker's trait. Returns whether it did: only a weapon
     * that {@link #canSign} and nobody has signed yet can be, and the maker must exist in the data.
     */
    public static boolean sign(Level level, ItemStack stack, ResourceLocation maker) {
        if (!canSign(stack) || stack.has(ModDataComponents.MAKER)) {
            return false;
        }
        Optional<MakerDefinition> definition = Definitions.get(level, ModDatapackRegistries.MAKER, maker);
        definition.ifPresent(d -> {
            stack.set(ModDataComponents.MAKER, maker);
            stack.set(DataComponents.MAX_DAMAGE, d.durability(stack.getMaxDamage()));
        });
        return definition.isPresent();
    }

    /**
     * Two pieces joined in the crafting grid make a new one with the larger maximum durability of both. It also takes the maker
     * who gave it that durability, so the name and the trait never part.
     */
    static void keepMaker(List<ItemStack> joined, ItemStack result) {
        joined.stream().filter(stack -> stack.has(ModDataComponents.MAKER) && stack.getMaxDamage() == result.getMaxDamage())
                .findFirst().ifPresent(signed -> result.set(ModDataComponents.MAKER, signed.get(ModDataComponents.MAKER)));
    }

    /**
     * The grindstone repairs the top piece and gives it the larger maximum durability of both. A piece would get the trait of the
     * one below under its own maker, so that order gives nothing: the piece with the trait goes on top.
     */
    static void onGrindstone(GrindstoneEvent.OnPlaceItem event) {
        ItemStack top = event.getTopItem();
        ItemStack bottom = event.getBottomItem();
        if (canSign(top) && canSign(bottom) && bottom.has(ModDataComponents.MAKER)
                && bottom.getMaxDamage() > top.getMaxDamage()) {
            event.setCanceled(true);
        }
    }
}
