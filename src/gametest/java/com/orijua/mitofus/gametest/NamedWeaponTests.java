package com.orijua.mitofus.gametest;

import com.orijua.mitofus.Mitofus;
import com.orijua.mitofus.core.registry.Definitions;
import com.orijua.mitofus.core.registry.ModDatapackRegistries;
import com.orijua.mitofus.core.registry.ModEffects;
import com.orijua.mitofus.core.registry.ModItems;
import com.orijua.mitofus.feature.equipment.AppraisalService;
import com.orijua.mitofus.feature.equipment.EquipmentBonuses;
import com.orijua.mitofus.feature.equipment.EquipmentTooltip;
import com.orijua.mitofus.feature.equipment.SignatureDefinition;
import com.orijua.mitofus.feature.equipment.option.ItemOptionDefinition;
import com.orijua.mitofus.feature.equipment.option.RolledOption;
import com.orijua.mitofus.feature.weapon.SignatureCrossbowItem;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ChargedProjectiles;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.damagesource.DamageContainer;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.List;
import java.util.Map;

/**
 * The named Iberian weapons and armor of block 1 (Mitofus-docs #237): their signature JSON, the effects it gives on hit
 * and while worn, and the Watchtower Crossbow's piercing and longer charge.
 */
@GameTestHolder(Mitofus.MODID)
@PrefixGameTestTemplate(false)
public final class NamedWeaponTests {
    private NamedWeaponTests() {
    }

    private static List<Item> frontierMail() {
        return List.of(ModItems.FRONTIER_MAIL_HELMET.get(), ModItems.FRONTIER_MAIL_CHESTPLATE.get(),
                ModItems.FRONTIER_MAIL_LEGGINGS.get(), ModItems.FRONTIER_MAIL_BOOTS.get());
    }

    /** Each piece has its signature with the approved values, pointing at options that exist. */
    @GameTest(template = TestSupport.EMPTY)
    public static void signaturesHoldTheApprovedValues(GameTestHelper helper) {
        Map<Item, RolledOption> expected = new java.util.HashMap<>(Map.of(
                ModItems.DRY_AMBER_SWORD.get(), new RolledOption(Mitofus.id("slow_on_hit"), 0.25f),
                ModItems.BLACK_HEATHER_STEEL.get(), new RolledOption(Mitofus.id("burn_on_hit"), 0.2f),
                ModItems.RIVERBANK_FALCATA.get(), new RolledOption(Mitofus.id("bleeding"), 0.2f),
                ModItems.SHEPHERDS_CUDGEL.get(), new RolledOption(Mitofus.id("knockback"), 1.0f)));
        frontierMail().forEach(piece -> expected.put(piece, new RolledOption(Mitofus.id("projectile_protection"), 0.1f)));
        expected.forEach((item, option) -> {
            List<RolledOption> options = SignatureDefinition.optionsOf(new ItemStack(item));
            helper.assertTrue(options.equals(List.of(option)), item + " signature: " + options);
            helper.assertTrue(Definitions.get(helper.getLevel(), ModDatapackRegistries.ITEM_OPTION, option.option()).isPresent(),
                    item + " points at a missing option " + option.option());
        });
        SignatureDefinition crossbow = SignatureDefinition.of(ModItems.WATCHTOWER_CROSSBOW.get()).orElseThrow();
        helper.assertTrue(crossbow.piercing() == 1 && crossbow.extraChargeTicks() == 5, "crossbow signature: " + crossbow);
        helper.assertTrue(SignatureDefinition.optionsOf(new ItemStack(Items.IRON_SWORD)).isEmpty(), "plain items have none");
        helper.succeed();
    }

    /** The signature counts as an active option on top of rolled ones, and shows in the tooltip without appraisal. */
    @GameTest(template = TestSupport.EMPTY)
    public static void signatureOptionsAreActiveAndShown(GameTestHelper helper) {
        ItemStack sword = new ItemStack(ModItems.DRY_AMBER_SWORD.get());
        sword.set(com.orijua.mitofus.core.registry.ModDataComponents.ITEM_OPTIONS, List.of(new RolledOption(Mitofus.id("sharpness"), 2f)));
        List<RolledOption> active = AppraisalService.activeOptions(sword);
        helper.assertTrue(active.size() == 2 && active.get(0).option().equals(Mitofus.id("slow_on_hit")), "active: " + active);
        List<Component> lines = EquipmentTooltip.lines(new ItemStack(ModItems.DRY_AMBER_SWORD.get()), helper.getLevel().registryAccess(), null);
        helper.assertTrue(lines.stream().anyMatch(line -> line.toString().contains("option.mitofus.slow_on_hit")), "tooltip: " + lines);
        List<Component> crossbowLines = EquipmentTooltip.lines(new ItemStack(ModItems.WATCHTOWER_CROSSBOW.get()), helper.getLevel().registryAccess(), null);
        helper.assertTrue(crossbowLines.stream().anyMatch(line -> line.getContents() instanceof TranslatableContents t
                && t.getKey().equals("tooltip.mitofus.signature_piercing")), "crossbow tooltip: " + crossbowLines);
        helper.succeed();
    }

    /** At a sure chance each on-hit option gives its status: slowness, the Fire pilot's burning, bleeding. */
    @GameTest(template = TestSupport.EMPTY)
    public static void onHitOptionsApplyTheirStatus(GameTestHelper helper) {
        ServerPlayer player = TestSupport.fakePlayer(helper);
        Map<String, net.minecraft.core.Holder<net.minecraft.world.effect.MobEffect>> statuses = Map.of(
                "slow_on_hit", MobEffects.MOVEMENT_SLOWDOWN, "burn_on_hit", ModEffects.BURNING, "bleeding", ModEffects.BLEEDING);
        statuses.forEach((option, status) -> {
            Zombie target = helper.spawn(EntityType.ZOMBIE, 2, 1, 2);
            ItemOptionDefinition def = Definitions.get(helper.getLevel(), ModDatapackRegistries.ITEM_OPTION, Mitofus.id(option)).orElseThrow();
            def.effect().onHit(player, target, 1f, 1f);
            helper.assertTrue(target.hasEffect(status), option + " should give " + status);
            target.discard();
        });
        helper.succeed();
    }

    /** Through the real hit event in Mitofus: the Dry Amber Sword slows at its 25% chance (200 hits never all miss). */
    @GameTest(template = TestSupport.EMPTY)
    public static void dryAmberSwordSlowsOnRealHits(GameTestHelper helper) {
        ServerPlayer player = TestSupport.fakePlayer(helper);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.DRY_AMBER_SWORD.get()));
        Zombie target = helper.spawn(EntityType.ZOMBIE, 2, 1, 2);
        TestSupport.inWorld(helper, true, () -> {
            for (int i = 0; i < 200 && !target.hasEffect(MobEffects.MOVEMENT_SLOWDOWN); i++) {
                NeoForge.EVENT_BUS.post(new LivingDamageEvent.Post(target, new DamageContainer(player.damageSources().playerAttack(player), 1f)));
            }
        });
        helper.assertTrue(target.hasEffect(MobEffects.MOVEMENT_SLOWDOWN), "the sword should slow at 25%");
        helper.succeed();
    }

    /** The Shepherd's Cudgel adds one point of knockback while held in Mitofus. */
    @GameTest(template = TestSupport.EMPTY)
    public static void shepherdsCudgelKnocksBack(GameTestHelper helper) {
        ServerPlayer player = TestSupport.fakePlayer(helper);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.SHEPHERDS_CUDGEL.get()));
        TestSupport.inWorld(helper, true, () -> {
            double before = player.getAttributeValue(Attributes.ATTACK_KNOCKBACK);
            EquipmentBonuses.apply(player);
            TestSupport.assertClose(helper, before + 1.0, player.getAttributeValue(Attributes.ATTACK_KNOCKBACK), "knockback");
            player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            EquipmentBonuses.apply(player);
            TestSupport.assertClose(helper, before, player.getAttributeValue(Attributes.ATTACK_KNOCKBACK), "knockback once put away");
        });
        helper.succeed();
    }

    /** The full Frontier Mail takes 40% off arrows (10% a piece, added up) and nothing off other damage. */
    @GameTest(template = TestSupport.EMPTY)
    public static void frontierMailStopsArrows(GameTestHelper helper) {
        ServerPlayer player = TestSupport.fakePlayer(helper);
        for (Item piece : frontierMail()) {
            player.setItemSlot(((net.minecraft.world.item.ArmorItem) piece).getEquipmentSlot(), new ItemStack(piece));
        }
        DamageSource arrow = new DamageSource(helper.getLevel().registryAccess().registryOrThrow(Registries.DAMAGE_TYPE)
                .getHolderOrThrow(DamageTypes.ARROW));
        TestSupport.inWorld(helper, true, () -> {
            LivingIncomingDamageEvent shot = new LivingIncomingDamageEvent(player, new DamageContainer(arrow, 10f));
            NeoForge.EVENT_BUS.post(shot);
            TestSupport.assertClose(helper, 6.0, shot.getAmount(), "an arrow through the full mail");
            LivingIncomingDamageEvent fall = new LivingIncomingDamageEvent(player, new DamageContainer(player.damageSources().fall(), 10f));
            NeoForge.EVENT_BUS.post(fall);
            TestSupport.assertClose(helper, 10.0, fall.getAmount(), "a fall is not an arrow");
            player.setItemSlot(EquipmentSlot.HEAD, ItemStack.EMPTY);
            LivingIncomingDamageEvent bare = new LivingIncomingDamageEvent(player, new DamageContainer(arrow, 10f));
            NeoForge.EVENT_BUS.post(bare);
            TestSupport.assertClose(helper, 7.0, bare.getAmount(), "three pieces take 30% off");
        });
        helper.succeed();
    }

    /** The Watchtower Crossbow loads only after its longer charge (vanilla 25 ticks + 5). */
    @GameTest(template = TestSupport.EMPTY)
    public static void watchtowerCrossbowChargesSlower(GameTestHelper helper) {
        ServerPlayer player = TestSupport.fakePlayer(helper);
        ItemStack crossbow = new ItemStack(ModItems.WATCHTOWER_CROSSBOW.get());
        player.setItemInHand(InteractionHand.MAIN_HAND, crossbow);
        player.getInventory().add(new ItemStack(Items.ARROW, 8)); // after the hand, or the crossbow replaces the arrows
        SignatureCrossbowItem item = ModItems.WATCHTOWER_CROSSBOW.get();
        int vanilla = CrossbowItem.getChargeDuration(new ItemStack(Items.CROSSBOW), player);
        helper.assertTrue(SignatureCrossbowItem.chargeDuration(crossbow, player) == vanilla + 5, "charge time");
        int use = item.getUseDuration(crossbow, player);
        item.releaseUsing(crossbow, helper.getLevel(), player, use - vanilla);
        helper.assertFalse(CrossbowItem.isCharged(crossbow), "a vanilla-length draw does not load it");
        item.releaseUsing(crossbow, helper.getLevel(), player, use - (vanilla + 5));
        helper.assertTrue(CrossbowItem.isCharged(crossbow), "its own full draw loads it");
        helper.succeed();
    }

    /** Its bolts pass through one more enemy than a plain crossbow's. */
    @GameTest(template = TestSupport.EMPTY)
    public static void watchtowerCrossbowBoltsPierce(GameTestHelper helper) {
        ServerPlayer player = TestSupport.fakePlayer(helper);
        ItemStack crossbow = new ItemStack(ModItems.WATCHTOWER_CROSSBOW.get());
        crossbow.set(DataComponents.CHARGED_PROJECTILES, ChargedProjectiles.of(new ItemStack(Items.ARROW)));
        player.setItemInHand(InteractionHand.MAIN_HAND, crossbow);
        ModItems.WATCHTOWER_CROSSBOW.get().performShooting(helper.getLevel(), player, InteractionHand.MAIN_HAND, crossbow, 3.15f, 1f, null);
        List<AbstractArrow> bolts = helper.getLevel().getEntitiesOfClass(AbstractArrow.class, new AABB(player.blockPosition()).inflate(8));
        helper.assertTrue(bolts.size() == 1, "one bolt fired: " + bolts);
        helper.assertTrue(bolts.get(0).getPierceLevel() == 1, "pierce level " + bolts.get(0).getPierceLevel());
        bolts.forEach(AbstractArrow::discard);
        helper.succeed();
    }
}
