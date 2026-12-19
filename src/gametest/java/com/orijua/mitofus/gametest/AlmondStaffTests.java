package com.orijua.mitofus.gametest;

import com.orijua.mitofus.Mitofus;
import com.orijua.mitofus.core.registry.Definitions;
import com.orijua.mitofus.core.registry.ModDatapackRegistries;
import com.orijua.mitofus.core.registry.ModEffects;
import com.orijua.mitofus.core.registry.ModItems;
import com.orijua.mitofus.feature.effect.AreaDamageEffect;
import com.orijua.mitofus.feature.effect.EffectContext;
import com.orijua.mitofus.feature.effect.EffectSource;
import com.orijua.mitofus.feature.equipment.EquipmentTooltip;
import com.orijua.mitofus.feature.equipment.SignatureDefinition;
import com.orijua.mitofus.feature.progression.PlayerStats;
import com.orijua.mitofus.feature.vfx.VfxEvents;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * The Almond Staff (Mitofus-docs #454): a damaging Earth spell cast with it in the main hand blossoms the staff, hit or
 * miss, and gives each target it hits Slowed for 2 s, with the status's immunity. Nothing else does.
 */
@GameTestHolder(Mitofus.MODID)
@PrefixGameTestTemplate(false)
public final class AlmondStaffTests {
    private static final ResourceLocation BLOOM = Mitofus.id("almond_staff/bloom");
    private static final ResourceLocation ROOTS = Mitofus.id("almond_staff/roots");
    private static final EffectSource SKILL = EffectSource.skill(Mitofus.id("stone_burst"), Component.literal("test"));

    private AlmondStaffTests() {
    }

    /** The shipped Earth spell: Stone Burst, as its JSON defines it. */
    private static AreaDamageEffect stoneBurst(GameTestHelper helper) {
        return (AreaDamageEffect) Definitions.get(helper.getLevel(), ModDatapackRegistries.SKILL, Mitofus.id("stone_burst"))
                .orElseThrow().effects().get(0);
    }

    /** A spell of {@code element} all around the caster; {@code baseDamage} 0 makes it a weapon skill instead. */
    private static AreaDamageEffect spell(String element, double baseDamage) {
        return new AreaDamageEffect(5, 360, 1.0, 0, 0, List.of(), 0.0, Optional.of(Mitofus.id(element)), Optional.empty(),
                false, false, false, Optional.empty(), baseDamage, 0.0, 1.0);
    }

    private static ServerPlayer caster(GameTestHelper helper, ItemStack mainHand, ItemStack offHand) {
        ServerPlayer player = TestSupport.fakePlayer(helper);
        player.setItemInHand(InteractionHand.MAIN_HAND, mainHand);
        player.setItemInHand(InteractionHand.OFF_HAND, offHand);
        return player;
    }

    private static Zombie target(GameTestHelper helper, int x) {
        Zombie zombie = helper.spawn(EntityType.ZOMBIE, x, 1, 2);
        zombie.setNoAi(true);
        return zombie;
    }

    /** Casts {@code effect} and returns the cues it sent. */
    private static List<ResourceLocation> cast(ServerPlayer player, AreaDamageEffect effect) {
        List<ResourceLocation> cues = new ArrayList<>();
        VfxEvents.recording(payload -> cues.add(payload.cue()), () -> effect.apply(EffectContext.of(player, SKILL, PlayerStats.DEFAULT)));
        return cues;
    }

    private static long count(List<ResourceLocation> cues, ResourceLocation cue) {
        return cues.stream().filter(cue::equals).count();
    }

    /** The signature holds the approved values (any Earth spell, Slowed, sure, 2 s), points at data that exists and shows in the tooltip. */
    @GameTest(template = TestSupport.EMPTY)
    public static void signatureHoldsTheApprovedValues(GameTestHelper helper) {
        SignatureDefinition.SpellStatus rule = SignatureDefinition.of(ModItems.ALMOND_STAFF.get()).flatMap(SignatureDefinition::spellStatus)
                .orElseThrow();
        helper.assertTrue(rule.element().equals(Mitofus.id("earth")) && rule.status().equals(Mitofus.id("slow"))
                && rule.chance() == 1.0 && rule.durationTicks() == 40, "staff signature: " + rule);
        helper.assertTrue(rule.castCue().equals(Optional.of(BLOOM)) && rule.hitCue().equals(Optional.of(ROOTS)), "staff cues: " + rule);
        helper.assertTrue(Definitions.get(helper.getLevel(), ModDatapackRegistries.STATUS, rule.status()).isPresent(), "the status exists");
        helper.assertTrue(Definitions.get(helper.getLevel(), ModDatapackRegistries.ELEMENT_TYPE, rule.element()).isPresent(), "the element exists");
        helper.assertTrue(SignatureDefinition.optionsOf(new ItemStack(ModItems.ALMOND_STAFF.get())).isEmpty(), "no item options");
        List<Component> lines = EquipmentTooltip.lines(new ItemStack(ModItems.ALMOND_STAFF.get()), helper.getLevel().registryAccess(), null);
        helper.assertTrue(lines.stream().anyMatch(line -> line.toString().contains("tooltip.mitofus.signature_spell_status")), "tooltip: " + lines);
        helper.succeed();
    }

    /** Stone Burst with the staff: every target hit is slowed for 2 s, once each; the staff blossoms once and each target shows roots once. */
    @GameTest(template = TestSupport.EMPTY)
    public static void earthSpellWithTheStaffSlowsEachTargetOnce(GameTestHelper helper) {
        ServerPlayer player = caster(helper, new ItemStack(ModItems.ALMOND_STAFF.get()), ItemStack.EMPTY);
        Zombie left = target(helper, 0);
        Zombie right = target(helper, 1);
        List<ResourceLocation> cues = cast(player, stoneBurst(helper));
        for (Zombie zombie : List.of(left, right)) {
            MobEffectInstance slowed = zombie.getEffect(ModEffects.SLOWED);
            helper.assertTrue(zombie.getHealth() < zombie.getMaxHealth(), "the spell hits " + zombie);
            helper.assertTrue(slowed != null && slowed.getDuration() == 40 && slowed.getAmplifier() == 0, "Slowed I for 2 s: " + slowed);
        }
        helper.assertTrue(count(cues, BLOOM) == 1, "the staff blossoms once per cast: " + cues);
        helper.assertTrue(count(cues, ROOTS) == 2, "roots once on each target: " + cues);
        left.discard();
        right.discard();
        helper.succeed();
    }

    /** A miss still blossoms the staff, but nothing is rooted. */
    @GameTest(template = TestSupport.EMPTY)
    public static void aMissBlossomsWithoutRoots(GameTestHelper helper) {
        ServerPlayer player = caster(helper, new ItemStack(ModItems.ALMOND_STAFF.get()), ItemStack.EMPTY);
        List<ResourceLocation> cues = cast(player, stoneBurst(helper));
        helper.assertTrue(count(cues, BLOOM) == 1 && count(cues, ROOTS) == 0, "bloom without roots: " + cues);
        helper.succeed();
    }

    /** Other elements, weapon skills, other weapons and the off hand get nothing from the staff. */
    @GameTest(template = TestSupport.EMPTY)
    public static void onlyEarthSpellsFromTheMainHandCount(GameTestHelper helper) {
        ItemStack staff = new ItemStack(ModItems.ALMOND_STAFF.get());
        record Case(String name, ItemStack mainHand, ItemStack offHand, AreaDamageEffect effect) {
        }
        List<Case> cases = List.of(
                new Case("a Fire spell", staff.copy(), ItemStack.EMPTY, spell("fire", 4.0)),
                new Case("an Earth weapon skill (no spell damage)", staff.copy(), ItemStack.EMPTY, spell("earth", 0.0)),
                new Case("an Earth spell from another weapon", new ItemStack(Items.IRON_SWORD), ItemStack.EMPTY, spell("earth", 4.0)),
                new Case("an Earth spell with the staff in the off hand", new ItemStack(Items.IRON_SWORD), staff.copy(), spell("earth", 4.0)));
        for (Case c : cases) {
            ServerPlayer player = caster(helper, c.mainHand(), c.offHand());
            Zombie zombie = target(helper, 1);
            List<ResourceLocation> cues = cast(player, c.effect());
            helper.assertTrue(zombie.getHealth() < zombie.getMaxHealth(), c.name() + " still hits");
            helper.assertTrue(!zombie.hasEffect(ModEffects.SLOWED), c.name() + " does not slow");
            helper.assertTrue(count(cues, BLOOM) == 0 && count(cues, ROOTS) == 0, c.name() + " plays no staff cue: " + cues);
            zombie.discard();
        }
        helper.succeed();
    }

    /** Swaps the caster's main hand on the first damage of the cast, as a weapon change in the middle of it would. */
    public static final class Swapper {
        private final LivingEntity caster;
        private final ItemStack swapTo;

        Swapper(LivingEntity caster, ItemStack swapTo) {
            this.caster = caster;
            this.swapTo = swapTo;
        }

        @SubscribeEvent
        public void onDamage(LivingIncomingDamageEvent event) {
            if (event.getSource().getEntity() == caster && caster.getMainHandItem().getItem() != swapTo.getItem()) {
                caster.setItemInHand(InteractionHand.MAIN_HAND, swapTo.copy());
            }
        }
    }

    private static List<ResourceLocation> castSwapping(GameTestHelper helper, ServerPlayer player, ItemStack swapTo) {
        AreaDamageEffect effect = stoneBurst(helper);
        Swapper swapper = new Swapper(player, swapTo);
        NeoForge.EVENT_BUS.register(swapper);
        try {
            return cast(player, effect);
        } finally {
            NeoForge.EVENT_BUS.unregister(swapper);
        }
    }

    /** The weapon is read when the spell is cast: swapping during the cast neither takes the roots away nor grants them. */
    @GameTest(template = TestSupport.EMPTY)
    public static void theWeaponAtCastDecidesNotASwap(GameTestHelper helper) {
        ServerPlayer withStaff = caster(helper, new ItemStack(ModItems.ALMOND_STAFF.get()), ItemStack.EMPTY);
        Zombie a = target(helper, 0);
        Zombie b = target(helper, 1);
        List<ResourceLocation> cues = castSwapping(helper, withStaff, new ItemStack(Items.IRON_SWORD));
        helper.assertTrue(withStaff.getMainHandItem().is(Items.IRON_SWORD), "the swap happened");
        helper.assertTrue(a.hasEffect(ModEffects.SLOWED) && b.hasEffect(ModEffects.SLOWED), "cast with the staff: both rooted");
        helper.assertTrue(count(cues, ROOTS) == 2, "roots on both: " + cues);
        a.discard();
        b.discard();

        ServerPlayer withSword = caster(helper, new ItemStack(Items.IRON_SWORD), ItemStack.EMPTY);
        Zombie c = target(helper, 0);
        Zombie d = target(helper, 1);
        cues = castSwapping(helper, withSword, new ItemStack(ModItems.ALMOND_STAFF.get()));
        helper.assertTrue(withSword.getMainHandItem().is(ModItems.ALMOND_STAFF.get()), "the swap happened");
        helper.assertTrue(!c.hasEffect(ModEffects.SLOWED) && !d.hasEffect(ModEffects.SLOWED), "cast with a sword: nobody rooted");
        helper.assertTrue(count(cues, BLOOM) == 0 && count(cues, ROOTS) == 0, "no staff cue: " + cues);
        c.discard();
        d.discard();
        helper.succeed();
    }

    /** A target immune to Slowed takes the hit but gets no Slowed and shows no roots. */
    @GameTest(template = TestSupport.EMPTY)
    public static void anImmuneTargetIsNotRooted(GameTestHelper helper) {
        ServerPlayer player = caster(helper, new ItemStack(ModItems.ALMOND_STAFF.get()), ItemStack.EMPTY);
        Zombie zombie = target(helper, 1);
        zombie.getPersistentData().putLong("mitofus_status_immune_slow", helper.getLevel().getGameTime() + 200);
        List<ResourceLocation> cues = cast(player, stoneBurst(helper));
        helper.assertTrue(zombie.getHealth() < zombie.getMaxHealth(), "the spell still hits");
        helper.assertTrue(!zombie.hasEffect(ModEffects.SLOWED), "immune: not slowed");
        helper.assertTrue(count(cues, BLOOM) == 1 && count(cues, ROOTS) == 0, "bloom but no roots: " + cues);
        zombie.discard();
        helper.succeed();
    }
}
