package com.orijua.mitofus.feature.equipment;

import com.orijua.mitofus.Mitofus;
import com.orijua.mitofus.core.registry.ModDataComponents;
import com.orijua.mitofus.feature.mob.AltamiraKeeper;
import com.orijua.mitofus.feature.mob.BoneLord;
import com.orijua.mitofus.feature.mob.BossMob;
import com.orijua.mitofus.feature.mob.MobLevelService;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.functions.LootItemFunction;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.neoforged.neoforge.event.entity.living.LivingDropsEvent;

import java.util.Optional;
import java.util.function.Predicate;

/**
 * Ordinary bows and iron swords found in a chest or on the skeleton or zombie that carried them: rated, signed and unappraised
 * by their own odds, which are data (the {@link FoundWeaponFunction} of each source), instead of the general loot odds and the
 * bad-luck bonus.
 */
public final class FoundWeapons {
    /** The chest of the adventurers' camp tents: {@code data/mitofus/loot_table/chests/adventurer_camp_tent.json}. */
    public static final ResourceKey<LootTable> TENT_CHEST = ResourceKey.create(Registries.LOOT_TABLE, Mitofus.id("chests/adventurer_camp_tent"));
    /** The iron sword that chest may also hold: {@code data/mitofus/loot_table/chests/adventurer_camp_tent_sword.json}. */
    public static final ResourceKey<LootTable> TENT_SWORD = ResourceKey.create(Registries.LOOT_TABLE, Mitofus.id("chests/adventurer_camp_tent_sword"));
    /** What happens to the bow a skeleton drops: {@code data/mitofus/item_modifier/skeleton_bow.json}. */
    public static final ResourceKey<LootItemFunction> SKELETON_BOW = ResourceKey.create(Registries.ITEM_MODIFIER, Mitofus.id("skeleton_bow"));
    /** What happens to the iron sword a zombie drops: {@code data/mitofus/item_modifier/zombie_sword.json}. */
    public static final ResourceKey<LootItemFunction> ZOMBIE_SWORD = ResourceKey.create(Registries.ITEM_MODIFIER, Mitofus.id("zombie_sword"));
    /** Where a player starts: weapons found here are always Common. */
    public static final TagKey<Biome> STARTER_BIOMES = TagKey.create(Registries.BIOME, Mitofus.id("starter"));

    private FoundWeapons() {
    }

    /**
     * Rates and signs {@code weapon}, found at {@code pos}: Rare with {@code rareChance} (never in a starter biome) and Common
     * otherwise; by {@code maker} with {@code makerChance} and by a common smith otherwise, two separate rolls. Its enchantments
     * and wear stay. Outside Mitofus the dimension's loot share decides first, and a weapon that fails it stays plain. Anything
     * else, or a weapon already rated or signed, is left untouched.
     */
    public static void prepare(ServerLevel level, BlockPos pos, ItemStack weapon, double rareChance, ResourceLocation maker,
                               double makerChance, RandomSource random) {
        if (!Makers.canSign(weapon) || !EquipmentService.isEquipment(weapon) || weapon.has(ModDataComponents.ITEM_RATING)
                || weapon.has(ModDataComponents.MAKER) || !LootEvents.ratesLootHere(level, random)) {
            return;
        }
        boolean rare = random.nextDouble() < rareChance && !level.getBiome(pos).is(STARTER_BIOMES);
        boolean signed = random.nextDouble() < makerChance;
        Makers.sign(level, weapon, signed ? maker : Makers.COMMON_SMITH);
        EquipmentService.rateAs(level, weapon, rare ? ItemRating.RARE : ItemRating.COMMON, random);
        AppraisalService.markUnappraised(weapon, random);
    }

    /** Vanilla has already decided what the mob drops: only the weapon it carried changes, and nothing is added. */
    static void onLivingDrops(LivingDropsEvent event) {
        if (!(event.getEntity() instanceof Mob mob) || !(mob.level() instanceof ServerLevel level)) {
            return;
        }
        if (mob.getType() == EntityType.SKELETON || mob.getType() == EntityType.STRAY) {
            convertFirst(event, level, mob, BowRarity::appliesTo, SKELETON_BOW);
        } else if (mob.getType() == EntityType.ZOMBIE || mob.getType() == EntityType.HUSK) {
            convertFirst(event, level, mob, SwordRarity::appliesTo, ZOMBIE_SWORD);
        }
    }

    /**
     * Whether {@code mob} is an ordinary one that drops the weapon it came with: not an elite, a boss, the Keeper of Altamira, the
     * Golden Guardian (which has the Keeper's tag) or a skeleton raised by the Lord of the Bones. A mob always drops what it
     * picked up, with a chance above 1, and that weapon is not its own.
     */
    private static boolean dropsItsOwnWeapon(Mob mob) {
        return !MobLevelService.get(mob).elite() && !BossMob.is(mob) && !AltamiraKeeper.is(mob)
                && !mob.getTags().contains(BoneLord.RAISED_TAG)
                && mob.getEquipmentDropChance(EquipmentSlot.MAINHAND) <= 1.0f;
    }

    private static void convertFirst(LivingDropsEvent event, ServerLevel level, Mob mob, Predicate<ItemStack> weapon,
                                     ResourceKey<LootItemFunction> modifier) {
        if (!dropsItsOwnWeapon(mob)) {
            return;
        }
        event.getDrops().stream().filter(drop -> weapon.test(drop.getItem())).findFirst()
                .ifPresent(drop -> convert(level, mob, drop, modifier));
    }

    private static void convert(ServerLevel level, Mob mob, ItemEntity drop, ResourceKey<LootItemFunction> key) {
        Optional<LootItemFunction> modifier = level.getServer().reloadableRegistries().lookup()
                .get(Registries.ITEM_MODIFIER, key).map(holder -> holder.value());
        LootParams params = new LootParams.Builder(level)
                .withParameter(LootContextParams.THIS_ENTITY, mob)
                .withParameter(LootContextParams.ORIGIN, mob.position())
                .create(LootContextParamSets.GIFT);
        LootContext context = new LootContext.Builder(params).withOptionalRandomSource(mob.getRandom()).create(Optional.empty());
        modifier.ifPresent(function -> drop.setItem(function.apply(drop.getItem(), context)));
    }
}
