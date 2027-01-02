package com.orijua.mitofus.gametest;

import com.orijua.mitofus.Mitofus;
import com.orijua.mitofus.core.registry.ModItems;
import com.orijua.mitofus.feature.equipment.DurabilityLevel;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.Unbreakable;
import net.minecraft.world.level.ItemLike;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** The low-durability warning on real pieces; the limits are in the unit tests and the tunic, whose maximum changes, in {@link TailoringTests}. */
@GameTestHolder(Mitofus.MODID)
@PrefixGameTestTemplate(false)
public final class DurabilityLevelTests {
    private DurabilityLevelTests() {
    }

    private static ItemStack withLeft(ItemLike item, int left) {
        ItemStack stack = new ItemStack(item);
        stack.setDamageValue(stack.getMaxDamage() - left);
        return stack;
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void readsTheRealDurabilityOfEachPiece(GameTestHelper helper) {
        for (ItemLike item : new ItemLike[]{Items.IRON_SWORD, Items.DIAMOND_PICKAXE, Items.SHIELD, Items.LEATHER_HELMET, Items.ELYTRA,
                ModItems.PILGRIMS_GAMBESON_CHESTPLATE.get()}) {
            int max = new ItemStack(item).getMaxDamage();
            helper.assertTrue(DurabilityLevel.of(new ItemStack(item)) == DurabilityLevel.NONE, item + " new");
            helper.assertTrue(DurabilityLevel.of(withLeft(item, max / 4 + 1)) == DurabilityLevel.NONE, item + " just over a quarter");
            helper.assertTrue(DurabilityLevel.of(withLeft(item, max / 4)) == DurabilityLevel.LOW, item + " at a quarter");
            helper.assertTrue(DurabilityLevel.of(withLeft(item, max / 10)) == DurabilityLevel.CRITICAL, item + " at a tenth");
        }
        helper.succeed();
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void saysNothingOfWhatCannotWearOut(GameTestHelper helper) {
        ItemStack unbreakable = withLeft(Items.IRON_SWORD, 1);
        unbreakable.set(DataComponents.UNBREAKABLE, new Unbreakable(true));
        helper.assertTrue(DurabilityLevel.of(unbreakable) == DurabilityLevel.NONE, "unbreakable");
        helper.assertTrue(DurabilityLevel.of(new ItemStack(Items.APPLE)) == DurabilityLevel.NONE, "not damageable");
        helper.assertTrue(DurabilityLevel.of(ItemStack.EMPTY) == DurabilityLevel.NONE, "empty");
        helper.succeed();
    }
}
