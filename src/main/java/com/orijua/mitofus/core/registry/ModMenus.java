package com.orijua.mitofus.core.registry;

import com.orijua.mitofus.Mitofus;
import com.orijua.mitofus.feature.bag.BagMenu;
import com.orijua.mitofus.feature.cooking.CookingMenu;
import com.orijua.mitofus.feature.npc.GeneralMerchantMenu;
import com.orijua.mitofus.feature.npc.SmithShopMenu;
import com.orijua.mitofus.feature.smelting.SmelterMenu;
import com.orijua.mitofus.feature.smithing.SmithingAnvilMenu;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.inventory.MenuType;
import net.neoforged.neoforge.common.extensions.IMenuTypeExtension;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModMenus {
    public static final DeferredRegister<MenuType<?>> MENUS = DeferredRegister.create(Registries.MENU, Mitofus.MODID);

    public static final DeferredHolder<MenuType<?>, MenuType<SmithingAnvilMenu>> SMITHING_ANVIL =
            MENUS.register("smithing_anvil", () -> new MenuType<>(SmithingAnvilMenu::new, FeatureFlags.DEFAULT_FLAGS));
    public static final DeferredHolder<MenuType<?>, MenuType<SmelterMenu>> SMELTER =
            MENUS.register("smelter", () -> new MenuType<>(SmelterMenu::new, FeatureFlags.DEFAULT_FLAGS));

    public static final DeferredHolder<MenuType<?>, MenuType<SmithShopMenu>> SMITH_SHOP =
            MENUS.register("smith_shop", () -> IMenuTypeExtension.create(SmithShopMenu::new));

    public static final DeferredHolder<MenuType<?>, MenuType<BagMenu>> MATERIALS_BAG =
            MENUS.register("materials_bag", () -> IMenuTypeExtension.create(BagMenu::new));

    public static final DeferredHolder<MenuType<?>, MenuType<GeneralMerchantMenu>> GENERAL_MERCHANT =
            MENUS.register("general_merchant", () -> IMenuTypeExtension.create(GeneralMerchantMenu::new));

    public static final DeferredHolder<MenuType<?>, MenuType<CookingMenu>> COOKING_POT =
            MENUS.register("cooking_pot", () -> new MenuType<>(CookingMenu::new, FeatureFlags.DEFAULT_FLAGS));

    private ModMenus() {
    }
}
