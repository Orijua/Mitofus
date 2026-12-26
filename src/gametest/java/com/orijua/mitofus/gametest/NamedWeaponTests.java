package com.orijua.mitofus.gametest;

import com.orijua.mitofus.Mitofus;
import com.orijua.mitofus.core.registry.Definitions;
import com.orijua.mitofus.core.registry.ModDatapackRegistries;
import com.orijua.mitofus.core.registry.ModEffects;
import com.orijua.mitofus.feature.mob.StunService;
import com.orijua.mitofus.core.registry.ModItems;
import com.orijua.mitofus.feature.equipment.AppraisalService;
import com.orijua.mitofus.feature.equipment.EquipmentBonuses;
import com.orijua.mitofus.feature.equipment.EquipmentTooltip;
import com.orijua.mitofus.feature.equipment.SignatureDefinition;
import com.orijua.mitofus.feature.equipment.option.ItemOptionDefinition;
import com.orijua.mitofus.feature.equipment.option.RolledOption;
import com.orijua.mitofus.feature.vfx.VfxEvents;
import com.orijua.mitofus.feature.vfx.VfxPayload;
import com.orijua.mitofus.feature.weapon.ArrowLooks;
import com.orijua.mitofus.feature.weapon.SignatureCrossbowItem;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffectInstance;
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
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.fml.util.ObfuscationReflectionHelper;
import net.neoforged.neoforge.common.CommonHooks;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.damagesource.DamageContainer;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.TextColor;
import net.minecraft.util.RandomSource;
import com.orijua.mitofus.core.registry.ModDataComponents;
import com.orijua.mitofus.feature.equipment.Appraisal;
import com.orijua.mitofus.feature.equipment.AppraisalRules;
import com.orijua.mitofus.feature.equipment.ItemRating;
import com.orijua.mitofus.feature.equipment.EquipRequirements;
import com.orijua.mitofus.feature.weapon.AgingState;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.Predicate;
import java.util.Map;

/**
 * The named Iberian weapons and armor (Mitofus-docs #237): their signature JSON, the effects it gives on hit, while worn
 * and while blocking, aging and waxing, and the bows' and crossbow's own rules.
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
                ModItems.RIVERBANK_FALCATA.get(), new RolledOption(Mitofus.id("bleeding"), 0.1f),
                ModItems.SHEPHERDS_CUDGEL.get(), new RolledOption(Mitofus.id("knockback"), 1.0f)));
        frontierMail().forEach(piece -> expected.put(piece, new RolledOption(Mitofus.id("projectile_protection"), 0.1f)));
        expected.put(ModItems.TAIFA_SWORD.get(), new RolledOption(Mitofus.id("night_damage"), 0.15f));
        expected.put(ModItems.PILGRIMS_BLADE.get(), new RolledOption(Mitofus.id("heal_on_kill"), 2f));
        expected.put(ModItems.BELL_MACE.get(), new RolledOption(Mitofus.id("bell_stun"), 3f));
        expected.put(ModItems.HERMITAGE_MORNING_STAR.get(), new RolledOption(Mitofus.id("heal_allies"), 1f));
        expected.put(ModItems.JET_WAND.get(), new RolledOption(Mitofus.id("cleanse"), 30f));
        expected.put(ModItems.TAIFA_RODELA.get(), new RolledOption(Mitofus.id("night_reflect"), 0.2f));
        expected.put(ModItems.WALL_PAVISE.get(), new RolledOption(Mitofus.id("block_all_sides"), 1f));
        expected.put(ModItems.LEATHER_ADARGA.get(), new RolledOption(Mitofus.id("quick_raise"), 2f));
        expected.forEach((item, option) -> {
            List<RolledOption> options = SignatureDefinition.optionsOf(new ItemStack(item));
            helper.assertTrue(options.equals(List.of(option)), item + " signature: " + options);
            helper.assertTrue(Definitions.get(helper.getLevel(), ModDatapackRegistries.ITEM_OPTION, option.option()).isPresent(),
                    item + " points at a missing option " + option.option());
        });
        SignatureDefinition crossbow = SignatureDefinition.of(ModItems.WATCHTOWER_CROSSBOW.get()).orElseThrow();
        helper.assertTrue(crossbow.piercing() == 1 && crossbow.extraChargeTicks() == 5, "crossbow signature: " + crossbow);
        SignatureDefinition greatsword = SignatureDefinition.of(ModItems.MESNADERO_GREATSWORD.get()).orElseThrow();
        helper.assertTrue(greatsword.sweepExtraDegrees() == 40 && greatsword.options().isEmpty(), "greatsword signature: " + greatsword);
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
        helper.succeed();
    }

    /** At a sure chance each on-hit option gives its status: slowness, the Fire pilot's burning, bleeding. */
    @GameTest(template = TestSupport.EMPTY)
    public static void onHitOptionsApplyTheirStatus(GameTestHelper helper) {
        ServerPlayer player = TestSupport.fakePlayer(helper);
        Map<String, net.minecraft.core.Holder<net.minecraft.world.effect.MobEffect>> statuses = Map.of(
                "slow_on_hit", ModEffects.SLOWED, "burn_on_hit", ModEffects.BURNING, "bleeding", ModEffects.BLEEDING);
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
            for (int i = 0; i < 200 && !target.hasEffect(ModEffects.SLOWED); i++) {
                NeoForge.EVENT_BUS.post(new LivingDamageEvent.Post(target, new DamageContainer(player.damageSources().playerAttack(player), 1f)));
            }
        });
        helper.assertTrue(target.hasEffect(ModEffects.SLOWED), "the sword should slow at 25%");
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

    private static ItemOptionDefinition option(GameTestHelper helper, String id) {
        return Definitions.get(helper.getLevel(), ModDatapackRegistries.ITEM_OPTION, Mitofus.id(id)).orElseThrow();
    }

    /** Runs {@code body} at {@code dayTime}, then puts the clock back. */
    private static void at(GameTestHelper helper, long dayTime, Runnable body) {
        long before = helper.getLevel().getDayTime();
        try {
            helper.getLevel().setDayTime(dayTime);
            helper.getLevel().updateSkyBrightness();
            body.run();
        } finally {
            helper.getLevel().setDayTime(before);
            helper.getLevel().updateSkyBrightness();
        }
    }

    /** The Taifa Sword hits 15% harder at night and normally by day. */
    @GameTest(template = TestSupport.EMPTY)
    public static void taifaSwordHitsHarderAtNight(GameTestHelper helper) {
        ServerPlayer player = TestSupport.fakePlayer(helper);
        Zombie target = helper.spawn(EntityType.ZOMBIE, 2, 1, 2);
        var night = option(helper, "night_damage").effect();
        at(helper, 6000, () -> TestSupport.assertClose(helper, 10, night.outgoingDamage(player, target, 10, 0.15f), "by day"));
        at(helper, 18000, () -> TestSupport.assertClose(helper, 11.5, night.outgoingDamage(player, target, 10, 0.15f), "at night"));
        helper.succeed();
    }

    /** The Pilgrim's Blade heals one heart on a kill, and nothing on a hit that does not kill. */
    @GameTest(template = TestSupport.EMPTY)
    public static void pilgrimsBladeHealsOnKill(GameTestHelper helper) {
        ServerPlayer player = TestSupport.fakePlayer(helper);
        player.setHealth(10);
        Zombie target = helper.spawn(EntityType.ZOMBIE, 2, 1, 2);
        var heal = option(helper, "heal_on_kill").effect();
        heal.onHit(player, target, 1, 2f);
        TestSupport.assertClose(helper, 10, player.getHealth(), "no kill");
        target.setHealth(0);
        heal.onHit(player, target, 1, 2f);
        TestSupport.assertClose(helper, 12, player.getHealth(), "a kill");
        helper.succeed();
    }

    /** The Bell Mace stuns the enemies around the target, then rests 8 s before it rings again. */
    @GameTest(template = TestSupport.EMPTY)
    public static void bellMaceStunsAroundThenRests(GameTestHelper helper) {
        TestSupport.loadAround(helper, new BlockPos(0, 1, 0), 10); // the second enemy stands 9 blocks away
        ServerPlayer player = TestSupport.fakePlayer(helper);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.BELL_MACE.get()));
        Zombie target = helper.spawn(EntityType.ZOMBIE, 2, 1, 2);
        Zombie near = helper.spawn(EntityType.ZOMBIE, 3, 1, 2);
        Zombie far = helper.spawn(EntityType.ZOMBIE, 2, 1, 9);
        var ring = option(helper, "bell_stun").effect();
        ring.onHit(player, target, 1, 3f);
        helper.assertTrue(target.hasEffect(ModEffects.STUNNED) && near.hasEffect(ModEffects.STUNNED), "the target and its neighbour are stunned");
        helper.assertFalse(far.hasEffect(ModEffects.STUNNED), "a zombie 7 blocks away is not");
        helper.assertTrue(player.getCooldowns().isOnCooldown(ModItems.BELL_MACE.get()), "the mace rests");
        Zombie later = helper.spawn(EntityType.ZOMBIE, 2, 1, 3);
        ring.onHit(player, later, 1, 3f);
        helper.assertFalse(later.hasEffect(ModEffects.STUNNED), "no ring while resting");
        helper.succeed();
    }

    /** The Hermitage Morning Star heals the wielder and the players around, then rests. */
    @GameTest(template = TestSupport.EMPTY)
    public static void morningStarHealsAllies(GameTestHelper helper) {
        ServerPlayer player = TestSupport.fakePlayer(helper);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.HERMITAGE_MORNING_STAR.get()));
        player.setHealth(10);
        Zombie target = helper.spawn(EntityType.ZOMBIE, 2, 1, 2);
        var heal = option(helper, "heal_allies").effect();
        heal.onHit(player, target, 1, 1f);
        TestSupport.assertClose(helper, 11, player.getHealth(), "healed");
        heal.onHit(player, target, 1, 1f);
        TestSupport.assertClose(helper, 11, player.getHealth(), "resting");
        helper.succeed();
    }

    /** The Jet Wand removes a harmful effect while held, then rests 30 s. */
    @GameTest(template = TestSupport.EMPTY)
    public static void jetWandCleansThenRests(GameTestHelper helper) {
        ServerPlayer player = TestSupport.fakePlayer(helper);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.JET_WAND.get()));
        player.addEffect(new MobEffectInstance(MobEffects.POISON, 200));
        player.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 200));
        var cleanse = option(helper, "cleanse").effect();
        cleanse.tickWorn(player, 30f);
        helper.assertFalse(player.hasEffect(MobEffects.POISON), "poison removed");
        helper.assertTrue(player.hasEffect(MobEffects.MOVEMENT_SPEED), "good effects stay");
        player.addEffect(new MobEffectInstance(MobEffects.POISON, 200));
        cleanse.tickWorn(player, 30f);
        helper.assertTrue(player.hasEffect(MobEffects.POISON), "resting: the second poison stays");
        helper.succeed();
    }

    /** The Pilgrim's Gambeson gives back 20% of new exhaustion and speeds its wearer on path blocks. */
    @GameTest(template = TestSupport.EMPTY)
    public static void gambesonSavesHungerAndSpeedsOnPaths(GameTestHelper helper) {
        ServerPlayer player = TestSupport.fakePlayer(helper);
        var hunger = option(helper, "hunger_reduction").effect();
        player.getFoodData().setExhaustion(0);
        hunger.tickWorn(player, 0.2f);
        player.getFoodData().addExhaustion(1.0f);
        hunger.tickWorn(player, 0.2f);
        TestSupport.assertClose(helper, 0.8, player.getFoodData().getExhaustionLevel(), "exhaustion after one point");
        TestSupport.assertClose(helper, 0.5, com.orijua.mitofus.feature.equipment.option.HungerReductionOptionEffect.gained(3.7f, 0.2f),
                "a spent hunger point is counted");

        var path = option(helper, "path_speed").effect();
        double base = player.getAttributeValue(Attributes.MOVEMENT_SPEED);
        helper.setBlock(new net.minecraft.core.BlockPos(0, 0, 0), net.minecraft.world.level.block.Blocks.DIRT_PATH);
        path.tickWorn(player, 0.1f);
        TestSupport.assertClose(helper, base * 1.1, player.getAttributeValue(Attributes.MOVEMENT_SPEED), "faster on a path");
        helper.setBlock(new net.minecraft.core.BlockPos(0, 0, 0), net.minecraft.world.level.block.Blocks.STONE);
        path.tickWorn(player, 0.1f);
        TestSupport.assertClose(helper, base, player.getAttributeValue(Attributes.MOVEMENT_SPEED), "normal off the path");
        helper.succeed();
    }

    private static boolean blockWith(GameTestHelper helper, ServerPlayer player, Item shield, Zombie attacker, boolean frontBlocked,
                                     float damage) {
        player.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(shield));
        player.startUsingItem(InteractionHand.OFF_HAND);
        net.neoforged.neoforge.event.entity.living.LivingShieldBlockEvent event = new net.neoforged.neoforge.event.entity.living.LivingShieldBlockEvent(
                player, new DamageContainer(player.damageSources().mobAttack(attacker), damage), frontBlocked);
        NeoForge.EVENT_BUS.post(event);
        player.stopUsingItem();
        return event.getBlocked();
    }

    /**
     * Plain arrows shot by the three named bows and crossbows carry their weapon's look, chosen at launch and kept in the
     * arrow's saved data; tipped and spectral ammunition and other bows keep the vanilla look. The bolt still pierces.
     */
    @GameTest(template = TestSupport.EMPTY)
    public static void namedWeaponArrowsCarryTheirLook(GameTestHelper helper) {
        ServerPlayer player = TestSupport.fakePlayer(helper);
        ItemStack crossbow = new ItemStack(ModItems.WATCHTOWER_CROSSBOW.get());
        crossbow.set(DataComponents.CHARGED_PROJECTILES, ChargedProjectiles.of(new ItemStack(Items.ARROW)));
        player.setItemInHand(InteractionHand.MAIN_HAND, crossbow);
        ModItems.WATCHTOWER_CROSSBOW.get().performShooting(helper.getLevel(), player, InteractionHand.MAIN_HAND, crossbow, 3.15f, 1f, null);
        List<AbstractArrow> bolts = helper.getLevel().getEntitiesOfClass(AbstractArrow.class, new AABB(player.blockPosition()).inflate(8));
        helper.assertTrue(bolts.size() == 1, "one bolt fired: " + bolts);
        AbstractArrow bolt = bolts.get(0);
        helper.assertValueEqual(ArrowLooks.of(bolt), Optional.of(Mitofus.id("watchtower_bolt")), "bolt look");
        helper.assertTrue(bolt.getPierceLevel() == 1 && bolt.getPickupItemStackOrigin().is(Items.ARROW), "still a piercing plain arrow");
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.BOW));
        helper.assertValueEqual(ArrowLooks.of(bolt), Optional.of(Mitofus.id("watchtower_bolt")), "a hand swap after launch changes nothing");
        net.minecraft.nbt.CompoundTag saved = bolt.saveWithoutId(new net.minecraft.nbt.CompoundTag());
        net.minecraft.world.entity.projectile.Arrow reloaded = new net.minecraft.world.entity.projectile.Arrow(EntityType.ARROW, helper.getLevel());
        reloaded.load(saved);
        helper.assertValueEqual(ArrowLooks.of(reloaded), Optional.of(Mitofus.id("watchtower_bolt")), "kept when saved");
        bolts.forEach(AbstractArrow::discard);

        ItemStack tipped = net.minecraft.world.item.alchemy.PotionContents.createItemStack(Items.TIPPED_ARROW,
                net.minecraft.world.item.alchemy.Potions.POISON);
        crossbow.set(DataComponents.CHARGED_PROJECTILES, ChargedProjectiles.of(tipped));
        player.setItemInHand(InteractionHand.MAIN_HAND, crossbow);
        ModItems.WATCHTOWER_CROSSBOW.get().performShooting(helper.getLevel(), player, InteractionHand.MAIN_HAND, crossbow, 3.15f, 1f, null);
        List<AbstractArrow> tippedBolts = helper.getLevel().getEntitiesOfClass(AbstractArrow.class, new AABB(player.blockPosition()).inflate(8));
        helper.assertTrue(tippedBolts.size() == 1 && ArrowLooks.of(tippedBolts.get(0)).isEmpty(), "a tipped bolt keeps its look: " + tippedBolts);
        tippedBolts.forEach(AbstractArrow::discard);

        Map<Item, Optional<ResourceLocation>> looks = Map.of(
                ModItems.FALCONERS_BOW.get(), Optional.of(Mitofus.id("falconers_arrow")),
                ModItems.GREEN_WICKER_BOW.get(), Optional.of(Mitofus.id("wicker_arrow")),
                Items.BOW, Optional.empty());
        looks.forEach((item, look) -> {
            ItemStack bow = new ItemStack(item);
            for (int shot = 1; shot <= 3; shot++) { // the Green Wicker Bow's third arrow carries its slowness and keeps the look
                net.minecraft.world.entity.projectile.Arrow arrow = new net.minecraft.world.entity.projectile.Arrow(
                        helper.getLevel(), player, new ItemStack(Items.ARROW), bow);
                ((net.minecraft.world.item.BowItem) item).customArrow(arrow, new ItemStack(Items.ARROW), bow);
                helper.assertValueEqual(ArrowLooks.of(arrow), look, item + " arrow " + shot);
            }
            net.minecraft.world.entity.projectile.SpectralArrow spectral = new net.minecraft.world.entity.projectile.SpectralArrow(
                    helper.getLevel(), player, new ItemStack(Items.SPECTRAL_ARROW), bow);
            ((net.minecraft.world.item.BowItem) item).customArrow(spectral, new ItemStack(Items.SPECTRAL_ARROW), bow);
            helper.assertTrue(ArrowLooks.of(spectral).isEmpty(), item + ": a spectral arrow keeps its look");
        });
        helper.succeed();
    }

    /**
     * Each signature proc plays its cue once when it really lands, and never on a failed roll, a rest, a blow by day or
     * an option without a cue: sand on the Dry Amber slow, embers on the Black Heather burn, one bell ring per Bell Mace
     * stun however many enemies it reaches, and lapis sparkles on the Taifa Rodela's night reflection.
     */
    @GameTest(template = TestSupport.EMPTY)
    public static void signatureProcCuesPlayOnlyWhenTheyLand(GameTestHelper helper) {
        ServerPlayer player = TestSupport.fakePlayer(helper);
        Map<String, String> cues = Map.of("slow_on_hit", "sand_grain", "burn_on_hit", "heather_ember");
        cues.forEach((option, cue) -> {
            Zombie target = helper.spawn(EntityType.ZOMBIE, 2, 1, 2);
            var effect = option(helper, option).effect();
            helper.assertTrue(cuesOf(() -> effect.onHit(player, target, 1f, 0f)).isEmpty(), option + ": no cue on a failed roll");
            helper.assertValueEqual(cuesOf(() -> effect.onHit(player, target, 1f, 1f)), List.of(Mitofus.id(cue)), option + " cue");
            target.discard();
        });
        Zombie bleeding = helper.spawn(EntityType.ZOMBIE, 2, 1, 2);
        helper.assertTrue(cuesOf(() -> option(helper, "bleeding").effect().onHit(player, bleeding, 1f, 1f)).isEmpty(),
                "an option without a cue plays none");
        bleeding.discard();

        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.BELL_MACE.get()));
        var ring = option(helper, "bell_stun").effect();
        net.minecraft.world.entity.animal.Pig pig = helper.spawn(EntityType.PIG, 2, 1, 2);
        helper.assertTrue(cuesOf(() -> ring.onHit(player, pig, 1, 3f)).isEmpty(), "no ring when no enemy is stunned");
        pig.discard();
        player.getCooldowns().removeCooldown(ModItems.BELL_MACE.get());
        Zombie target = helper.spawn(EntityType.ZOMBIE, 2, 1, 2);
        Zombie near = helper.spawn(EntityType.ZOMBIE, 3, 1, 2);
        helper.assertValueEqual(cuesOf(() -> ring.onHit(player, target, 1, 3f)), List.of(Mitofus.id("bell_ring")), "one ring for two stuns");
        helper.assertTrue(near.hasEffect(ModEffects.STUNNED), "the neighbour is stunned too");
        helper.assertTrue(cuesOf(() -> ring.onHit(player, target, 1, 3f)).isEmpty(), "no ring while resting");

        Zombie attacker = helper.spawn(EntityType.ZOMBIE, 1, 1, 1);
        TestSupport.inWorld(helper, true, () -> {
            helper.assertTrue(cuesOf(() -> at(helper, 6000, () -> blockWith(helper, player, ModItems.TAIFA_RODELA.get(), attacker, true, 10f)))
                    .isEmpty(), "no sparkle by day");
            List<VfxPayload> night = new ArrayList<>();
            VfxEvents.recording(night::add, () -> at(helper, 18000, () -> blockWith(helper, player, ModItems.TAIFA_RODELA.get(), attacker, true, 10f)));
            helper.assertValueEqual(night.stream().map(VfxPayload::cue).toList(), List.of(Mitofus.id("lapis_sparkle")), "night reflection cue");
            helper.assertValueEqual(night.get(0).source(), player.getId(), "on the shield's holder");
        });
        helper.succeed();
    }

    private static List<ResourceLocation> cuesOf(Runnable body) {
        List<VfxPayload> sent = new ArrayList<>();
        VfxEvents.recording(sent::add, body);
        return sent.stream().map(VfxPayload::cue).toList();
    }

    /**
     * A stun from the Bell Mace starts the same immunity as any other stun: while it lasts the ring stuns nobody who was
     * just stunned, but still stuns a fresh enemy, and once it has passed the same enemy can be stunned again.
     */
    @GameTest(template = TestSupport.EMPTY)
    public static void bellMaceStunStartsTheStunImmunity(GameTestHelper helper) {
        TestSupport.loadAround(helper, new BlockPos(0, 1, 0), 10); // the second enemy stands 9 blocks away
        ServerPlayer player = TestSupport.fakePlayer(helper);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.BELL_MACE.get()));
        var ring = option(helper, "bell_stun").effect();
        Zombie target = helper.spawn(EntityType.ZOMBIE, 2, 1, 2);
        ring.onHit(player, target, 1, 3f);
        helper.assertTrue(target.hasEffect(ModEffects.STUNNED), "stunned by the first ring");
        target.removeEffect(ModEffects.STUNNED);
        player.getCooldowns().removeCooldown(ModItems.BELL_MACE.get());
        helper.assertTrue(cuesOf(() -> ring.onHit(player, target, 1, 3f)).isEmpty(), "no ring on an enemy that is immune");
        helper.assertFalse(target.hasEffect(ModEffects.STUNNED), "not stunned again during the immunity");
        player.getCooldowns().removeCooldown(ModItems.BELL_MACE.get());
        Zombie fresh = helper.spawn(EntityType.ZOMBIE, 2, 1, 9);
        ring.onHit(player, fresh, 1, 3f);
        helper.assertTrue(fresh.hasEffect(ModEffects.STUNNED), "a fresh enemy is stunned");
        target.getPersistentData().remove(StunService.IMMUNE_UNTIL_TAG);
        player.getCooldowns().removeCooldown(ModItems.BELL_MACE.get());
        ring.onHit(player, target, 1, 3f);
        helper.assertTrue(target.hasEffect(ModEffects.STUNNED), "stunned again once the immunity has passed");
        helper.succeed();
    }

    /** After a night reflection the Taifa Rodela blocks as usual but sends nothing back until its rest has passed. */
    @GameTest(template = TestSupport.EMPTY)
    public static void taifaRodelaReflectionRests(GameTestHelper helper) {
        ServerPlayer player = TestSupport.fakePlayer(helper);
        Zombie attacker = helper.spawn(EntityType.ZOMBIE, 2, 1, 2);
        attacker.setHealth(attacker.getMaxHealth());
        float full = attacker.getHealth();
        TestSupport.inWorld(helper, true, () -> {
            at(helper, 18000, () -> blockWith(helper, player, ModItems.TAIFA_RODELA.get(), attacker, true, 10f));
            float afterFirst = attacker.getHealth();
            helper.assertTrue(afterFirst < full, "the first block reflects");
            attacker.invulnerableTime = 0;
            boolean[] blocked = new boolean[1];
            at(helper, 18000, () -> blocked[0] = blockWith(helper, player, ModItems.TAIFA_RODELA.get(), attacker, true, 10f));
            helper.assertTrue(blocked[0], "the shield still blocks while resting");
            TestSupport.assertClose(helper, afterFirst, attacker.getHealth(), "nothing back while resting");
            player.getPersistentData().remove("mitofus_reflect_rest_until");
            attacker.invulnerableTime = 0;
            at(helper, 18000, () -> blockWith(helper, player, ModItems.TAIFA_RODELA.get(), attacker, true, 10f));
            helper.assertTrue(attacker.getHealth() < afterFirst, "reflects again after the rest");
        });
        helper.succeed();
    }

    /** At night the Taifa Rodela sends 20% of a blocked blow back; by day it does not. */
    @GameTest(template = TestSupport.EMPTY)
    public static void taifaRodelaReflectsAtNight(GameTestHelper helper) {
        ServerPlayer player = TestSupport.fakePlayer(helper);
        Zombie attacker = helper.spawn(EntityType.ZOMBIE, 2, 1, 2);
        float full = attacker.getHealth();
        TestSupport.inWorld(helper, true, () -> {
            at(helper, 6000, () -> blockWith(helper, player, ModItems.TAIFA_RODELA.get(), attacker, true, 10f));
            TestSupport.assertClose(helper, full, attacker.getHealth(), "nothing back by day");
            at(helper, 18000, () -> blockWith(helper, player, ModItems.TAIFA_RODELA.get(), attacker, true, 10f));
        });
        helper.assertTrue(attacker.getHealth() < full, "part of the blow came back at night: " + attacker.getHealth());
        helper.succeed();
    }

    /** The Wall Pavise blocks a blow from behind (a plain shield would not) and roots its holder while raised. */
    @GameTest(template = TestSupport.EMPTY)
    public static void wallPaviseBlocksEverySideAndRoots(GameTestHelper helper) {
        ServerPlayer player = TestSupport.fakePlayer(helper);
        Zombie attacker = helper.spawn(EntityType.ZOMBIE, 2, 1, 2);
        TestSupport.inWorld(helper, true, () -> {
            helper.assertTrue(blockWith(helper, player, ModItems.WALL_PAVISE.get(), attacker, false, 4f), "the pavise blocks from behind");
            helper.assertFalse(blockWith(helper, player, Items.SHIELD, attacker, false, 4f), "a plain shield does not");
        });
        ItemStack pavise = new ItemStack(ModItems.WALL_PAVISE.get());
        double speed = player.getAttributeValue(Attributes.MOVEMENT_SPEED);
        ModItems.WALL_PAVISE.get().onUseTick(helper.getLevel(), player, pavise, 10);
        TestSupport.assertClose(helper, 0, player.getAttributeValue(Attributes.MOVEMENT_SPEED), "rooted while raised");
        ModItems.WALL_PAVISE.get().onStopUsing(pavise, player, 10);
        TestSupport.assertClose(helper, speed, player.getAttributeValue(Attributes.MOVEMENT_SPEED), "free again");
        helper.succeed();
    }

    /** Raises {@code shield} in the off hand as if it had been held up for {@code ticks} server ticks (a fake player does not tick). */
    private static void raiseFor(ServerPlayer player, Item shield, int ticks) {
        player.stopUsingItem();
        player.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(shield));
        player.startUsingItem(InteractionHand.OFF_HAND);
        int remaining = ObfuscationReflectionHelper.getPrivateValue(LivingEntity.class, player, "useItemRemaining");
        ObfuscationReflectionHelper.setPrivateValue(LivingEntity.class, player, remaining - ticks, "useItemRemaining");
    }

    /** The vanilla block step of LivingEntity.hurt with every listener; a fake player cannot be hurt, so it stops there. */
    private static boolean blocks(ServerPlayer player, Zombie attacker) {
        DamageSource source = player.damageSources().mobAttack(attacker);
        return CommonHooks.onDamageBlock(player, new DamageContainer(source, 4f), player.isDamageSourceBlocked(source)).getBlocked();
    }

    /**
     * The Leather Adarga blocks after 3 ticks raised, a plain shield after 5: before both, in the 2-tick window only the
     * Adarga, after both, both. It keeps the plain shield's front-only coverage and stops blocking once lowered.
     */
    @GameTest(template = TestSupport.EMPTY)
    public static void leatherAdargaBlocksTwoTicksSooner(GameTestHelper helper) {
        ServerPlayer player = TestSupport.fakePlayer(helper);
        net.minecraft.world.phys.Vec3 at = helper.absoluteVec(new net.minecraft.world.phys.Vec3(2.5, 1, 2.5));
        player.moveTo(at.x, at.y, at.z, 0.0f, 0.0f);
        player.setYHeadRot(0.0f);
        Zombie front = helper.spawn(EntityType.ZOMBIE, 2, 1, 4);
        Zombie behind = helper.spawn(EntityType.ZOMBIE, 2, 1, 0);
        Item adarga = ModItems.LEATHER_ADARGA.get();
        for (int ticks = 0; ticks <= 6; ticks++) {
            raiseFor(player, adarga, ticks);
            helper.assertTrue(blocks(player, front) == ticks >= 3, "adarga after " + ticks + " ticks: " + blocks(player, front));
            raiseFor(player, Items.SHIELD, ticks);
            helper.assertTrue(blocks(player, front) == ticks >= 5, "shield after " + ticks + " ticks: " + blocks(player, front));
        }
        raiseFor(player, adarga, 10);
        helper.assertFalse(blocks(player, behind), "the adarga covers only the front, like a plain shield");
        player.stopUsingItem();
        helper.assertFalse(blocks(player, front), "lowered, it no longer blocks");
        raiseFor(player, adarga, 10);
        player.setItemInHand(InteractionHand.MAIN_HAND, player.getItemInHand(InteractionHand.OFF_HAND));
        player.setItemInHand(InteractionHand.OFF_HAND, ItemStack.EMPTY);
        player.stopUsingItem();
        player.startUsingItem(InteractionHand.MAIN_HAND);
        helper.assertTrue(player.getTicksUsingItem() == 2, "the head start applies in the main hand too: " + player.getTicksUsingItem());
        player.stopUsingItem();
        helper.succeed();
    }

    /**
     * The cudgel and the pavise look worn at 25 % durability left or less (cudgel 500 uses: worn from 125 left; pavise 500:
     * the same), a repair brings the normal look back, and the worn pavise still blocks from every side.
     */
    @GameTest(template = TestSupport.EMPTY)
    public static void cudgelAndPaviseLookWornAtAQuarterDurability(GameTestHelper helper) {
        for (Item item : List.of(ModItems.SHEPHERDS_CUDGEL.get(), ModItems.WALL_PAVISE.get())) {
            ItemStack stack = new ItemStack(item);
            int max = stack.getMaxDamage();
            int quarter = max / 4;
            helper.assertFalse(SignatureDefinition.isWorn(stack), item + " new");
            stack.setDamageValue(max - quarter - 1);
            helper.assertFalse(SignatureDefinition.isWorn(stack), item + " just above 25 %");
            stack.setDamageValue(max - quarter);
            helper.assertTrue(SignatureDefinition.isWorn(stack), item + " at 25 %");
            helper.assertTrue(indexOf(EquipmentTooltip.lines(stack, helper.getLevel().registryAccess(), null), "tooltip.mitofus.worn") >= 0,
                    item + " says it is worn");
            stack.setDamageValue(max - 1);
            helper.assertTrue(SignatureDefinition.isWorn(stack), item + " at 1 use left");
            stack.setDamageValue(max / 2);
            helper.assertFalse(SignatureDefinition.isWorn(stack), item + " repaired to half");
            helper.assertTrue(indexOf(EquipmentTooltip.lines(stack, helper.getLevel().registryAccess(), null), "tooltip.mitofus.worn") < 0,
                    item + " no longer says it is worn");
        }
        ItemStack sword = new ItemStack(Items.IRON_SWORD);
        sword.setDamageValue(sword.getMaxDamage() - 1);
        helper.assertFalse(SignatureDefinition.isWorn(sword), "items without worn_at never look worn");

        ServerPlayer player = TestSupport.fakePlayer(helper);
        Zombie attacker = helper.spawn(EntityType.ZOMBIE, 2, 1, 2);
        ItemStack pavise = new ItemStack(ModItems.WALL_PAVISE.get());
        pavise.setDamageValue(pavise.getMaxDamage() - 1);
        player.setItemInHand(InteractionHand.OFF_HAND, pavise);
        player.startUsingItem(InteractionHand.OFF_HAND);
        TestSupport.inWorld(helper, true, () -> {
            net.neoforged.neoforge.event.entity.living.LivingShieldBlockEvent event = new net.neoforged.neoforge.event.entity.living.LivingShieldBlockEvent(
                    player, new DamageContainer(player.damageSources().mobAttack(attacker), 4f), false);
            NeoForge.EVENT_BUS.post(event);
            helper.assertTrue(event.getBlocked(), "a worn pavise still blocks from behind");
        });
        player.stopUsingItem();
        helper.succeed();
    }

    /** The Falcata ages with the blows it lands (10/20/30% bleeding) and a honeycomb freezes its stage. */
    @GameTest(template = TestSupport.EMPTY)
    public static void falcataAgesWithBlowsUntilWaxed(GameTestHelper helper) {
        ServerPlayer player = TestSupport.fakePlayer(helper);
        ItemStack falcata = new ItemStack(ModItems.RIVERBANK_FALCATA.get());
        player.setItemInHand(InteractionHand.MAIN_HAND, falcata);
        Zombie target = helper.spawn(EntityType.ZOMBIE, 2, 1, 2);
        for (int i = 0; i < 100; i++) {
            NeoForge.EVENT_BUS.post(new LivingDamageEvent.Post(target, new DamageContainer(player.damageSources().playerAttack(player), 1f)));
        }
        helper.assertTrue(SignatureDefinition.agingStage(falcata) == 1, "weathered after 100 blows");
        helper.assertTrue(SignatureDefinition.optionsOf(falcata).equals(List.of(new RolledOption(Mitofus.id("bleeding"), 0.2f))),
                "weathered bleeds 20%: " + SignatureDefinition.optionsOf(falcata));
        ItemStack honeycomb = new ItemStack(Items.HONEYCOMB, 2);
        helper.assertTrue(com.orijua.mitofus.feature.weapon.Aging.tryWax(falcata, honeycomb, net.minecraft.world.inventory.ClickAction.PRIMARY, player),
                "a honeycomb waxes it");
        helper.assertTrue(honeycomb.getCount() == 1, "one honeycomb used");
        helper.assertFalse(com.orijua.mitofus.feature.weapon.Aging.tryWax(falcata, honeycomb, net.minecraft.world.inventory.ClickAction.PRIMARY, player),
                "no second waxing");
        for (int i = 0; i < 300; i++) {
            com.orijua.mitofus.feature.weapon.Aging.hit(falcata);
        }
        helper.assertTrue(SignatureDefinition.agingStage(falcata) == 1, "waxed: the stage stays");
        helper.succeed();
    }

    /** The Riverbank Harness ages with blows taken: more armor and its weathered look. */
    @GameTest(template = TestSupport.EMPTY)
    public static void harnessAgesWithBlowsTaken(GameTestHelper helper) {
        ServerPlayer player = TestSupport.fakePlayer(helper);
        ItemStack chest = new ItemStack(ModItems.RIVERBANK_HARNESS_CHESTPLATE.get());
        player.setItemSlot(EquipmentSlot.CHEST, chest);
        Zombie attacker = helper.spawn(EntityType.ZOMBIE, 2, 1, 2);
        for (int i = 0; i < 300; i++) {
            NeoForge.EVENT_BUS.post(new LivingDamageEvent.Post(player, new DamageContainer(player.damageSources().mobAttack(attacker), 1f)));
        }
        ItemStack worn = player.getItemBySlot(EquipmentSlot.CHEST);
        helper.assertTrue(SignatureDefinition.agingStage(worn) == 2, "oxidized after 300 blows");
        helper.assertTrue(SignatureDefinition.optionsOf(worn).equals(List.of(new RolledOption(Mitofus.id("armor_bonus"), 1f))),
                "oxidized: +1 armor");
        var texture = ModItems.RIVERBANK_HARNESS_CHESTPLATE.get().getArmorTexture(worn, player, EquipmentSlot.CHEST, null, false);
        helper.assertTrue(texture.getPath().equals("textures/models/armor/riverbank_harness_oxidized_layer_1.png"), "look: " + texture);
        helper.succeed();
    }

    /** The Green Wicker Bow draws 20% faster and every third arrow slows. */
    @GameTest(template = TestSupport.EMPTY)
    public static void greenWickerBowDrawsFastAndMarks(GameTestHelper helper) {
        ServerPlayer player = TestSupport.fakePlayer(helper);
        ItemStack bow = new ItemStack(ModItems.GREEN_WICKER_BOW.get());
        com.orijua.mitofus.feature.weapon.SignatureBowItem item = ModItems.GREEN_WICKER_BOW.get();
        for (int shot = 1; shot <= 3; shot++) {
            net.minecraft.world.entity.projectile.Arrow arrow = new net.minecraft.world.entity.projectile.Arrow(
                    helper.getLevel(), player, new ItemStack(Items.ARROW), bow);
            item.customArrow(arrow, new ItemStack(Items.ARROW), bow);
            boolean marked = arrow.getPickupItemStackOrigin().getOrDefault(DataComponents.POTION_CONTENTS,
                    net.minecraft.world.item.alchemy.PotionContents.EMPTY).hasEffects();
            helper.assertTrue(marked == (shot == 3), "arrow " + shot + " marked: " + marked);
        }
        player.setItemInHand(InteractionHand.MAIN_HAND, bow);
        player.getInventory().add(new ItemStack(Items.ARROW, 8));
        item.releaseUsing(bow, helper.getLevel(), player, item.getUseDuration(bow, player) - 17);
        List<AbstractArrow> shots = helper.getLevel().getEntitiesOfClass(AbstractArrow.class, new AABB(player.blockPosition()).inflate(8));
        helper.assertTrue(shots.size() == 1 && shots.get(0).isCritArrow(), "17 ticks are a full draw: " + shots);
        shots.forEach(AbstractArrow::discard);
        helper.succeed();
    }

    /** A fully drawn Falconer's arrow marks the creature aimed at, and steering turns toward it a little each tick. */
    @GameTest(template = TestSupport.EMPTY)
    public static void falconersBowMarksTheTarget(GameTestHelper helper) {
        ServerPlayer player = TestSupport.fakePlayer(helper); // looks towards +Z
        // The zombie stands inside the 3x3x3 template (outside it, its chunk may not be reachable yet), two blocks ahead;
        // the player looks down at its middle, so it sits inside the aiming cone.
        helper.spawn(EntityType.ZOMBIE, 0, 1, 2);
        player.setXRot((float) Math.toDegrees(Math.atan2(player.getEyeHeight() - EntityType.ZOMBIE.getHeight() / 2, 2)));
        ItemStack bow = new ItemStack(ModItems.FALCONERS_BOW.get());
        net.minecraft.world.entity.projectile.Arrow arrow = new net.minecraft.world.entity.projectile.Arrow(
                helper.getLevel(), player, new ItemStack(Items.ARROW), bow);
        arrow.setCritArrow(true);
        ModItems.FALCONERS_BOW.get().customArrow(arrow, new ItemStack(Items.ARROW), bow);
        helper.assertTrue(com.orijua.mitofus.feature.weapon.HomingArrows.isHoming(arrow), "the zombie ahead is marked");
        net.minecraft.world.entity.projectile.Arrow loose = new net.minecraft.world.entity.projectile.Arrow(
                helper.getLevel(), player, new ItemStack(Items.ARROW), bow);
        ModItems.FALCONERS_BOW.get().customArrow(loose, new ItemStack(Items.ARROW), bow);
        helper.assertFalse(com.orijua.mitofus.feature.weapon.HomingArrows.isHoming(loose), "a weak shot flies straight");
        net.minecraft.world.phys.Vec3 turned = com.orijua.mitofus.feature.weapon.HomingArrows.steer(
                new net.minecraft.world.phys.Vec3(0, 0, 2), new net.minecraft.world.phys.Vec3(1, 0, 0), 0.15);
        TestSupport.assertClose(helper, 2, turned.length(), "same speed");
        TestSupport.assertClose(helper, 0.15, Math.atan2(turned.x, turned.z), "turned by the turn rate");
        arrow.discard();
        loose.discard();
        helper.succeed();
    }

    // ---- Equipment tooltip: signature lines ----

    /** The first top-level line holding a translatable with {@code key} (searched through the siblings), or -1. */
    private static int indexOf(List<Component> lines, String key) {
        for (int i = 0; i < lines.size(); i++) {
            if (holds(lines.get(i), c -> c.getContents() instanceof TranslatableContents t && t.getKey().equals(key))) {
                return i;
            }
        }
        return -1;
    }

    private static boolean holds(Component line, Predicate<Component> test) {
        return test.test(line) || line.getSiblings().stream().anyMatch(sibling -> holds(sibling, test));
    }

    private static boolean green(Component part) {
        return TextColor.fromLegacyFormat(ChatFormatting.GREEN).equals(part.getStyle().getColor());
    }

    /** A signature line carries its label (not only a color) and its effect in green, like a bonus in force. */
    private static boolean isSignatureLine(Component line, String effectKey) {
        return line.getSiblings().size() == 3
                && line.getSiblings().get(0).getContents() instanceof TranslatableContents label
                && label.getKey().equals("tooltip.mitofus.signature")
                && green(line.getSiblings().get(2))
                && holds(line.getSiblings().get(2), c -> c.getContents() instanceof TranslatableContents t && t.getKey().equals(effectKey));
    }

    /** Order of the effects block: signature effects, then rolled bonuses, then aging and wax, then requirements. */
    @GameTest(template = TestSupport.EMPTY)
    public static void signatureEffectsLeadTheTooltipAndAgingFollows(GameTestHelper helper) {
        ServerPlayer player = TestSupport.fakePlayer(helper);
        ItemStack falcata = new ItemStack(ModItems.RIVERBANK_FALCATA.get());
        falcata.set(ModDataComponents.ITEM_OPTIONS, List.of(new RolledOption(Mitofus.id("sharpness"), 2f)));
        falcata.set(ModDataComponents.AGING, new AgingState(3, true));
        falcata.set(ModDataComponents.REQUIREMENTS, new EquipRequirements(1, Map.of()));
        List<Component> lines = EquipmentTooltip.lines(falcata, helper.getLevel().registryAccess(), player);
        List<RolledOption> own = SignatureDefinition.optionsOf(falcata);
        helper.assertFalse(own.isEmpty(), "the falcata has signature effects");
        int signature = indexOf(lines, "tooltip.mitofus.signature");
        int rolled = indexOf(lines, "option.mitofus.sharpness");
        int aging = indexOf(lines, "tooltip.mitofus.aging");
        int waxed = indexOf(lines, "tooltip.mitofus.waxed");
        int requires = indexOf(lines, "tooltip.mitofus.requires");
        helper.assertTrue(signature >= 0 && signature < rolled && rolled < aging && aging < waxed && waxed < requires,
                "order signature " + signature + " < rolled " + rolled + " < aging " + aging + " < waxed " + waxed
                        + " < requires " + requires + ": " + lines);
        helper.assertTrue(isSignatureLine(lines.get(signature), "option.mitofus." + own.get(0).option().getPath()),
                "labelled, green signature line: " + lines.get(signature));
        helper.assertTrue(lines.get(rolled).getString().startsWith("  ") && lines.get(signature).getString().startsWith("  "),
                "both indented like bonuses: " + lines);
        helper.succeed();
    }

    /** Signature effects show before appraisal; rolled bonuses keep their rules: hidden, then dimmed, then green. */
    @GameTest(template = TestSupport.EMPTY)
    public static void signatureEffectsShowBeforeAndAfterAppraisal(GameTestHelper helper) {
        ItemStack sword = new ItemStack(ModItems.DRY_AMBER_SWORD.get());
        sword.set(ModDataComponents.ITEM_RATING, ItemRating.RARE);
        sword.set(ModDataComponents.ITEM_OPTIONS, List.of(new RolledOption(Mitofus.id("sharpness"), 2f),
                new RolledOption(Mitofus.id("guadalete_agility"), 1f)));
        AppraisalService.markUnappraised(sword, RandomSource.create(7L));

        sword.set(ModDataComponents.APPRAISAL, new Appraisal(sword.get(ModDataComponents.APPRAISAL).seed(), List.of()));
        List<Component> hidden = EquipmentTooltip.lines(sword, helper.getLevel().registryAccess(), null);
        int signature = indexOf(hidden, "tooltip.mitofus.signature");
        helper.assertTrue(signature >= 0 && isSignatureLine(hidden.get(signature), "option.mitofus.slow_on_hit"),
                "signature shown and in force while unappraised: " + hidden);
        helper.assertTrue(indexOf(hidden, "option.mitofus.sharpness") < 0 && indexOf(hidden, "option.mitofus.guadalete_agility") < 0,
                "hidden rolls stay hidden: " + hidden);

        sword.set(ModDataComponents.APPRAISAL, new Appraisal(sword.get(ModDataComponents.APPRAISAL).seed(),
                List.of(AppraisalRules.optionKey(0))));
        List<Component> partly = EquipmentTooltip.lines(sword, helper.getLevel().registryAccess(), null);
        int revealed = indexOf(partly, "option.mitofus.sharpness");
        helper.assertTrue(revealed > indexOf(partly, "tooltip.mitofus.signature"), "the revealed roll follows the signature: " + partly);
        helper.assertTrue(TextColor.fromLegacyFormat(ChatFormatting.DARK_GRAY).equals(partly.get(revealed).getStyle().getColor()),
                "a revealed roll is dimmed until appraised: " + partly.get(revealed));
        helper.assertTrue(indexOf(partly, "option.mitofus.guadalete_agility") < 0, "the other roll stays hidden");
        helper.assertTrue(isSignatureLine(partly.get(indexOf(partly, "tooltip.mitofus.signature")), "option.mitofus.slow_on_hit"),
                "the signature is not dimmed");

        AppraisalService.appraiseFully(sword);
        List<Component> appraised = EquipmentTooltip.lines(sword, helper.getLevel().registryAccess(), null);
        int sharp = indexOf(appraised, "option.mitofus.sharpness");
        int agility = indexOf(appraised, "option.mitofus.guadalete_agility");
        int own = indexOf(appraised, "tooltip.mitofus.signature");
        helper.assertTrue(own >= 0 && own < sharp && sharp < agility, "signature first, then the rolls in order: " + appraised);
        helper.assertTrue(green(appraised.get(sharp)) && green(appraised.get(agility)), "rolls in force are green");
        helper.succeed();
    }

    /** The bows and the crossbow explain their own rules, with units and singular or plural. */
    @GameTest(template = TestSupport.EMPTY)
    public static void bowAndCrossbowSignatureRulesAreSpelledOut(GameTestHelper helper) {
        var registries = helper.getLevel().registryAccess();
        List<Component> wicker = EquipmentTooltip.lines(new ItemStack(ModItems.GREEN_WICKER_BOW.get()), registries, null);
        helper.assertTrue(isSignatureLine(wicker.get(indexOf(wicker, "tooltip.mitofus.signature_draw.faster")),
                "tooltip.mitofus.signature_draw.faster") && wicker.get(indexOf(wicker, "tooltip.mitofus.signature_draw.faster"))
                .getString().contains("20%"), "draw speed: " + wicker);
        int mark = indexOf(wicker, "tooltip.mitofus.signature_mark");
        helper.assertTrue(mark >= 0 && wicker.get(mark).toString().contains(ModEffects.SLOWED.value().getDescriptionId()),
                "mark names its effect: " + wicker);
        List<Component> falconer = EquipmentTooltip.lines(new ItemStack(ModItems.FALCONERS_BOW.get()), registries, null);
        helper.assertTrue(indexOf(falconer, "tooltip.mitofus.signature_homing") >= 0, "homing: " + falconer);
        List<Component> crossbow = EquipmentTooltip.lines(new ItemStack(ModItems.WATCHTOWER_CROSSBOW.get()), registries, null);
        int pierce = indexOf(crossbow, "tooltip.mitofus.signature_piercing.one");
        int charge = indexOf(crossbow, "tooltip.mitofus.signature_charge.slower");
        helper.assertTrue(pierce >= 0 && indexOf(crossbow, "tooltip.mitofus.signature_piercing.many") < 0, "one extra enemy, singular");
        helper.assertTrue(charge > pierce && holds(crossbow.get(charge), c -> c.getContents() instanceof TranslatableContents t
                && t.getKey().equals("tooltip.mitofus.signature_charge.slower") && t.getArgs()[0].equals("0.25")),
                "load time in seconds with a decimal point: " + crossbow);
        helper.succeed();
    }

    /** The greatsword: iron-level damage like the other named swords, a slower swing, and its sweep rule in the tooltip. */
    @GameTest(template = TestSupport.EMPTY)
    public static void greatswordSwingsSlowerAndShowsItsSweep(GameTestHelper helper) {
        ItemStack greatsword = new ItemStack(ModItems.MESNADERO_GREATSWORD.get());
        ItemStack sword = new ItemStack(ModItems.TAIFA_SWORD.get());
        helper.assertTrue(modifier(greatsword, Attributes.ATTACK_DAMAGE) == modifier(sword, Attributes.ATTACK_DAMAGE),
                "same damage as a named sword");
        helper.assertTrue(modifier(greatsword, Attributes.ATTACK_SPEED) < modifier(sword, Attributes.ATTACK_SPEED),
                "a slower swing: " + modifier(greatsword, Attributes.ATTACK_SPEED));
        helper.assertTrue(greatsword.is(net.minecraft.tags.ItemTags.SWORDS), "a sword, so sword skills accept it");
        List<Component> lines = EquipmentTooltip.lines(greatsword, helper.getLevel().registryAccess(), null);
        helper.assertTrue(lines.stream().anyMatch(line -> line.toString().contains("tooltip.mitofus.signature_sweep")
                && line.toString().contains("tooltip.mitofus.signature")), "tooltip: " + lines);
        helper.succeed();
    }

    private static double modifier(ItemStack stack, net.minecraft.core.Holder<net.minecraft.world.entity.ai.attributes.Attribute> attribute) {
        return stack.getOrDefault(DataComponents.ATTRIBUTE_MODIFIERS, net.minecraft.world.item.component.ItemAttributeModifiers.EMPTY)
                .modifiers().stream().filter(entry -> entry.attribute().equals(attribute))
                .mapToDouble(entry -> entry.modifier().amount()).sum();
    }
}
