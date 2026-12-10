package com.orijua.mitofus.gametest;

import com.orijua.mitofus.Mitofus;
import com.orijua.mitofus.core.registry.ModCreativeTabs;
import com.orijua.mitofus.core.registry.ModItems;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.BlockItem;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.registries.DeferredHolder;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

@GameTestHolder(Mitofus.MODID)
@PrefixGameTestTemplate(false)
public final class CreativeTabTests {
    private CreativeTabTests() {
    }

    /** Every registered Mitofus item shows once in the Mitofus tab; skill books are added per skill. */
    @GameTest(template = TestSupport.EMPTY)
    public static void everyItemIsInTheMitofusTabOnce(GameTestHelper helper) {
        List<ResourceLocation> listed = ModCreativeTabs.TAB_ITEMS.stream().map(DeferredHolder::getId).toList();
        Set<ResourceLocation> unique = new HashSet<>(listed);
        helper.assertTrue(unique.size() == listed.size(), "duplicate entries in the Mitofus tab");
        Set<ResourceLocation> missing = ModItems.ITEMS.getEntries().stream()
                .map(DeferredHolder::getId)
                // Skill books and Golden Orbs are listed one per skill and per legendary final class, from the loaded data.
                .filter(id -> !id.equals(ModItems.SKILL_BOOK.getId()) && !id.equals(ModItems.GOLDEN_ORB.getId()) && !unique.contains(id))
                .collect(Collectors.toSet());
        helper.assertTrue(missing.isEmpty(), "items missing from the Mitofus tab: " + missing);
        helper.assertTrue(ModItems.GOLDEN_TABLE.get() instanceof BlockItem, "the golden table should be placeable");
        helper.succeed();
    }
}
