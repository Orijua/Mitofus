package com.orijua.mitofus.core.config;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.orijua.mitofus.core.registry.ModDatapackRegistries;
import com.orijua.mitofus.feature.equipment.ItemRating;

/**
 * Prices (in gold) and stocks of Smith's shop, apart from {@link Balance}. The enhancement stones follow the reference prices
 * (180 and 2.500, halved); the rest is the mod's own design. A smith already in the world takes the new numbers the
 * next time his shop opens (BlacksmithNpc), keeping what was already bought.
 *
 * @param stonePrice         weapon or armor enhancement stone
 * @param blessedStonePrice  blessed weapon or armor enhancement stone
 * @param blessedScrollPrice blessed enhancement scroll
 * @param stoneStock         normal stones of each kind until he restocks
 * @param blessedStock       blessed stones of each kind and blessed scrolls until he restocks
 * @param respecScrollPrice  stat reset scroll
 * @param mithrilSaleGold    gold he pays for 4 mithril ingots
 * @param skillBookPrice     each skill book
 * @param eyePrice           Appraiser Eye (it also asks for 2 diamonds)
 * @param eyeDailyStock      Appraiser Eyes on sale each Minecraft day
 * @param bowPrice           the signed bow, always on sale
 * @param bowRating          rating of the signed bow
 * @param swordPrice         the signed iron sword, always on sale
 * @param swordRating        rating of the signed iron sword
 */
public record SmithShopBalance(int stonePrice, int blessedStonePrice, int blessedScrollPrice, int stoneStock, int blessedStock,
                               int respecScrollPrice, int mithrilSaleGold, int skillBookPrice, int eyePrice, int eyeDailyStock,
                               int bowPrice, ItemRating bowRating, int swordPrice, ItemRating swordRating) {
    /** Smith's shop takes the price from the whole inventory (SmithShop), so it may be more than a stack. */
    public static final int MAX_PRICE = 100_000;
    public static final int MAX_STOCK = 999;
    /** The gold he pays comes out as one stack in the result slot. */
    public static final int MAX_MITHRIL_SALE = 64;

    public static final SmithShopBalance DEFAULT = new SmithShopBalance(90, 1_250, 1_250, 16, 3, 4, 1, 5, 10, 4, 15, ItemRating.RARE,
            15, ItemRating.RARE);

    public SmithShopBalance {
        check("stonePrice", stonePrice, 1, MAX_PRICE);
        check("blessedStonePrice", blessedStonePrice, 1, MAX_PRICE);
        check("blessedScrollPrice", blessedScrollPrice, 1, MAX_PRICE);
        check("stoneStock", stoneStock, 1, MAX_STOCK);
        check("blessedStock", blessedStock, 1, MAX_STOCK);
        check("respecScrollPrice", respecScrollPrice, 1, MAX_PRICE);
        check("mithrilSaleGold", mithrilSaleGold, 1, MAX_MITHRIL_SALE);
        check("skillBookPrice", skillBookPrice, 1, MAX_PRICE);
        check("eyePrice", eyePrice, 1, MAX_PRICE);
        check("eyeDailyStock", eyeDailyStock, 1, MAX_STOCK);
        check("bowPrice", bowPrice, 1, MAX_PRICE);
        check("swordPrice", swordPrice, 1, MAX_PRICE);
    }

    private static void check(String name, int value, int min, int max) {
        if (value < min || value > max) {
            throw new IllegalArgumentException(name + " must be between " + min + " and " + max + ": " + value);
        }
    }

    /** The shape of {@code data/mitofus/mitofus/smith_shop/default.json}. */
    public static final Codec<SmithShopBalance> CODEC = BalanceData.checked(RecordCodecBuilder.create(instance -> instance.group(
            BalanceData.WHOLE.fieldOf("stone_price").forGetter(SmithShopBalance::stonePrice),
            BalanceData.WHOLE.fieldOf("blessed_stone_price").forGetter(SmithShopBalance::blessedStonePrice),
            BalanceData.WHOLE.fieldOf("blessed_scroll_price").forGetter(SmithShopBalance::blessedScrollPrice),
            BalanceData.WHOLE.fieldOf("stone_stock").forGetter(SmithShopBalance::stoneStock),
            BalanceData.WHOLE.fieldOf("blessed_stock").forGetter(SmithShopBalance::blessedStock),
            BalanceData.WHOLE.fieldOf("respec_scroll_price").forGetter(SmithShopBalance::respecScrollPrice),
            BalanceData.WHOLE.fieldOf("mithril_sale_gold").forGetter(SmithShopBalance::mithrilSaleGold),
            BalanceData.WHOLE.fieldOf("skill_book_price").forGetter(SmithShopBalance::skillBookPrice),
            BalanceData.WHOLE.fieldOf("eye_price").forGetter(SmithShopBalance::eyePrice),
            BalanceData.WHOLE.fieldOf("eye_daily_stock").forGetter(SmithShopBalance::eyeDailyStock),
            BalanceData.WHOLE.fieldOf("bow_price").forGetter(SmithShopBalance::bowPrice),
            ItemRating.CODEC.fieldOf("bow_rating").forGetter(SmithShopBalance::bowRating),
            BalanceData.WHOLE.fieldOf("sword_price").forGetter(SmithShopBalance::swordPrice),
            ItemRating.CODEC.fieldOf("sword_rating").forGetter(SmithShopBalance::swordRating)
    ).apply(instance, SmithShopBalance::new)));

    /** Set only inside {@link #withOverride}; read by {@link #current()} before the data. */
    private static volatile SmithShopBalance override;

    /** The numbers in force (see {@link BalanceData}), or the defaults before a world is loaded. */
    public static SmithShopBalance current() {
        if (override != null) {
            return override;
        }
        return BalanceData.current(ModDatapackRegistries.SMITH_SHOP, DEFAULT);
    }

    /** For game tests: {@link #current()} returns {@code balance} while {@code action} runs, then the data again. */
    public static void withOverride(SmithShopBalance balance, Runnable action) {
        SmithShopBalance previous = override;
        override = balance;
        try {
            action.run();
        } finally {
            override = previous;
        }
    }
}
