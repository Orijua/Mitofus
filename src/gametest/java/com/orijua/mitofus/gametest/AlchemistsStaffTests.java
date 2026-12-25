package com.orijua.mitofus.gametest;

import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import com.orijua.mitofus.Mitofus;
import com.orijua.mitofus.core.registry.Definitions;
import com.orijua.mitofus.core.registry.ModAttachments;
import com.orijua.mitofus.core.registry.ModDataComponents;
import com.orijua.mitofus.core.registry.ModDatapackRegistries;
import com.orijua.mitofus.core.registry.ModItems;
import com.orijua.mitofus.feature.effect.Effect;
import com.orijua.mitofus.feature.effect.EffectContext;
import com.orijua.mitofus.feature.effect.EffectSource;
import com.orijua.mitofus.feature.effect.ProjectileElement;
import com.orijua.mitofus.feature.effect.SpellBolt;
import com.orijua.mitofus.feature.equipment.EquipmentTooltip;
import com.orijua.mitofus.feature.equipment.SignatureDefinition;
import com.orijua.mitofus.feature.mob.MobLevel;
import com.orijua.mitofus.feature.progression.PlayerStats;
import com.orijua.mitofus.feature.vfx.VfxEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.IntTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.projectile.Fireball;
import net.minecraft.world.entity.projectile.SmallFireball;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * The Alchemist's Staff: its flask is filled, changed and emptied from the off-hand bucket, and gives Water or Fire to Flame
 * Bolt, the one neutral mage spell, read at the cast. Without a full flask in the main hand nothing changes.
 */
@GameTestHolder(Mitofus.MODID)
@PrefixGameTestTemplate(false)
public final class AlchemistsStaffTests {
    private static final ResourceLocation WATER = Mitofus.id("water");
    private static final ResourceLocation FIRE = Mitofus.id("fire");
    private static final ResourceLocation EARTH = Mitofus.id("earth");
    private static final EffectSource SKILL = EffectSource.skill(Mitofus.id("flame_bolt"), Component.literal("test"));

    private AlchemistsStaffTests() {
    }

    /** The staff with {@code element} in its flask; null = empty. */
    private static ItemStack staff(ResourceLocation element) {
        ItemStack staff = new ItemStack(ModItems.ALCHEMISTS_STAFF.get());
        if (element != null) {
            staff.set(ModDataComponents.FLASK, element);
        }
        return staff;
    }

    private static ServerPlayer player(GameTestHelper helper, GameType mode, ItemStack mainHand, ItemStack offHand) {
        ServerPlayer player = TestSupport.fakePlayer(helper);
        player.gameMode.changeGameModeForPlayer(mode);
        player.getInventory().clearContent();
        player.setItemInHand(InteractionHand.MAIN_HAND, mainHand);
        player.setItemInHand(InteractionHand.OFF_HAND, offHand);
        return player;
    }

    // ---- The flask

    /** A right click on the floor as the client sends it: each hand on the block, then in the air, until one takes the click. */
    private static void sneakClick(GameTestHelper helper, ServerPlayer player) {
        player.setShiftKeyDown(true);
        player.setXRot(90.0f);
        BlockPos floor = helper.absolutePos(new BlockPos(0, 0, 0));
        BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(floor).add(0, 0.5, 0), Direction.UP, floor, false);
        for (InteractionHand hand : InteractionHand.values()) {
            if (player.gameMode.useItemOn(player, helper.getLevel(), player.getItemInHand(hand), hand, hit).consumesAction()
                    || player.gameMode.useItem(player, helper.getLevel(), player.getItemInHand(hand), hand).consumesAction()) {
                return;
            }
        }
    }

    private static void offHand(ServerPlayer player, Item item) {
        player.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(item));
    }

    private static void expect(GameTestHelper helper, ServerPlayer player, ResourceLocation flask, Item offHand, String when) {
        helper.assertTrue(java.util.Objects.equals(player.getMainHandItem().get(ModDataComponents.FLASK), flask),
                when + ": flask holds " + player.getMainHandItem().get(ModDataComponents.FLASK));
        helper.assertTrue(player.getOffhandItem().is(offHand) && player.getOffhandItem().getCount() == 1, when + ": off hand " + player.getOffhandItem());
        helper.assertTrue(helper.getBlockState(new BlockPos(0, 1, 0)).isAir(), when + ": no liquid in the world");
    }

    private static int buckets(ServerPlayer player) {
        return player.getInventory().countItem(Items.BUCKET);
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void fillingChangingAndEmptyingInSurvival(GameTestHelper helper) {
        helper.setBlock(0, 0, 0, Blocks.STONE);
        ServerPlayer player = player(helper, GameType.SURVIVAL, staff(null), new ItemStack(Items.WATER_BUCKET));
        sneakClick(helper, player);
        expect(helper, player, WATER, Items.BUCKET, "water fills it");
        helper.assertTrue(buckets(player) == 1, "exactly one empty bucket back: " + buckets(player));
        offHand(player, Items.WATER_BUCKET);
        sneakClick(helper, player);
        expect(helper, player, WATER, Items.WATER_BUCKET, "the same liquid again spends nothing");
        offHand(player, Items.LAVA_BUCKET);
        sneakClick(helper, player);
        expect(helper, player, FIRE, Items.BUCKET, "lava changes it");
        helper.assertTrue(buckets(player) == 1, "one empty bucket back: " + buckets(player));
        sneakClick(helper, player);
        expect(helper, player, null, Items.BUCKET, "an empty bucket empties it and stays empty");
        sneakClick(helper, player);
        expect(helper, player, null, Items.BUCKET, "emptying it again changes nothing");
        helper.succeed();
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void creativeSwapsNoBucket(GameTestHelper helper) {
        helper.setBlock(0, 0, 0, Blocks.STONE);
        ServerPlayer player = player(helper, GameType.CREATIVE, staff(null), new ItemStack(Items.WATER_BUCKET));
        sneakClick(helper, player);
        expect(helper, player, WATER, Items.WATER_BUCKET, "creative water");
        offHand(player, Items.LAVA_BUCKET);
        sneakClick(helper, player);
        expect(helper, player, FIRE, Items.LAVA_BUCKET, "creative lava");
        helper.assertTrue(buckets(player) == 0, "no bucket given");
        helper.succeed();
    }

    /** Stacked buckets (as other mods allow) with no free slot: the empty one drops at the player's feet. */
    @GameTest(template = TestSupport.EMPTY)
    public static void aFullInventoryLosesNothing(GameTestHelper helper) {
        helper.setBlock(0, 0, 0, Blocks.STONE);
        ServerPlayer player = player(helper, GameType.SURVIVAL, staff(null), new ItemStack(Items.WATER_BUCKET));
        for (int slot = 0; slot < player.getInventory().items.size(); slot++) {
            if (player.getInventory().items.get(slot).isEmpty()) {
                player.getInventory().items.set(slot, new ItemStack(Items.STONE, 64));
            }
        }
        sneakClick(helper, player);
        expect(helper, player, WATER, Items.BUCKET, "a full inventory: the bucket comes back in the hand");
        player.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(Items.LAVA_BUCKET, 2));
        sneakClick(helper, player);
        helper.assertTrue(player.getOffhandItem().is(Items.LAVA_BUCKET) && player.getOffhandItem().getCount() == 1, "one of two spent");
        List<ItemEntity> dropped = helper.getLevel().getEntitiesOfClass(ItemEntity.class, player.getBoundingBox().inflate(3),
                item -> item.getItem().is(Items.BUCKET));
        helper.assertTrue(dropped.size() == 1 && dropped.get(0).getItem().getCount() == 1, "the empty bucket is dropped: " + dropped);
        dropped.forEach(ItemEntity::discard);
        helper.succeed();
    }

    /** Standing, or with the staff in the off hand, the flask is not touched; the same click with a sword places the water. */
    @GameTest(template = TestSupport.EMPTY)
    public static void onlySneakingWithTheStaffInTheMainHandFills(GameTestHelper helper) {
        ServerPlayer player = player(helper, GameType.SURVIVAL, staff(null), new ItemStack(Items.WATER_BUCKET));
        player.setShiftKeyDown(false);
        player.gameMode.useItem(player, helper.getLevel(), player.getMainHandItem(), InteractionHand.MAIN_HAND);
        expect(helper, player, null, Items.WATER_BUCKET, "standing");
        player = player(helper, GameType.SURVIVAL, new ItemStack(Items.WATER_BUCKET), staff(null));
        player.setShiftKeyDown(true);
        player.gameMode.useItem(player, helper.getLevel(), player.getOffhandItem(), InteractionHand.OFF_HAND);
        helper.assertTrue(!player.getOffhandItem().has(ModDataComponents.FLASK) && player.getMainHandItem().is(Items.WATER_BUCKET), "off hand");
        helper.setBlock(0, 0, 0, Blocks.STONE);
        player = player(helper, GameType.SURVIVAL, new ItemStack(Items.IRON_SWORD), new ItemStack(Items.WATER_BUCKET));
        sneakClick(helper, player);
        helper.assertTrue(player.getOffhandItem().is(Items.BUCKET) && helper.getBlockState(new BlockPos(0, 1, 0)).is(Blocks.WATER),
                "with a sword the same click places the water, so the staff is what stops it");
        helper.setBlock(0, 1, 0, Blocks.AIR);
        helper.succeed();
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void theFlaskIsSavedWithTheItem(GameTestHelper helper) {
        HolderLookup.Provider registries = helper.getLevel().registryAccess();
        for (ResourceLocation element : List.of(WATER, FIRE)) {
            helper.assertTrue(ItemStack.matches(ItemStack.parse(registries, staff(element).save(registries)).orElseThrow(), staff(element)), "saved " + element);
        }
        // Dropped: an item entity also changes dimension through its saved data.
        ItemEntity dropped = new ItemEntity(helper.getLevel(), 0, 0, 0, staff(WATER));
        CompoundTag saved = dropped.saveWithoutId(new CompoundTag());
        ItemEntity loaded = new ItemEntity(EntityType.ITEM, helper.getLevel());
        loaded.load(saved);
        helper.assertTrue(WATER.equals(loaded.getItem().get(ModDataComponents.FLASK)), "dropped: " + loaded.getItem());
        // Stored.
        helper.setBlock(1, 1, 1, Blocks.CHEST);
        ChestBlockEntity chest = helper.getBlockEntity(new BlockPos(1, 1, 1));
        chest.setItem(0, staff(FIRE));
        CompoundTag stored = chest.saveWithoutMetadata(registries);
        chest.clearContent();
        chest.loadWithComponents(stored, registries);
        helper.assertTrue(FIRE.equals(chest.getItem(0).get(ModDataComponents.FLASK)), "stored: " + chest.getItem(0));
        chest.clearContent();
        // Unknown or unreadable values: the staff still loads, and its flask is empty.
        for (Tag bad : List.of(StringTag.valueOf("mitofus:shadow"), StringTag.valueOf("Not an id!"), IntTag.valueOf(3))) {
            CompoundTag tag = (CompoundTag) staff(WATER).save(registries);
            tag.getCompound("components").put("mitofus:flask", bad);
            ItemStack stack = ItemStack.parse(registries, tag).orElseThrow();
            helper.assertTrue(stack.is(ModItems.ALCHEMISTS_STAFF.get()) && SignatureDefinition.flaskFill(stack).isEmpty(), bad + " loads as empty");
        }
        helper.assertTrue(SignatureDefinition.flaskFill(staff(null)).isEmpty(), "no value is empty");
        helper.succeed();
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void theTooltipAlwaysNamesTheFlask(GameTestHelper helper) {
        for (ResourceLocation element : new ResourceLocation[] {null, WATER, FIRE}) {
            String lines = EquipmentTooltip.lines(staff(element), helper.getLevel().registryAccess(), null).toString();
            String expected = element == null ? "tooltip.mitofus.flask.empty" : "element.mitofus." + element.getPath();
            helper.assertTrue(lines.contains("tooltip.mitofus.signature_flask") && lines.contains("'tooltip.mitofus.flask'")
                    && lines.contains(expected), expected + " in " + lines);
            helper.assertTrue(lines.contains("tooltip.mitofus.flask.burn") == FIRE.equals(element), "only lava names its burn: " + lines);
        }
        helper.succeed();
    }

    /** The shipped liquids, and what a datapack may not write. */
    @GameTest(template = TestSupport.EMPTY)
    public static void theSignatureListsWaterAndLava(GameTestHelper helper) {
        List<SignatureDefinition.Fill> fills = SignatureDefinition.of(ModItems.ALCHEMISTS_STAFF.get())
                .flatMap(SignatureDefinition::flask).orElseThrow().fills();
        helper.assertTrue(fills.size() == 2 && fills.get(0).bucket() == Items.WATER_BUCKET && fills.get(0).element().equals(WATER)
                && !fills.get(0).ignites() && fills.get(1).bucket() == Items.LAVA_BUCKET && fills.get(1).element().equals(FIRE)
                && fills.get(1).ignites() && fills.get(1).vfx().isEmpty(), "shipped liquids: " + fills);
        String water = "{\"bucket\": \"minecraft:water_bucket\", \"element\": \"mitofus:water\"}";
        helper.assertTrue(parses("{\"fills\": [" + water + "]}"), "one liquid");
        helper.assertFalse(parses("{\"fills\": [" + water + "," + water + "]}"), "one bucket twice");
        helper.assertFalse(parses("{\"fills\": [" + water.replace("water_bucket", "bucket") + "]}"), "the empty bucket");
        helper.succeed();
    }

    private static boolean parses(String json) {
        return SignatureDefinition.Flask.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString(json)).result().isPresent();
    }

    // ---- The spell

    private static List<Effect> effects(GameTestHelper helper, String skill) {
        return Definitions.get(helper.getLevel(), ModDatapackRegistries.SKILL, Mitofus.id(skill)).orElseThrow().effects();
    }

    private static List<ResourceLocation> cast(GameTestHelper helper, ServerPlayer player, String skill) {
        List<ResourceLocation> cues = new ArrayList<>();
        VfxEvents.recording(payload -> cues.add(payload.cue()),
                () -> effects(helper, skill).forEach(effect -> effect.apply(EffectContext.of(player, SKILL, PlayerStats.DEFAULT))));
        return cues;
    }

    private static List<Fireball> bolts(GameTestHelper helper, ServerPlayer player) {
        return helper.getLevel().getEntitiesOfClass(Fireball.class, new AABB(player.blockPosition()).inflate(20), bolt -> bolt.getOwner() == player);
    }

    /** Casts Flame Bolt and keeps only its straight bolt. */
    private static Fireball bolt(GameTestHelper helper, ServerPlayer player) {
        cast(helper, player, "flame_bolt");
        List<Fireball> bolts = bolts(helper, player);
        helper.assertTrue(bolts.size() == 3, "three bolts: " + bolts.size());
        Fireball straight = bolts.stream().min(java.util.Comparator.comparingDouble(bolt -> Math.abs(bolt.getDeltaMovement().x))).orElseThrow();
        bolts.stream().filter(bolt -> bolt != straight).forEach(Fireball::discard);
        return straight;
    }

    /** Flies {@code bolt} until it hits something, and returns the cues of the hit. */
    private static List<ResourceLocation> fly(GameTestHelper helper, Fireball bolt) {
        List<ResourceLocation> cues = new ArrayList<>();
        VfxEvents.recording(payload -> cues.add(payload.cue()), () -> {
            for (int i = 0; i < 60 && !bolt.isRemoved(); i++) {
                bolt.tick();
            }
        });
        helper.assertTrue(bolt.isRemoved(), "the bolt hits");
        return cues;
    }

    /** An unarmored mob in front of the player, of {@code element} (null = neutral). */
    private static Mob target(GameTestHelper helper, EntityType<? extends Mob> type, ResourceLocation element) {
        Mob mob = helper.spawn(type, new Vec3(0.5, 1, 2.5));
        mob.setNoAi(true);
        mob.getAttribute(Attributes.ARMOR).setBaseValue(0);
        mob.setData(ModAttachments.MOB_LEVEL, new MobLevel(0, false, Optional.ofNullable(element)));
        return mob;
    }

    private static double advantage(GameTestHelper helper, ResourceLocation element) {
        return Definitions.get(helper.getLevel(), ModDatapackRegistries.ELEMENT_TYPE, element).orElseThrow().advantage();
    }

    /** How long the lava flask's bolts burn what they hurt, from the shipped signature. */
    private static int lavaBurnTicks() {
        return SignatureDefinition.flaskFill(staff(FIRE)).orElseThrow().burnSeconds() * 20;
    }

    private static double disadvantage(GameTestHelper helper, ResourceLocation element) {
        return Definitions.get(helper.getLevel(), ModDatapackRegistries.ELEMENT_TYPE, element).orElseThrow().disadvantage();
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void flameBoltTakesTheFlasksElementAndItsMatchupOnce(GameTestHelper helper) {
        ResourceLocation weak = Mitofus.id("matchup/weak");
        record Case(ResourceLocation flask, ResourceLocation target, double multiplier, ResourceLocation cue) {
        }
        List<Case> cases = List.of(
                new Case(WATER, null, 1.0, null),
                new Case(WATER, FIRE, 1.0 + advantage(helper, WATER), Mitofus.id("matchup/strong_water")),
                new Case(WATER, EARTH, 1.0, null),
                new Case(FIRE, null, 1.0, null),
                new Case(FIRE, EARTH, 1.0 + advantage(helper, FIRE), Mitofus.id("matchup/strong_fire")),
                new Case(FIRE, WATER, 1.0 - disadvantage(helper, FIRE), weak));
        for (Case c : cases) {
            ServerPlayer player = player(helper, GameType.SURVIVAL, staff(c.flask()), ItemStack.EMPTY);
            Mob target = target(helper, EntityType.ZOMBIE, c.target());
            Fireball bolt = bolt(helper, player);
            helper.assertTrue(ProjectileElement.of(bolt).equals(Optional.of(c.flask())), c + ": carries " + ProjectileElement.of(bolt));
            List<ResourceLocation> cues = fly(helper, bolt);
            double lost = target.getMaxHealth() - target.getHealth();
            helper.assertTrue(Math.abs(lost - 5.0 * c.multiplier()) < 0.001, c + ": expected " + 5.0 * c.multiplier() + ", lost " + lost);
            helper.assertTrue(target.isOnFire() == c.flask().equals(FIRE), c + ": on fire " + target.isOnFire());
            helper.assertTrue(!c.flask().equals(FIRE) || target.getRemainingFireTicks() == lavaBurnTicks(), c + ": burns " + target.getRemainingFireTicks());
            helper.assertTrue(cues.contains(Mitofus.id(c.flask().getPath() + "_impact")), c + ": hit cue in " + cues);
            helper.assertTrue(cues.stream().filter(cue -> cue.getPath().startsWith("matchup/")).toList()
                    .equals(c.cue() == null ? List.of() : List.of(c.cue())), c + ": matchup cue once in " + cues);
            helper.assertTrue(WATER.equals(c.flask()) == bolt instanceof SpellBolt, c + ": kind of bolt " + bolt);
            helper.assertTrue(c.flask().equals(player.getMainHandItem().get(ModDataComponents.FLASK)), c + ": casting does not drain the flask");
            target.discard();
        }
        helper.succeed();
    }

    /** Water reaches a creature that is immune to fire. */
    @GameTest(template = TestSupport.EMPTY)
    public static void aWaterBoltHurtsAFireproofCreature(GameTestHelper helper) {
        Mob blaze = target(helper, EntityType.BLAZE, FIRE);
        fly(helper, bolt(helper, player(helper, GameType.SURVIVAL, staff(WATER), ItemStack.EMPTY)));
        double lost = blaze.getMaxHealth() - blaze.getHealth();
        helper.assertTrue(Math.abs(lost - 5.0 * (1.0 + advantage(helper, WATER))) < 0.001, "lost " + lost);
        blaze.discard();
        helper.succeed();
    }

    /** On blocks: Water lights neither the block nor a campfire; Fire and the plain spell still do. */
    @GameTest(template = TestSupport.EMPTY)
    public static void onlyWaterBoltsLeaveBlocksUnlit(GameTestHelper helper) {
        BlockPos wall = new BlockPos(0, 2, 2);
        for (ResourceLocation flask : new ResourceLocation[] {WATER, FIRE, null}) {
            boolean burns = !WATER.equals(flask);
            helper.setBlock(wall, Blocks.OAK_PLANKS);
            fly(helper, bolt(helper, player(helper, GameType.SURVIVAL, staff(flask), ItemStack.EMPTY)));
            helper.assertTrue(helper.getBlockState(wall.north()).is(Blocks.FIRE) == burns, flask + ": fire " + helper.getBlockState(wall.north()));
            helper.setBlock(wall.north(), Blocks.AIR);
            helper.setBlock(wall, Blocks.CAMPFIRE.defaultBlockState().setValue(CampfireBlock.LIT, false));
            ServerPlayer player = player(helper, GameType.SURVIVAL, staff(flask), ItemStack.EMPTY);
            player.setPos(player.getX(), player.getY() - 0.45, player.getZ()); // at the height of the campfire
            fly(helper, bolt(helper, player));
            helper.assertTrue(helper.getBlockState(wall).getValue(CampfireBlock.LIT) == burns, flask + ": campfire " + helper.getBlockState(wall));
            helper.setBlock(wall, Blocks.AIR);
            helper.setBlock(wall.north(), Blocks.AIR);
        }
        helper.succeed();
    }

    /** What the player holds after the cast changes nothing, in either direction. */
    @GameTest(template = TestSupport.EMPTY)
    public static void theFlaskIsReadAtTheCast(GameTestHelper helper) {
        for (ItemStack swap : List.of(new ItemStack(Items.IRON_SWORD), staff(FIRE), staff(null))) {
            Mob target = target(helper, EntityType.ZOMBIE, FIRE);
            ServerPlayer player = player(helper, GameType.SURVIVAL, staff(WATER), ItemStack.EMPTY);
            Fireball bolt = bolt(helper, player);
            player.setItemInHand(InteractionHand.MAIN_HAND, swap);
            fly(helper, bolt);
            double lost = target.getMaxHealth() - target.getHealth();
            helper.assertTrue(Math.abs(lost - 5.0 * (1.0 + advantage(helper, WATER))) < 0.001 && !target.isOnFire(), "still Water after " + swap);
            target.discard();
        }
        Mob target = target(helper, EntityType.ZOMBIE, FIRE);
        ServerPlayer player = player(helper, GameType.SURVIVAL, new ItemStack(Items.IRON_SWORD), ItemStack.EMPTY);
        Fireball bolt = bolt(helper, player);
        player.setItemInHand(InteractionHand.MAIN_HAND, staff(WATER));
        fly(helper, bolt);
        helper.assertTrue(Math.abs(target.getMaxHealth() - target.getHealth() - 5.0) < 0.001 && target.isOnFire(), "still the plain spell");
        target.discard();
        helper.succeed();
    }

    /** An empty flask, the off hand, other weapons and no weapon: the plain Flame Bolt, with no matchup and its own cues. */
    @GameTest(template = TestSupport.EMPTY)
    public static void withoutAFullFlaskInTheMainHandFlameBoltIsUnchanged(GameTestHelper helper) {
        ItemStack notAFlask = new ItemStack(Items.IRON_SWORD);
        notAFlask.set(ModDataComponents.FLASK, WATER);
        record Case(String name, ItemStack mainHand, ItemStack offHand) {
        }
        for (Case c : List.of(new Case("empty flask", staff(null), ItemStack.EMPTY), new Case("off hand", ItemStack.EMPTY, staff(WATER)),
                new Case("sword and off hand", new ItemStack(Items.IRON_SWORD), staff(WATER)), new Case("no weapon", ItemStack.EMPTY, ItemStack.EMPTY),
                new Case("the other staff", new ItemStack(ModItems.ALMOND_STAFF.get()), ItemStack.EMPTY), new Case("no flask", notAFlask, ItemStack.EMPTY))) {
            ServerPlayer player = player(helper, GameType.SURVIVAL, c.mainHand(), c.offHand());
            List<ResourceLocation> cues = cast(helper, player, "flame_bolt");
            ResourceLocation trail = Mitofus.id("fire_bolt_trail");
            helper.assertTrue(cues.equals(List.of(trail, trail, trail, Mitofus.id("flame_bolt"))), c.name() + ": cues " + cues);
            List<Fireball> bolts = bolts(helper, player);
            helper.assertTrue(bolts.size() == 3 && bolts.stream().allMatch(b -> b instanceof SmallFireball && ProjectileElement.of(b).isEmpty()),
                    c.name() + ": three plain fireballs: " + bolts);
            bolts.forEach(Fireball::discard);
            Mob target = target(helper, EntityType.ZOMBIE, WATER);
            List<ResourceLocation> hit = fly(helper, bolt(helper, player));
            helper.assertTrue(Math.abs(target.getMaxHealth() - target.getHealth() - 5.0) < 0.001 && target.isOnFire(), c.name() + ": 5 damage and fire");
            helper.assertTrue(target.getRemainingFireTicks() < lavaBurnTicks(), c.name() + ": burns less than with lava");
            helper.assertTrue(hit.equals(List.of(Mitofus.id("fire_impact"))), c.name() + ": hit cues " + hit);
            target.discard();
        }
        helper.succeed();
    }

    /** The four elemental mage spells do the same with a full flask as without the staff; Mana Shield makes no bolt either. */
    @GameTest(template = TestSupport.EMPTY)
    public static void theOtherMageSpellsAreUnchanged(GameTestHelper helper) {
        for (String skill : List.of("stone_burst", "tide_lance", "thunderbolt", "storm_ring", "mana_shield")) {
            for (ResourceLocation defender : List.of(FIRE, WATER, EARTH)) {
                List<String> results = new ArrayList<>();
                for (ItemStack weapon : List.of(ItemStack.EMPTY, staff(WATER), staff(FIRE))) {
                    ServerPlayer player = player(helper, GameType.SURVIVAL, weapon, ItemStack.EMPTY);
                    Mob target = target(helper, EntityType.ZOMBIE, defender);
                    player.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, target.getBoundingBox().getCenter());
                    List<ResourceLocation> cues = cast(helper, player, skill);
                    helper.assertTrue(bolts(helper, player).isEmpty(), skill + " throws no bolt");
                    helper.assertTrue(skill.equals("mana_shield") || target.getHealth() < target.getMaxHealth(), skill + " hits");
                    results.add(target.getHealth() + " " + target.isOnFire() + " " + player.getActiveEffects() + " " + cues);
                    target.discard();
                    player.removeAllEffects();
                }
                helper.assertTrue(results.stream().distinct().count() == 1, skill + " against " + defender + ": " + results);
            }
        }
        helper.succeed();
    }
}
